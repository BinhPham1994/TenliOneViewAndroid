package com.tenli.oneview.data.network.websocket

import android.os.SystemClock
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.tenli.oneview.BuildConfig
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.data.network.retrofit.TokenAuthenticator
import com.tenli.oneview.util.NetworkMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URLEncoder
import kotlin.math.min
import kotlin.math.roundToLong
import kotlin.random.Random

/**
 * WebSocket dùng chung cho Notify / Report (trước đây là 2 class gần như trùng lặp 100%).
 *
 * - Tự gắn `?token=` mới nhất mỗi lần kết nối.
 * - Tự kết nối lại với exponential backoff (3s → x1.5 → tối đa 30s) + jitter để nhiều socket
 *   không reconnect dồn cùng lúc.
 * - Heartbeat mức ứng dụng (`{"action":"ping"}`) khớp với websocketManager.ts của PWA.
 * - Dùng chung [scope] của WebSocketManager (không tự tạo CoroutineScope riêng không bao giờ hủy).
 */
abstract class ReconnectingWebSocket(
    private val client: OkHttpClient,
    protected val gson: Gson,
    private val scope: CoroutineScope,
    private val logTag: String,
    private val subscribeTopic: String,
    private val preserveExistingUrlToken: Boolean = false,
    private val enableSilentWatchdog: Boolean = false,
    private val onReconnectRefreshUrl: (suspend () -> String?)? = null
) {
    @Volatile private var webSocket: WebSocket? = null
    /** URL gốc (chưa chuẩn hóa) – được chuẩn hóa lại mỗi lần connect để luôn theo domain/token hiện tại */
    @Volatile private var rawUrl: String = ""
    @Volatile private var lastUsedToken: String = ""
    @Volatile private var isConnected = false
    @Volatile private var isConnecting = false
    @Volatile private var manuallyDisconnected = false
    @Volatile private var pausedForOffline = false
    @Volatile private var hasReceivedMessage = false
    @Volatile private var lastMessageElapsedMs: Long = SystemClock.elapsedRealtime()
    private val lock = Any()

    @Volatile private var heartbeatJob: Job? = null
    @Volatile private var subscribeRetryJob: Job? = null
    @Volatile private var reconnectJob: Job? = null
    @Volatile private var reconnectDelay = INITIAL_RECONNECT_DELAY_MS

    /** Xử lý 1 message text nhận được (chạy trên thread của OkHttp) */
    protected abstract fun onTextMessage(text: String)

    fun connect(urlStr: String) {
        if (UserSession.accessToken.isEmpty()) return
        synchronized(lock) {
            connectLocked(urlStr, resetManualFlag = true)
        }
    }

    private fun connectLocked(
        urlStr: String,
        resetManualFlag: Boolean,
        forceResetSocket: Boolean = false
    ) {
        if (UserSession.accessToken.isEmpty()) return
        if (!resetManualFlag && manuallyDisconnected) return

        val protocolUrl = normalizeUrl(urlStr)
        if (protocolUrl.isEmpty()) return

        if (resetManualFlag) {
            manuallyDisconnected = false
        }

        if (!NetworkMonitor.isNetworkAvailable()) {
            rawUrl = urlStr
            pausedForOffline = true
            isConnected = false
            isConnecting = false
            hasReceivedMessage = false
            reconnectJob?.cancel()
            reconnectJob = null
            subscribeRetryJob?.cancel()
            subscribeRetryJob = null
            stopHeartbeat()
            val oldSocket = webSocket
            webSocket = null
            runCatching { oldSocket?.cancel() }
            return
        }

        if (!resetManualFlag && pausedForOffline) return
        pausedForOffline = false

        if (!forceResetSocket && webSocket != null && (isConnected || isConnecting) && rawUrl == urlStr) {
            return
        }

        hasReceivedMessage = false
        reconnectJob?.cancel()
        reconnectJob = null
        subscribeRetryJob?.cancel()
        subscribeRetryJob = null
        stopHeartbeat()

        // Đóng kết nối cũ (nếu có) trước khi mở socket mới để tránh rò rỉ socket song song
        val oldSocket = webSocket
        webSocket = null
        isConnected = false
        isConnecting = true
        runCatching { oldSocket?.cancel() }

        rawUrl = urlStr
        lastUsedToken = UserSession.accessToken
        val finalUrl = appendTokenToUrl(protocolUrl, preserveExistingToken = preserveExistingUrlToken)
        if (BuildConfig.DEBUG) Log.d(logTag, "Connecting: $protocolUrl")
        try {
            val request = Request.Builder().url(finalUrl).build()
            webSocket = client.newWebSocket(request, Listener())
        } catch (e: Exception) {
            isConnecting = false
            if (BuildConfig.DEBUG) Log.w(logTag, "Failed to open WebSocket: ${e.message}")
            if (!manuallyDisconnected && !pausedForOffline) {
                scheduleReconnectLocked()
            }
        }
    }

    fun send(data: Map<String, Any>) {
        val ws = webSocket
        if (isConnected && ws != null) {
            runCatching { ws.send(gson.toJson(data)) }
        }
    }

    fun disconnect() {
        synchronized(lock) {
            manuallyDisconnected = true
            pausedForOffline = false
            isConnecting = false
            isConnected = false
            hasReceivedMessage = false
            stopHeartbeat()
            subscribeRetryJob?.cancel()
            subscribeRetryJob = null
            reconnectJob?.cancel()
            reconnectJob = null
            val ws = webSocket
            webSocket = null
            if (ws != null) {
                val closedGracefully = runCatching { ws.close(NORMAL_CLOSURE, "User disconnected") }.getOrDefault(false)
                if (!closedGracefully) {
                    runCatching { ws.cancel() }
                }
            }
        }
    }

    /**
     * Tạm dừng kết nối khi thiết bị mất mạng mà vẫn giữ nguyên trạng thái phiên mong muốn
     * (`manuallyDisconnected` không đổi) để có thể khôi phục khi mạng trở lại qua [resumeFromOffline].
     */
    fun suspendForOffline() {
        synchronized(lock) {
            pausedForOffline = true
            isConnecting = false
            isConnected = false
            hasReceivedMessage = false
            stopHeartbeat()
            subscribeRetryJob?.cancel()
            subscribeRetryJob = null
            reconnectJob?.cancel()
            reconnectJob = null
            val ws = webSocket
            webSocket = null
            if (ws != null) {
                runCatching { ws.cancel() }
            }
        }
    }

    /** Khôi phục kết nối sau khi mạng hoạt động trở lại nếu chưa bị chủ động ngắt. */
    fun resumeFromOffline() {
        synchronized(lock) {
            if (manuallyDisconnected || UserSession.accessToken.isEmpty() || !NetworkMonitor.isNetworkAvailable()) {
                return
            }
            val wasPaused = pausedForOffline
            pausedForOffline = false
            if (rawUrl.isEmpty()) return
            if (wasPaused || (!isConnected && !isConnecting && webSocket == null)) {
                reconnectDelay = INITIAL_RECONNECT_DELAY_MS
                connectLocked(rawUrl, resetManualFlag = false)
            }
        }
    }

    /** true khi đang kết nối hoặc đã kết nối */
    fun isConnected(): Boolean = isConnected || isConnecting

    /** Buộc mở lại kết nối ngay lập tức (khi đổi mạng Wi-Fi ↔ 4G, token mới hoặc phát hiện socket treo). */
    fun forceReconnect(urlOverride: String? = null) {
        synchronized(lock) {
            if (manuallyDisconnected || UserSession.accessToken.isEmpty()) return
            val target = urlOverride?.takeIf { it.isNotBlank() } ?: rawUrl
            if (target.isEmpty()) return
            pausedForOffline = false
            reconnectDelay = INITIAL_RECONNECT_DELAY_MS
            connectLocked(target, resetManualFlag = false, forceResetSocket = true)
        }
    }

    /** Kết nối lại nếu token đăng nhập hiện tại khác token đã dùng lúc mở socket */
    fun reconnectIfTokenChanged(newToken: String) {
        synchronized(lock) {
            if (manuallyDisconnected || pausedForOffline || newToken.isEmpty() || rawUrl.isEmpty() || preserveExistingUrlToken) return
            if (lastUsedToken != newToken) {
                connectLocked(rawUrl, resetManualFlag = false, forceResetSocket = true)
            }
        }
    }

    private inner class Listener : WebSocketListener() {
        private fun isCurrent(ws: WebSocket) = ws === this@ReconnectingWebSocket.webSocket

        override fun onOpen(webSocket: WebSocket, response: Response) {
            synchronized(lock) {
                if (!isCurrent(webSocket) || manuallyDisconnected || pausedForOffline) {
                    runCatching {
                        if (!webSocket.close(NORMAL_CLOSURE, null)) webSocket.cancel()
                    }
                    return
                }
                if (BuildConfig.DEBUG) Log.d(logTag, "Connected")
                isConnecting = false
                isConnected = true
                hasReceivedMessage = false
                lastMessageElapsedMs = SystemClock.elapsedRealtime()
                reconnectDelay = INITIAL_RECONNECT_DELAY_MS
                reconnectJob?.cancel()
                reconnectJob = null
                // Khớp websocketReport.ts: gửi lại subscribe 1 lần sau 3.5s nếu chưa nhận dữ liệu
                subscribeRetryJob?.cancel()
                subscribeRetryJob = scope.launch {
                    delay(SUBSCRIBE_RETRY_DELAY_MS)
                    val shouldRetry = synchronized(lock) {
                        isCurrent(webSocket) && isConnected && !manuallyDisconnected && !pausedForOffline && !hasReceivedMessage
                    }
                    if (shouldRetry) {
                        send(mapOf("action" to "subscribe", "topic" to subscribeTopic))
                    }
                }
                startHeartbeat()
            }
            send(mapOf("action" to "subscribe", "topic" to subscribeTopic))
        }

        override fun onMessage(webSocket: WebSocket, text: String) {
            if (!isCurrent(webSocket)) return
            hasReceivedMessage = true
            lastMessageElapsedMs = SystemClock.elapsedRealtime()
            subscribeRetryJob?.cancel()
            subscribeRetryJob = null
            try {
                onTextMessage(text)
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(logTag, "Error handling message", e)
            }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
            if (!isCurrent(webSocket)) return
            if (BuildConfig.DEBUG) Log.d(logTag, "Closed: $reason")
            val authFailed = code == 1008 || code == 4001 || code == 4003
            handleDisconnect(webSocket, authFailed = authFailed)
        }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            if (!isCurrent(webSocket)) return
            if (BuildConfig.DEBUG) Log.w(logTag, "Failure: ${t.message}")
            val httpCode = response?.code
            val authFailed = httpCode == 401 || httpCode == 403
            handleDisconnect(webSocket, authFailed = authFailed)
        }
    }

    private fun handleDisconnect(ws: WebSocket, authFailed: Boolean = false) {
        synchronized(lock) {
            if (ws !== this.webSocket) return
            isConnecting = false
            isConnected = false
            hasReceivedMessage = false
            subscribeRetryJob?.cancel()
            subscribeRetryJob = null
            stopHeartbeat()
            webSocket = null
            if (!manuallyDisconnected && !pausedForOffline && UserSession.accessToken.isNotEmpty()) {
                if (NetworkMonitor.isNetworkAvailable()) {
                    scheduleReconnectLocked(authFailed)
                } else {
                    pausedForOffline = true
                }
            }
        }
    }

    private fun startHeartbeat() {
        stopHeartbeat()
        heartbeatJob = scope.launch {
            while (isActive && isConnected && !manuallyDisconnected && !pausedForOffline) {
                delay(HEARTBEAT_INTERVAL_MS)
                if (!isConnected || manuallyDisconnected || pausedForOffline) break
                val silenceMs = SystemClock.elapsedRealtime() - lastMessageElapsedMs
                if (enableSilentWatchdog) {
                    send(PING_MESSAGE)
                    if (silenceMs > WATCHDOG_SILENCE_TIMEOUT_MS) {
                        if (BuildConfig.DEBUG) {
                            Log.w(logTag, "Heartbeat watchdog timeout (${silenceMs}ms silence), reconnecting...")
                        }
                        forceReconnect()
                        break
                    }
                } else if (silenceMs >= HEARTBEAT_INTERVAL_MS) {
                    send(PING_MESSAGE)
                }
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun scheduleReconnectLocked(authFailed: Boolean = false) {
        if (manuallyDisconnected || pausedForOffline || reconnectJob?.isActive == true ||
            rawUrl.isEmpty() || UserSession.accessToken.isEmpty()
        ) return
        if (!NetworkMonitor.isNetworkAvailable()) {
            pausedForOffline = true
            return
        }

        val currentDelay = reconnectDelay + Random.nextLong(RECONNECT_JITTER_MS)
        reconnectDelay = min((reconnectDelay * BACKOFF_MULTIPLIER).roundToLong(), MAX_RECONNECT_DELAY_MS)
        val failedTok = lastUsedToken

        reconnectJob = scope.launch {
            delay(currentDelay)
            if (manuallyDisconnected || pausedForOffline || UserSession.accessToken.isEmpty()) return@launch
            if (!NetworkMonitor.isNetworkAvailable()) {
                synchronized(lock) {
                    if (!manuallyDisconnected) pausedForOffline = true
                }
                return@launch
            }
            try {
                if (authFailed && !preserveExistingUrlToken) {
                    withContext(Dispatchers.IO) {
                        TokenAuthenticator.refreshAccessToken(failedTok)
                    }
                }
                val refreshedUrl = if (onReconnectRefreshUrl != null && (authFailed || preserveExistingUrlToken)) {
                    withContext(Dispatchers.IO) {
                        runCatching { onReconnectRefreshUrl.invoke() }.onFailure { e ->
                            if (e is CancellationException) throw e
                        }.getOrNull()
                    }
                } else {
                    null
                }
                synchronized(lock) {
                    if (!manuallyDisconnected && !pausedForOffline && UserSession.accessToken.isNotEmpty()) {
                        val target = refreshedUrl?.takeIf { it.isNotBlank() } ?: rawUrl
                        connectLocked(target, resetManualFlag = false)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    companion object {
        private const val NORMAL_CLOSURE = 1000
        private const val INITIAL_RECONNECT_DELAY_MS = 3_000L
        private const val MAX_RECONNECT_DELAY_MS = 30_000L
        private const val RECONNECT_JITTER_MS = 1_000L
        private const val BACKOFF_MULTIPLIER = 1.5
        private const val HEARTBEAT_INTERVAL_MS = 28_000L
        private const val WATCHDOG_SILENCE_TIMEOUT_MS = 65_000L
        private const val SUBSCRIBE_RETRY_DELAY_MS = 3_500L
        private val PING_MESSAGE = mapOf("action" to "ping")
        private val TOKEN_PARAM_REGEX = Regex("([?&])token=[^&]*(&|$)")
        private val EXISTING_TOKEN_VALUE_REGEX = Regex("[?&]token=([^&]+)")
        private val TRAILING_SEPARATOR_REGEX = Regex("[?&]$")

        /** Bỏ hậu tố /api/v1 của domain cloud để lấy gốc server */
        fun stripApiSuffix(url: String): String {
            val clean = url.trim().trimEnd('/')
            return if (clean.endsWith("/api/v1")) clean.removeSuffix("/api/v1") else clean
        }

        /** http(s):// → ws(s):// */
        fun toWsScheme(url: String): String = when {
            url.startsWith("https://") -> url.replaceFirst("https://", "wss://")
            url.startsWith("http://") -> url.replaceFirst("http://", "ws://")
            else -> url
        }

        /**
         * Chuẩn hóa URL: hỗ trợ link tương đối (bắt đầu bằng "/") theo domain hiện tại, đổi scheme sang ws/wss.
         */
        fun normalizeUrl(rawUrl: String): String {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return ""
            val absolute = if (trimmed.startsWith("/")) {
                stripApiSuffix(UserSession.domain) + trimmed
            } else {
                trimmed
            }
            return toWsScheme(absolute)
        }

        /**
         * Thay/gắn tham số token mới nhất vào URL.
         * Nếu [preserveExistingToken] = true (dành cho ReportLink của VMS nhánh có sẵn token riêng),
         * giữ nguyên token có sẵn trong URL giống websocketReport.ts dòng 103-107.
         */
        fun appendTokenToUrl(normalizedUrl: String, preserveExistingToken: Boolean = false): String {
            if (preserveExistingToken) {
                val existingToken = EXISTING_TOKEN_VALUE_REGEX.find(normalizedUrl)?.groupValues?.getOrNull(1)?.trim()
                if (!existingToken.isNullOrEmpty()) {
                    return normalizedUrl
                }
            }
            val token = UserSession.accessToken
            val base = normalizedUrl
                .replace(TOKEN_PARAM_REGEX) { m -> if (m.groupValues[2].isNotEmpty()) m.groupValues[1] else "" }
                .replace(TRAILING_SEPARATOR_REGEX, "")
            if (token.isEmpty()) return base
            val sep = if (base.contains("?")) "&" else "?"
            return "$base${sep}token=${URLEncoder.encode(token, "UTF-8")}"
        }
    }
}

/** WebSocket kênh Notify (/Data/ws/Notify) */
class WebSocketNotifyClient(
    client: OkHttpClient,
    gson: Gson,
    scope: CoroutineScope,
    private val onMessageReceived: (com.tenli.oneview.model.network.NotifyData) -> Unit
) : ReconnectingWebSocket(
    client = client,
    gson = gson,
    scope = scope,
    logTag = "WebSocketNotify",
    subscribeTopic = "notify",
    preserveExistingUrlToken = false,
    enableSilentWatchdog = true
) {
    override fun onTextMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val parsed = runCatching {
            val element = JsonParser.parseString(trimmed)
            when {
                element.isJsonObject -> gson.fromJson(element, com.tenli.oneview.model.network.NotifyData::class.java)
                element.isJsonArray && element.asJsonArray.size() > 0 -> {
                    val first = element.asJsonArray.get(0)
                    if (first.isJsonObject) {
                        gson.fromJson(first, com.tenli.oneview.model.network.NotifyData::class.java)
                    } else {
                        com.tenli.oneview.model.network.NotifyData(event = "ai-data")
                    }
                }
                else -> null
            }
        }.getOrNull() ?: if (!trimmed.contains("\"pong\"", ignoreCase = true)) {
            com.tenli.oneview.model.network.NotifyData(event = "ai-data")
        } else {
            null
        }
        parsed?.let(onMessageReceived)
    }
}

/** WebSocket kênh Report của từng VMS (trạng thái camera / ghi hình / ổ lưu trữ) */
class WebSocketReportClient(
    val vmsId: Int,
    client: OkHttpClient,
    gson: Gson,
    scope: CoroutineScope,
    private val onMessageReceived: (com.tenli.oneview.model.network.ReportPayload, Int) -> Unit,
    onReconnectRefreshUrl: (suspend () -> String?)? = null
) : ReconnectingWebSocket(
    client = client,
    gson = gson,
    scope = scope,
    logTag = "WebSocketReport-$vmsId",
    subscribeTopic = "report",
    preserveExistingUrlToken = true,
    onReconnectRefreshUrl = onReconnectRefreshUrl
) {
    override fun onTextMessage(text: String) {
        gson.fromJson(text, com.tenli.oneview.model.network.ReportPayload::class.java)?.let { onMessageReceived(it, vmsId) }
    }
}

