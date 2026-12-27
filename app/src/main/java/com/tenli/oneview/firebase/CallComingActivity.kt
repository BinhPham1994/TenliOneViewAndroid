package com.tenli.oneview.firebase

import android.app.ActivityOptions
import android.app.KeyguardManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import android.window.SplashScreen
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.app.NotificationCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.tenli.oneview.R
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.main.MainActivity
import com.tenli.oneview.service.NotificationChannels
import com.tenli.oneview.ui.component.enableAppEdgeToEdge
import com.tenli.oneview.ui.theme.TenliAIoTTheme
import com.tenli.oneview.ui.utils.AppState
import com.tenli.oneview.ui.utils.LocaleManager
import com.tenli.oneview.util.EventBus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Tự đóng màn cuộc gọi (và hiện thông báo cuộc gọi nhỡ) sau khoảng thời gian này */
private const val CALL_TIMEOUT_MS = 30_000L
private const val MISSED_CALL_CHANNEL_ID = NotificationChannels.EVENT
private const val EXTRA_TITLE = "TITLE"
private const val EXTRA_BODY = "BODY"
private const val EXTRA_URL = "URL"
private const val EXTRA_EID = "EID"
private const val EXTRA_NOTIFICATION_ID = "NOTIFICATION_ID"
private const val EXTRA_EVENT_TYPE = "EVENT_TYPE"
private const val EXTRA_CAMERA_UUID = "CAMERA_UUID"
private const val EXTRA_CAMERA_NAME = "CAMERA_NAME"
private const val EXTRA_EVENT_TIME = "EVENT_TIME"
private const val EXTRA_EVENT_ID = "EVENT_ID"
private const val EXTRA_FROM_CALL = "FROM_CALL"

private fun Intent.toIncomingCall() = IncomingCall(
    title = getStringExtra(EXTRA_TITLE) ?: "Cảnh báo an ninh",
    body = getStringExtra(EXTRA_BODY) ?: "",
    imageUrl = getStringExtra(EXTRA_URL),
    eventId = getStringExtra(EXTRA_EID).orEmpty(),
    notificationId = getIntExtra(EXTRA_NOTIFICATION_ID, 0),
    eventType = getStringExtra(EXTRA_EVENT_TYPE).orEmpty(),
    cameraUuid = getStringExtra(EXTRA_CAMERA_UUID).orEmpty(),
    cameraName = getStringExtra(EXTRA_CAMERA_NAME).orEmpty(),
    eventTime = getDoubleExtra(EXTRA_EVENT_TIME, 0.0)
)

class CallComingActivity : ComponentActivity() {

    private val viewModel: CallComingViewModel by viewModels { CallComingViewModel.Factory }
    private lateinit var ringtoneController: CallRingtoneController
    private var timeoutJob: Job? = null
    private var callStartedAtElapsedMs: Long = 0L
    private var hasUserInteracted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableAppEdgeToEdge()
        super.onCreate(savedInstanceState)
        setupWindowFlags()

        ringtoneController = CallRingtoneController(applicationContext, lifecycleScope)
        UserSession.ensureRestored()
        val initialCall = intent.toIncomingCall()
        // Chống race khi người dùng vừa bấm "Từ chối" trên banner Heads-Up trước khi Activity kịp mở
        if (EventBus.wasCallRecentlyDismissed(initialCall.eventId, initialCall.notificationId)) {
            closeCall(initialCall.eventId, initialCall.notificationId)
            return
        }

