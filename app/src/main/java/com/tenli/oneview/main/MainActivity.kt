package com.tenli.oneview.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.ActivityResult as PlayActivityResult
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.UpdateAvailability
import com.tenli.oneview.TenliApp
import com.tenli.oneview.ui.component.MobileFullScreenOverlay
import com.tenli.oneview.firebase.FcmTokenManager
import com.tenli.oneview.ui.component.enableAppEdgeToEdge
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.features.auth.login.LoginScreen
import com.tenli.oneview.ui.features.splash.SPLASH_ICON_CONTENT_RATIO
import com.tenli.oneview.ui.features.splash.SplashDestination
import com.tenli.oneview.ui.features.splash.SplashHandoffMetrics
import com.tenli.oneview.ui.features.splash.SplashViewModel
import com.tenli.oneview.ui.features.splash.TenliSplashOverlay
import com.tenli.oneview.ui.navigation.AppNavigation
import com.tenli.oneview.ui.navigation.PendingEventNav
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.TenliAIoTTheme
import com.tenli.oneview.ui.theme.ThemeManager
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.LocaleManager
import com.tenli.oneview.ui.utils.PermissionUtils
import com.tenli.oneview.util.EventBus
import kotlinx.coroutines.delay

private const val TAG = "MainActivity"
private const val MAX_IMMEDIATE_UPDATE_RETRIES = 2

/** Các khoá extra mở chi tiết sự kiện (từ FCM data, notification hệ thống hoặc màn cuộc gọi) */
private val EVENT_ID_EXTRA_KEYS = arrayOf(
    "OPEN_EVENT_DETAIL",
    "EVENT_ID",
    "eId",
    "eventId",
    "event_id",
    "id"
)

class MainActivity : ComponentActivity() {

    private val splashViewModel: SplashViewModel by viewModels { SplashViewModel.Factory }
    private var pendingEventNav by mutableStateOf<PendingEventNav?>(null)
    private var showAnimatedSplash by mutableStateOf(false)
    private var splashHandoffMetrics by mutableStateOf<SplashHandoffMetrics?>(null)
    private var isSystemSplashExited by mutableStateOf(false)

    private val appUpdateManager: AppUpdateManager by lazy { AppUpdateManagerFactory.create(this) }
    private var updateRetryCount = 0
    private var hasCompletedInitialResume = false

