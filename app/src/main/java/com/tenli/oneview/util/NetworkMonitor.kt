package com.tenli.oneview.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

class NetworkMonitor(context: Context, private val dispatcherProvider: DispatcherProvider) {
    private val appContext = context.applicationContext
    private val connectivityManager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val monitorScope = CoroutineScope(SupervisorJob() + dispatcherProvider.io)

    init {
        init(appContext)
    }

    /**
     * true khi có ÍT NHẤT 1 mạng có Internet. Theo dõi tập hợp mạng để khi chuyển Wi-Fi ↔ 4G
     * (mạng cũ onLost trong khi mạng mới vẫn còn) không bị báo "mất mạng" nhầm.
     */
    val isOnline: Flow<Boolean> = callbackFlow {
        val onlineNetworks = ConcurrentHashMap.newKeySet<Network>()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                onlineNetworks.add(network)
                trySend(true)
            }

            override fun onLost(network: Network) {
                onlineNetworks.remove(network)
                trySend(onlineNetworks.isNotEmpty())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                if (networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    onlineNetworks.add(network)
                } else {
                    onlineNetworks.remove(network)
                }
                trySend(onlineNetworks.isNotEmpty())
            }
        }

        // Send initial state and seed onlineNetworks so initial callbacks don't cause a false offline flicker
        val isInitiallyOnline = runCatching {
            val activeNetwork = connectivityManager.activeNetwork
            val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
            val online = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            if (online && activeNetwork != null) {
                onlineNetworks.add(activeNetwork)
            }
            online
        }.getOrDefault(true)
        trySend(isInitiallyOnline)

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val registered = runCatching {
            connectivityManager.registerNetworkCallback(request, callback)
            true
        }.getOrDefault(false)

        awaitClose {
            if (registered) {
                runCatching { connectivityManager.unregisterNetworkCallback(callback) }
            }
        }
    }.conflate().distinctUntilChanged().flowOn(dispatcherProvider.io).shareIn(
        scope = monitorScope,
        // replayExpirationMillis = 0: khi không còn ai lắng nghe thì bỏ giá trị cũ,
        // tránh collector mới nhận trạng thái mạng cũ (nháy "mất mạng" giả / làm mới trùng lặp)
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L, replayExpirationMillis = 0L),
        replay = 1
    )

    /**
     * Phát tín hiệu khi mạng mặc định của hệ thống đổi sang interface khác (vd. chuyển liền mạch Wi-Fi ↔ 4G/5G
     * mà [isOnline] vẫn giữ nguyên `true`), để WebSocket chủ động kết nối lại ngay thay vì chờ TCP ping timeout.
     */
    val activeNetworkChanged: Flow<Unit> = callbackFlow {
        val lastHandle = AtomicReference<Long?>(
            runCatching { connectivityManager.activeNetwork?.networkHandle }.getOrNull()
        )

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val handle = network.networkHandle
                val prev = lastHandle.getAndSet(handle)
                if (prev != null && prev != handle) {
                    trySend(Unit)
                }
            }

            override fun onLost(network: Network) {
                lastHandle.compareAndSet(network.networkHandle, null)
            }
        }

        val registered = runCatching {
            connectivityManager.registerDefaultNetworkCallback(callback)
            true
        }.getOrDefault(false)

        awaitClose {
            if (registered) {
                runCatching { connectivityManager.unregisterNetworkCallback(callback) }
            }
        }
    }.conflate().flowOn(dispatcherProvider.io).shareIn(
        scope = monitorScope,
        started = SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000L),
        replay = 0
    )

    companion object {
        @Volatile
        private var appConnectivityManager: ConnectivityManager? = null

        fun init(context: Context) {
            if (appConnectivityManager == null) {
                appConnectivityManager = context.applicationContext
                    .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            }
        }

        /** Kiểm tra nhanh thiết bị hiện có kết nối mạng (Wi-Fi / Cellular / Ethernet / VPN) hay không. */
        fun isNetworkAvailable(): Boolean {
            val cm = appConnectivityManager ?: return true
            return try {
                val activeNetwork = cm.activeNetwork ?: return false
                val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            } catch (_: Exception) {
                true
            }
        }
    }
}