        AppState.isShowCallActivity = true
        callStartedAtElapsedMs = SystemClock.elapsedRealtime()
        viewModel.onIncomingCall(initialCall)
        cancelCallNotification(initialCall.eventId, initialCall.notificationId)
        startRinging()
        scheduleTimeout()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                declineCall()
            }
        })

        lifecycleScope.launch {
            EventBus.callDismissed.collect { dismissedNotifId ->
                val current = viewModel.uiState.value.call
                if (dismissedNotifId == 0 ||
                    dismissedNotifId == current.notificationId ||
                    (current.eventId.isNotEmpty() && dismissedNotifId == current.eventId.hashCode())
                ) {
                    closeCall(current.eventId, current.notificationId)
                }
            }
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            TenliAIoTTheme {
                CallScreenContent(
                    call = uiState.call,
                    enrichedEvent = uiState.enrichedEvent,
                    enrichedCamera = uiState.enrichedCamera,
                    enrichedAiService = uiState.enrichedAiService,
                    enrichedProfiles = uiState.enrichedProfiles,
                    enrichedGroups = uiState.enrichedGroups,
                    onUserInteract = ::onUserInteract,
                    onDecline = ::declineCall,
                    onAccept = ::acceptCall
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppState.isShowCallActivity = true
        EventMessagingService.releaseIncomingCallWakeLock()
        val current = viewModel.uiState.value.call
        cancelCallNotification(current.eventId, current.notificationId)
        if (!hasUserInteracted && callStartedAtElapsedMs > 0L) {
            val elapsed = SystemClock.elapsedRealtime() - callStartedAtElapsedMs
            val remaining = CALL_TIMEOUT_MS - elapsed
            if (remaining <= 0L) {
                showMissedCallNotification(applicationContext, current.title, current.body, current.eventId)
                closeCall(current.eventId, current.notificationId)
            } else if (timeoutJob?.isActive != true) {
                scheduleTimeout(remaining)
            }
        }
    }

    /** singleInstance: cảnh báo mới đến khi màn đang mở → cập nhật nội dung và đếm lại thời gian chờ */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val previous = viewModel.uiState.value.call
        val next = intent.toIncomingCall()
        cancelCallNotification(previous.eventId, previous.notificationId)
        cancelCallNotification(next.eventId, next.notificationId)
        if (next.eventId.isNotEmpty() && next.eventId == previous.eventId) {
            if (!hasUserInteracted && !ringtoneController.isPlaying) startRinging()
            return
        }
        hasUserInteracted = false
        callStartedAtElapsedMs = SystemClock.elapsedRealtime()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setIntent(intent)
        viewModel.onIncomingCall(next)
        if (!ringtoneController.isPlaying) startRinging()
        scheduleTimeout()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        stopRinging()
    }

    override fun onStop() {
        super.onStop()
        stopRinging()
        timeoutJob?.cancel()
        timeoutJob = null
        AppState.isShowCallActivity = false
        EventMessagingService.releaseIncomingCallWakeLock()
    }

    override fun onDestroy() {
        timeoutJob?.cancel()
        stopRinging()
        AppState.isShowCallActivity = false
        EventMessagingService.releaseIncomingCallWakeLock()
        super.onDestroy()
    }

    private fun onUserInteract() {
        hasUserInteracted = true
        timeoutJob?.cancel()
        timeoutJob = null
        stopRinging()
    }

    private fun startRinging() {
        ringtoneController.start(shouldKeepLooping = { !hasUserInteracted })
    }

    private fun stopRinging(clearKeepScreenOn: Boolean = true) {
        if (::ringtoneController.isInitialized) {
            ringtoneController.stop()
        }
        if (clearKeepScreenOn) {
            runCatching {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    private fun scheduleTimeout(delayMs: Long = CALL_TIMEOUT_MS) {
        timeoutJob?.cancel()
        if (hasUserInteracted) return
        timeoutJob = lifecycleScope.launch {
            delay(delayMs.coerceAtLeast(0L))
            if (hasUserInteracted) return@launch
            val current = viewModel.uiState.value.call
            showMissedCallNotification(applicationContext, current.title, current.body, current.eventId)
            closeCall(current.eventId, current.notificationId)
        }
    }

    private fun declineCall() {
        val current = viewModel.uiState.value.call
        closeCall(current.eventId, current.notificationId)
    }

    private fun acceptCall() {
        val current = viewModel.uiState.value.call
        hasUserInteracted = true
        timeoutJob?.cancel()
        stopRinging()
        cancelCallNotification(current.eventId, current.notificationId)

        val openMainAndFinish = {
            runCatching {
                startActivity(
                    Intent(this, MainActivity::class.java).apply {
                        putExtra(EXTRA_EVENT_ID, current.eventId)
                        putExtra(EXTRA_FROM_CALL, true)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    }
                )
            }
            finishAndRemoveTask()
        }

        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (keyguardManager?.isKeyguardLocked == true) {
            keyguardManager.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        openMainAndFinish()
                    }

                    override fun onDismissError() {
                        openMainAndFinish()
                    }

                    // Người dùng huỷ màn mở khoá: vẫn mở app (hiện ngay sau khi mở khoá) thay vì kẹt màn cuộc gọi im lặng
                    override fun onDismissCancelled() {
                        openMainAndFinish()
                    }
                }
            )
        } else {
            openMainAndFinish()
        }
    }

    private fun closeCall(eventId: String, notificationId: Int) {
        timeoutJob?.cancel()
        stopRinging()
        cancelCallNotification(eventId, notificationId)
        finishAndRemoveTask()
    }

    /** Huỷ thông báo cuộc gọi (EventMessagingService đăng với id = notificationId hoặc eventId.hashCode()) */
    private fun cancelCallNotification(eventId: String, notificationId: Int = 0) {
        runCatching {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (notificationId != 0) {
                notificationManager.cancel(notificationId)
            }
            if (eventId.isNotEmpty()) {
                notificationManager.cancel(eventId.hashCode())
            }
        }
    }

    private fun setupWindowFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }

        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
    }
}

private fun showMissedCallNotification(context: Context, title: String, body: String, eId: String) {
    val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
    val notifId = if (eId.isNotEmpty()) eId.hashCode() + 1 else (System.currentTimeMillis().toInt() + 1)
    val isEn = LocaleManager.getLocale(context).startsWith("en", ignoreCase = true)

    val intent = Intent(context, MainActivity::class.java).apply {
        putExtra(EXTRA_EVENT_ID, eId)
        putExtra("FROM_NOTIFICATION", true)
        putExtra(EXTRA_NOTIFICATION_ID, notifId)
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
    }

    val splashOptions = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
            ActivityOptions.makeBasic()
                .setSplashScreenStyle(SplashScreen.SPLASH_SCREEN_STYLE_ICON)
                .toBundle()
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            ActivityOptions.makeBasic().toBundle().apply {
                putInt("android.activity.splashScreenStyle", 1)
            }
        }
        else -> null
    }

    val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    val pendingIntent = runCatching {
        PendingIntent.getActivity(context, notifId, intent, piFlags, splashOptions)
    }.getOrElse {
        PendingIntent.getActivity(context, notifId, intent, piFlags)
    }

    val missedTitle = if (isEn) "Missed alert: $title" else "Cuộc gọi nhỡ: $title"
    val missedBody = body.takeIf { it.isNotBlank() }
        ?: if (isEn) "Tap to view security alert event" else "Bấm để xem lại sự kiện cảnh báo"

    val missedCallBuilder = NotificationCompat.Builder(context, MISSED_CALL_CHANNEL_ID)
        .setSmallIcon(R.mipmap.app_icon_notify)
        .setContentTitle(missedTitle)
        .setContentText(missedBody)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .setCategory(NotificationCompat.CATEGORY_MESSAGE)

    runCatching {
        notificationManager.notify(notifId, missedCallBuilder.build())
    }
}