    /** Kết quả flow cập nhật IMMEDIATE: tránh lặp vô hạn nếu Play Store lỗi (RESULT_IN_APP_UPDATE_FAILED). */
    private val updateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        when (result.resultCode) {
            RESULT_OK -> {
                updateRetryCount = 0
            }
            PlayActivityResult.RESULT_IN_APP_UPDATE_FAILED -> {
                Log.w(TAG, "In-app update failed (RESULT_IN_APP_UPDATE_FAILED), stopping retry loop")
            }
            else -> {
                if (updateRetryCount < MAX_IMMEDIATE_UPDATE_RETRIES) {
                    updateRetryCount++
                    checkUpdate()
                } else {
                    Log.w(TAG, "In-app update retry cap reached ($updateRetryCount), deferring")
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        // Màu icon system bar theo giao diện app ngay từ frame đầu (ThemeManager đã init trong TenliApp.onCreate)
        enableAppEdgeToEdge()

        super.onCreate(savedInstanceState)
        val tenliApp = application as? TenliApp
        tenliApp?.preloadHomeCacheIfNeeded()

        splashScreen.setKeepOnScreenCondition {
            splashViewModel.uiState.value.destination is SplashDestination.Loading
        }
        // Bàn giao liền mạch từ splash tĩnh sang TenliSplashOverlay: đo đúng vị trí & kích thước logo tĩnh rồi
        // giữ thêm 1 nhịp VSync để Compose vẽ frame trùng khít trước khi gỡ lớp splash hệ thống (0 nháy, 0 nhảy).
        splashScreen.setOnExitAnimationListener { provider ->
            if (!showAnimatedSplash) {
                runCatching { provider.remove() }
                return@setOnExitAnimationListener
            }

            val iconView = runCatching { provider.iconView }.getOrNull()
            val handoff = if (iconView != null && iconView.width > 0 && iconView.height > 0) {
                val loc = IntArray(2)
                iconView.getLocationInWindow(loc)
                val iconContainerSizePx = minOf(iconView.width, iconView.height).toFloat()
                SplashHandoffMetrics(
                    iconCenterX = loc[0] + iconView.width * 0.5f,
                    iconCenterY = loc[1] + iconView.height * 0.5f,
                    logoSizePx = iconContainerSizePx * SPLASH_ICON_CONTENT_RATIO
                )
            } else {
                null
            }

            splashHandoffMetrics = handoff
            isSystemSplashExited = true

            if (provider.view.isAttachedToWindow) {
                provider.view.postOnAnimation {
                    runCatching { provider.remove() }
                }
            } else {
                runCatching { provider.remove() }
            }
        }

        // Chỉ xử lý intent & kiểm tra cập nhật ở lần tạo đầu (không lặp lại khi recreate do đổi ngôn ngữ)
        val isInitialCreate = savedInstanceState == null
        if (isInitialCreate) {
            intent.cancelOriginNotificationIfPresent(this)
            intent.extractEventId()?.let { rawId ->
                pendingEventNav = PendingEventNav(eventId = rawId, isColdStart = true)
            }
            // Hiển thị hiệu ứng Splash thương hiệu ở lần mở app bình thường (bỏ qua nếu đi thẳng từ thông báo vào sự kiện)
            showAnimatedSplash = pendingEventNav == null
        }
        // Hoãn tác vụ nền sau Frame 1 (WorkManager, cache tab phụ, kiểm tra cập nhật Play Store) để Splash đóng nhanh nhất
        window.decorView.post {
            tenliApp?.runPostFirstFrameStartup()
            if (isInitialCreate) {
                checkUpdate()
            }
        }

        setContent {
            TenliAIoTTheme {
                val uiState by splashViewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(Unit) {
                    if (EventBus.consumePendingUnauthorized()) {
                        splashViewModel.logout()
                    }
                    EventBus.unauthorized.collect {
                        EventBus.consumePendingUnauthorized()
                        splashViewModel.logout()
                    }
                }

                LaunchedEffect(uiState.destination) {
                    if (uiState.destination is SplashDestination.Login && pendingEventNav != null) {
                        pendingEventNav = null
                        intent.clearEventIdExtras()
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    when (uiState.destination) {
                        is SplashDestination.Login -> {
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.background
                            ) {
                                LoginScreen(
                                    isSplashActive = showAnimatedSplash,
                                    onLoginSuccess = splashViewModel::navigateToMain
                                )
                            }
                        }

                        is SplashDestination.Main -> {
                            val sessionStore = remember(splashViewModel) {
                                splashViewModel.getOrCreateSessionViewModelStore()
                            }
                            AppNavigation(
                                onLogoutRequest = {
                                    pendingEventNav = null
                                    intent.clearEventIdExtras()
                                    splashViewModel.logout()
                                },
                                sessionViewModelStore = sessionStore,
                                pendingEventNav = pendingEventNav,
                                onEventNavConsumed = {
                                    pendingEventNav = null
                                    intent.clearEventIdExtras()
                                }
                            )

                            // Vẽ sau AppNavigation và chỉ hiện khi Splash đã kết thúc để không che hiệu ứng mở màn
                            if (!showAnimatedSplash) {
                                StartupPermissionDialogs()
                            }
                        }

                        is SplashDestination.Loading -> { /* Keep Splash */ }
                    }

                    if (showAnimatedSplash) {
                        TenliSplashOverlay(
                            onFinished = { showAnimatedSplash = false },
                            handoffMetrics = splashHandoffMetrics,
                            isSystemSplashExited = isSystemSplashExited,
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(200f)
                        )
                    }
                }
            }
        }
    }

    override fun attachBaseContext(newBase: Context) {
        val localizedContext = LocaleManager.updateResources(newBase)
        super.attachBaseContext(ThemeManager.applyToBaseContext(localizedContext))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.cancelOriginNotificationIfPresent(this)
        intent.extractEventId()?.let { rawId ->
            // App đang mở sẵn → điều hướng hiển thị ngay chi tiết sự kiện mà không mở lại app
            pendingEventNav = PendingEventNav(eventId = rawId, isColdStart = false)
            intent.clearEventIdExtras()
        }
    }

    override fun onResume() {
        super.onResume()
        if (EventBus.consumePendingUnauthorized()) {
            splashViewModel.logout()
        }
        // Tránh khởi tạo Play Core AppUpdateManager (IPC) đồng bộ ngay trước Frame 1 ở lần mở đầu tiên;
        // lần đầu đã được xử lý trong `decorView.post { checkUpdate() }` sau Frame 1.
        if (!hasCompletedInitialResume) {
            hasCompletedInitialResume = true
            return
        }
        // Tiếp tục flow cập nhật IMMEDIATE nếu đang dở (vd. người dùng thoát app giữa chừng rồi quay lại)
        appUpdateManager.appUpdateInfo.addOnSuccessListener(this) { info ->
            if (info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) {
                startImmediateUpdate(info)
            }
        }
    }

    private fun checkUpdate() {
        appUpdateManager.appUpdateInfo.addOnSuccessListener(this) { info ->
            val availability = info.updateAvailability()
            if ((availability == UpdateAvailability.UPDATE_AVAILABLE ||
                    availability == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS) &&
                info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
            ) {
                startImmediateUpdate(info)
            }
        }
    }

    private fun startImmediateUpdate(info: AppUpdateInfo) {
        try {
            appUpdateManager.startUpdateFlowForResult(
                info,
                updateLauncher,
                AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Cannot start in-app update flow", e)
        }
    }
}

private fun Intent.extractEventId(): String? =
    EVENT_ID_EXTRA_KEYS.firstNotNullOfOrNull { key ->
        getStringExtra(key)?.takeIf { it.isNotBlank() }
    }

private fun Intent.clearEventIdExtras() {
    EVENT_ID_EXTRA_KEYS.forEach { removeExtra(it) }
    removeExtra("NOTIFICATION_ID")
}

private fun Intent.cancelOriginNotificationIfPresent(context: Context) {
    runCatching {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager ?: return
        val notifId = getIntExtra("NOTIFICATION_ID", 0)
        if (notifId != 0) {
            nm.cancel(notifId)
        }
        extractEventId()?.takeIf { it.isNotEmpty() }?.let { eId ->
            nm.cancel(eId.hashCode())
        }
    }
}

enum class CallPermissionStep { NOTIFICATION, OVERLAY, BATTERY }

/**
 * Xin quyền thông báo (Android 13+) và kiểm tra quyền cuộc gọi:
 * - Nếu tài khoản đăng nhập / mở ứng dụng mà ĐÃ CÓ bài AI được phân quyền đang bật "Cuộc gọi"
 *   (`requiresCallPermissions == true`): BẮT BUỘC phải cấp đủ quyền (ẩn nút "Để sau", ẩn dấu X và không cho đóng sheet).
 * - Nếu chưa có bài AI nào bật "Cuộc gọi": không hỏi quyền Overlay / Duy trì kết nối khi vào app.
 */
@Composable
private fun StartupPermissionDialogs() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val manufacturer = remember { Build.MANUFACTURER.lowercase() }
    val isChinesePhone = remember(manufacturer) { PermissionUtils.isChineseOemDevice(manufacturer) }
    val callCheckState by PermissionUtils.callPermissionCheckState.collectAsStateWithLifecycle()

    val needsInitialRuntimeNotificationRequest = remember {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    }

    var activeStep by remember { mutableStateOf<CallPermissionStep?>(null) }
    var dismissedInSession by remember { mutableStateOf(emptySet<CallPermissionStep>()) }
    // Khởi tạo đồng bộ = true ngay từ frame đầu trên máy mới cài để tuyệt đối không bật bottom sheet phía sau hộp thoại xin quyền hệ thống
    var isRequestingNotification by remember { mutableStateOf(needsInitialRuntimeNotificationRequest) }
    var grantedNotificationInLauncher by remember { mutableStateOf(false) }
    var hasNotificationPerm by remember {
        mutableStateOf(PermissionUtils.isNotificationEnabled(context))
    }
    var awaitingSettingsReturn by remember { mutableStateOf(false) }

    fun refreshDialogs(
        checkState: PermissionUtils.CallPermissionCheckState = PermissionUtils.callPermissionCheckState.value
    ) {
        val osEnabled = PermissionUtils.isNotificationEnabled(context)
        if (osEnabled) {
            grantedNotificationInLauncher = false
        }
        val effectiveHasNotificationPerm = osEnabled || grantedNotificationInLauncher
        hasNotificationPerm = effectiveHasNotificationPerm

        // Chờ đóng xong hộp thoại xin quyền hệ thống VÀ chờ API kiểm tra xong xem tài khoản có bài AI bật "Cuộc gọi" hay không
        // mới quyết định hiển thị hoặc ẩn bottom sheet cấp quyền.
        if (isRequestingNotification || !checkState.isResolved) {
            activeStep = null
            return
        }

        activeStep = if (checkState.requiresCallPermissions) {
            // Bắt buộc cấp đủ các quyền phục vụ Cuộc gọi khẩn cấp (bỏ qua trạng thái "Để sau")
            when {
                !effectiveHasNotificationPerm -> CallPermissionStep.NOTIFICATION
                !PermissionUtils.isEmergencyCallPermissionGranted(context) -> CallPermissionStep.OVERLAY
                !PermissionUtils.isIgnoringBattery(context) -> CallPermissionStep.BATTERY
                else -> null
            }
        } else {
            when {
                !effectiveHasNotificationPerm && CallPermissionStep.NOTIFICATION !in dismissedInSession ->
                    CallPermissionStep.NOTIFICATION
                else -> null
            }
        }
    }

    LaunchedEffect(hasNotificationPerm) {
        if (hasNotificationPerm) {
            FcmTokenManager.registerDevicePushTokenAsync(force = false)
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        isRequestingNotification = false
        if (granted) {
            grantedNotificationInLauncher = true
        } else {
            dismissedInSession = dismissedInSession + CallPermissionStep.NOTIFICATION
        }
        refreshDialogs()
    }

    LaunchedEffect(Unit) {
        if (needsInitialRuntimeNotificationRequest) {
            isRequestingNotification = true
            activeStep = null
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    var resumeTick by remember { mutableIntStateOf(0) }

    // Phản hồi ngay khi đồng bộ cấu hình từ API hoàn tất
    LaunchedEffect(callCheckState) {
        refreshDialogs(callCheckState)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshDialogs()
                if (activeStep != null || awaitingSettingsReturn) {
                    resumeTick++
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Trên Android, khi bật "Không hạn chế pin" (Unrestricted) hoặc "Hiển thị trên ứng dụng khác" rồi bấm Back ngay,
    // Settings của hệ thống ghi whitelist bất đồng bộ (trễ ~150ms - 1000ms sau khi MainActivity.onResume chạy).
    // Chỉ kiểm tra có giới hạn tối đa 4 lần sau ON_RESUME khi sheet đang mở hoặc vừa quay lại từ Settings, rồi dừng hẳn.
    LaunchedEffect(resumeTick) {
        if (resumeTick == 0) return@LaunchedEffect
        val shouldRecheck = activeStep != null || awaitingSettingsReturn
        awaitingSettingsReturn = false
        if (!shouldRecheck || isRequestingNotification || !callCheckState.isResolved) return@LaunchedEffect
        val recheckDelaysMs = longArrayOf(200L, 400L, 800L, 1000L)
        for (waitMs in recheckDelaysMs) {
            if (activeStep == null) break
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) break
            delay(waitMs)
            refreshDialogs()
            if (activeStep == null) break
        }
    }

    val currentStep = activeStep ?: return
    val isMandatory = callCheckState.requiresCallPermissions

    CallPermissionStepSheet(
        step = currentStep,
        isMandatory = isMandatory,
        onConfirmStep = { step ->
            awaitingSettingsReturn = true
            if (!isMandatory) {
                activeStep = null
            }
            when (step) {
                CallPermissionStep.NOTIFICATION -> PermissionUtils.openAppDetailsSettings(context)
                CallPermissionStep.OVERLAY -> PermissionUtils.openEmergencyCallPermissionSettings(
                    context = context,
                    preferManufacturerSettings = isChinesePhone
                )
                CallPermissionStep.BATTERY -> PermissionUtils.openAppDetailsSettings(context)
            }
        },
        onDismiss = {
            if (!isMandatory) {
                dismissedInSession = dismissedInSession + currentStep
                activeStep = null
            }
        }
    )
}

@Composable
fun CallPermissionStepSheet(
    step: CallPermissionStep,
    isMandatory: Boolean,
    onConfirmStep: (CallPermissionStep) -> Unit,
    onDismiss: () -> Unit
) {
    val isEn = rememberIsEnglish()
    val manufacturer = remember { Build.MANUFACTURER.lowercase() }
    val isChinesePhone = remember(manufacturer) { PermissionUtils.isChineseOemDevice(manufacturer) }
    val strongTextColor = MaterialTheme.appColors.textStrong

    when (step) {
        CallPermissionStep.NOTIFICATION -> PermissionExplanationDialog(
            title = if (isEn) "Enable Alert Notifications" else "Bật thông báo cảnh báo",
            description = remember(isEn, strongTextColor) { notificationDescription(isEn, strongTextColor) },
            isMandatory = isMandatory,
            onConfirm = { onConfirmStep(CallPermissionStep.NOTIFICATION) },
            onDismiss = onDismiss
        )

        CallPermissionStep.OVERLAY -> PermissionExplanationDialog(
            title = when {
                isEn && isChinesePhone -> "Special Background Permissions"
                isEn -> "Display Over Other Apps"
                isChinesePhone -> "Quyền chạy nền đặc biệt"
                else -> "Quyền hiển thị cuộc gọi"
            },
            description = remember(isEn, isChinesePhone, strongTextColor) {
                overlayDescription(isEn, isChinesePhone, manufacturer, strongTextColor)
            },
            isMandatory = isMandatory,
            onConfirm = { onConfirmStep(CallPermissionStep.OVERLAY) },
            onDismiss = onDismiss
        )

        CallPermissionStep.BATTERY -> PermissionExplanationDialog(
            title = if (isEn) "Keep Connection Active" else "Duy trì kết nối",
            description = remember(isEn, strongTextColor) { batteryDescription(isEn, strongTextColor) },
            isMandatory = isMandatory,
            onConfirm = { onConfirmStep(CallPermissionStep.BATTERY) },
            onDismiss = onDismiss
        )
    }
}

/** Ghép chuỗi có các đoạn in đậm: phần tử ở vị trí lẻ (1, 3, 5...) được in đậm rõ nét. */
private fun boldSegments(strongColor: Color, vararg segments: String): AnnotatedString = buildAnnotatedString {
    segments.forEachIndexed { index, text ->
        if (index % 2 == 1) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = strongColor)) { append(text) }
        } else {
            append(text)
        }
    }
}

private fun notificationDescription(isEn: Boolean, strongColor: Color): AnnotatedString = if (isEn) {
    boldSegments(
        strongColor,
        "Notification permission is disabled. You ",
        "will not receive emergency alert calls and notifications",
        " from the AI system.\n\nPlease tap ",
        "Set up now",
        " and enable ",
        "Allow notifications",
        " to stay protected."
    )
} else {
    boldSegments(
        strongColor,
        "Quyền thông báo đang bị tắt. Điều này sẽ khiến bạn ",
        "không thể nhận được cuộc gọi và tin nhắn cảnh báo khẩn cấp",
        " từ hệ thống AI.\n\nVui lòng nhấn ",
        "Thiết lập ngay",
        " và bật mục ",
        "Cho phép thông báo",
        " để bảo vệ an toàn cho ngôi nhà."
    )
}

private fun overlayDescription(
    isEn: Boolean,
    isChinesePhone: Boolean,
    manufacturer: String,
    strongColor: Color
): AnnotatedString {
    val brand = manufacturer.uppercase()
    return when {
        isEn && isChinesePhone -> boldSegments(
            strongColor,
            "To receive reliable alert calls on ", brand, " devices, please enable:\n\n• ",
            "Show on Lock screen", "\n\n• ",
            "Autostart", "\n\n• ",
            "Display pop-up windows"
        )
        isEn -> boldSegments(
            strongColor,
            "To display alert screens immediately during emergencies, please allow:\n\n• ",
            "Display over other apps"
        )
        isChinesePhone -> boldSegments(
            strongColor,
            "Để nhận cuộc gọi cảnh báo ổn định trên máy ", brand, ", vui lòng bật các mục sau:\n\n• ",
            "Hiển thị trên màn hình khóa", "\n\n• ",
            "Tự khởi chạy", "\n\n• ",
            "Hiển thị cửa sổ pop-up"
        )
        else -> boldSegments(
            strongColor,
            "Để màn hình cảnh báo hiển thị ngay lập tức khi có sự kiện khẩn cấp, vui lòng cho phép mục:\n\n• ",
            "Hiển thị trên các ứng dụng khác"
        )
    }
}

private fun batteryDescription(isEn: Boolean, strongColor: Color): AnnotatedString = if (isEn) {
    boldSegments(
        strongColor,
        "To avoid missing alerts while your phone is asleep, please:\n\n• Select ",
        "App battery usage",
        " (or Battery).\n\n• Choose ",
        "Unrestricted",
        " so the app runs reliably."
    )
} else {
    boldSegments(
        strongColor,
        "Để không bỏ lỡ cảnh báo khi điện thoại đang ở chế độ ngủ, vui lòng thực hiện:\n\n• Chọn mục ",
        "Mức sử dụng Pin của ứng dụng",
        " (hoặc Pin).\n\n• Tích chọn chế độ ",
        "Không hạn chế (Unrestricted)",
        " để App luôn chạy ổn định."
    )
}

/** Bottom sheet giải thích lý do cần quyền, kiểu iOS grouped sheet của bản PWA. */
@Composable
fun PermissionExplanationDialog(
    title: String,
    description: AnnotatedString,
    icon: ImageVector = LucideIcons.Bell,
    isMandatory: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val backdropInteraction = remember { MutableInteractionSource() }
    val sheetInteraction = remember { MutableInteractionSource() }
    val buttonShape = RoundedCornerShape(spacing.radiusCompact)

    MobileFullScreenOverlay(
        onDismissRequest = onDismiss,
        dismissible = !isMandatory
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!isMandatory) {
                        Modifier.clickable(
                            interactionSource = backdropInteraction,
                            indication = null,
                            onClick = onDismiss
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = spacing.contentMaxWidth)
                    // Chặn click xuyên xuống lớp nền (không đóng sheet khi chạm vào nội dung)
                    .clickable(interactionSource = sheetInteraction, indication = null, onClick = {}),
                shape = RoundedCornerShape(topStart = spacing.radiusLarge, topEnd = spacing.radiusLarge),
                color = colors.surfaceGrouped
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = spacing.space16)
                        .padding(top = if (isMandatory) spacing.space16 else spacing.space10, bottom = spacing.space20),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isMandatory) {
                        Box(
                            modifier = Modifier
                                .width(spacing.sheetHandleWidth)
                                .height(spacing.sheetHandleHeight)
                                .clip(CircleShape)
                                .background(colors.handle)
                        )
                        Spacer(modifier = Modifier.height(spacing.space10))
                    }

                    // Icon ở giữa trên cùng, nút đóng (X) ở góc phải trên (ẩn dấu X khi bắt buộc cấp quyền)
                    Box(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = spacing.space4)
                                .size(spacing.avatarLarge)
                                .clip(RoundedCornerShape(spacing.radiusMedium))
                                .background(colors.accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(spacing.space28)
                            )
                        }

                        if (!isMandatory) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(spacing.avatarSmall)
                                    .clip(CircleShape)
                                    .background(colors.closeButtonBg)
                                    .clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LucideIcons.X,
                                    contentDescription = if (isEn) "Close" else "Đóng",
                                    tint = colors.textSubtle,
                                    modifier = Modifier.size(spacing.iconSmall)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.space14))

                    // Dưới icon là Tiêu đề căn giữa rõ nét
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.textStrong,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.space8)
                    )

                    Spacer(modifier = Modifier.height(spacing.space16))

                    // Dưới tiêu đề là Nội dung với màu chữ rõ ràng, độ tương phản cao
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textBody,
                        textAlign = TextAlign.Start,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.space8)
                    )

                    Spacer(modifier = Modifier.height(spacing.space20))

                    if (isMandatory) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(spacing.buttonHeight)
                                .clip(buttonShape)
                                .background(colors.accent)
                                .clickable(onClick = onConfirm),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isEn) "Set up now" else "Thiết lập ngay",
                                color = colors.onAccent,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing.space10)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(spacing.buttonHeight)
                                    .clip(buttonShape)
                                    .background(colors.buttonSecondaryBg)
                                    .clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isEn) "Later" else "Để sau",
                                    color = colors.textStrong,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(spacing.buttonHeight)
                                    .clip(buttonShape)
                                    .background(colors.accent)
                                    .clickable(onClick = onConfirm),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isEn) "Set up now" else "Thiết lập ngay",
                                    color = colors.onAccent,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
