package com.tenli.oneview.ui.features.main

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tenli.oneview.R
import com.tenli.oneview.main.CallPermissionStep
import com.tenli.oneview.main.CallPermissionStepSheet
import com.tenli.oneview.ui.component.IconBadge
import com.tenli.oneview.ui.component.MobileNativeBottomSheet
import com.tenli.oneview.ui.component.SheetActionButtons
import com.tenli.oneview.ui.component.WaveDotsLoading
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.PermissionUtils
import kotlinx.coroutines.delay

internal fun hasOsNotificationPermission(context: Context): Boolean {
    val enabledByManager = NotificationManagerCompat.from(context).areNotificationsEnabled()
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        enabledByManager &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    } else {
        enabledByManager
    }
}

private fun hasOverlayPermission(context: Context): Boolean {
    return PermissionUtils.isEmergencyCallPermissionGranted(context)
}

private sealed interface PendingCallActivation {
    data class SwitchToCall(val moduleKey: String, val moduleEnabled: Boolean) : PendingCallActivation
    data class EnableCallModule(val moduleKey: String) : PendingCallActivation
    data object EnableMasterPush : PendingCallActivation
    data class ManualStep(val step: CallPermissionStep) : PendingCallActivation
}

@Composable
internal fun MobileNotificationConfigScreen(
    viewModel: MainViewModel,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.notificationConfigState.collectAsStateWithLifecycle()

    val scrollState = rememberScrollState()
    var isAiModulesExpanded by rememberSaveable { mutableStateOf(false) }

    var hasOsPermission by remember { mutableStateOf(hasOsNotificationPermission(context)) }
    var hasOverlayPerm by remember { mutableStateOf(hasOverlayPermission(context)) }
    var hasBatteryPerm by remember { mutableStateOf(PermissionUtils.isIgnoringBattery(context)) }
    var pendingCallActivation by remember { mutableStateOf<PendingCallActivation?>(null) }
    val isChinesePhone = remember { PermissionUtils.isChineseOemDevice() }

    val tryCompletePendingCallActivation: () -> Unit = {
        val osOk = hasOsNotificationPermission(context)
        val overlayOk = hasOverlayPermission(context)
        val batteryOk = PermissionUtils.isIgnoringBattery(context)
        hasOsPermission = osOk
        hasOverlayPerm = overlayOk
        hasBatteryPerm = batteryOk

        when (val pending = pendingCallActivation) {
            null -> Unit
            is PendingCallActivation.ManualStep -> {
                val granted = when (pending.step) {
                    CallPermissionStep.NOTIFICATION -> osOk
                    CallPermissionStep.OVERLAY -> overlayOk
                    CallPermissionStep.BATTERY -> batteryOk
                }
                if (granted) {
                    pendingCallActivation = null
                }
            }
            is PendingCallActivation.SwitchToCall -> {
                if (osOk && overlayOk && batteryOk) {
                    pendingCallActivation = null
                    viewModel.updateAiModuleNotifyConfig(
                        moduleKey = pending.moduleKey,
                        enabled = pending.moduleEnabled,
                        alarmMode = AiAlarmMode.Call
                    )
                }
            }
            is PendingCallActivation.EnableCallModule -> {
                if (osOk && overlayOk && batteryOk) {
                    pendingCallActivation = null
                    viewModel.updateAiModuleNotifyConfig(
                        moduleKey = pending.moduleKey,
                        enabled = true,
                        alarmMode = AiAlarmMode.Call
                    )
                }
            }
            PendingCallActivation.EnableMasterPush -> {
                if (osOk && overlayOk && batteryOk) {
                    pendingCallActivation = null
                    viewModel.setPushNotificationsEnabled(true, hasOsPermission = true)
                }
            }
        }
    }

    val latestTryCompletePendingCallActivation by rememberUpdatedState(tryCompletePendingCallActivation)
    var awaitingSettingsReturn by remember { mutableStateOf(false) }
    var settingsReturnTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        var hasObservedInitialResume = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                latestTryCompletePendingCallActivation()
                if (hasObservedInitialResume && awaitingSettingsReturn) {
                    awaitingSettingsReturn = false
                    settingsReturnTick++
                }
                hasObservedInitialResume = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(settingsReturnTick) {
        if (settingsReturnTick <= 0) return@LaunchedEffect
        val recheckDelaysMs = longArrayOf(200L, 200L, 400L, 200L)
        for (waitMs in recheckDelaysMs) {
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
            val isSatisfied = when (val pending = pendingCallActivation) {
                null -> hasOsPermission && hasOverlayPerm && hasBatteryPerm
                is PendingCallActivation.ManualStep -> when (pending.step) {
                    CallPermissionStep.NOTIFICATION -> hasOsPermission
                    CallPermissionStep.OVERLAY -> hasOverlayPerm
                    CallPermissionStep.BATTERY -> hasBatteryPerm
                }
                else -> hasOsPermission && hasOverlayPerm && hasBatteryPerm
            }
            if (isSatisfied) return@LaunchedEffect
            delay(waitMs)
            if (!lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return@LaunchedEffect
            latestTryCompletePendingCallActivation()
        }
    }

    val openAppNotificationSettings: () -> Unit = {
        try {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
            awaitingSettingsReturn = true
            context.startActivity(intent)
        } catch (_: Exception) {
            awaitingSettingsReturn = false
        }
    }

    val openOverlayPermissionSettings: () -> Unit = {
        awaitingSettingsReturn = true
        PermissionUtils.openEmergencyCallPermissionSettings(
            context = context,
            preferManufacturerSettings = isChinesePhone
        )
    }

    val openBatteryPermissionSettings: () -> Unit = {
        awaitingSettingsReturn = true
        PermissionUtils.openAppDetailsSettings(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        tryCompletePendingCallActivation()
        // Đang trong luồng cấp quyền cuộc gọi (sheet các bước) thì không bật Cài đặt hệ thống đè lên sheet
        if (!granted && !hasOsPermission && pendingCallActivation == null) {
            openAppNotificationSettings()
        }
    }

    val requestOrOpenPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openAppNotificationSettings()
        }
    }

    val isEn = rememberIsEnglish()
    var pendingPushState by remember { mutableStateOf<Boolean?>(null) }

    val applyPushNotificationChange: (Boolean) -> Unit = { nextVal ->
        val hasAnyCallSelected = state.aiModules.any { it.enabled && it.alarmMode == AiAlarmMode.Call }
        val allCallPermsGranted = hasOsPermission && hasOverlayPerm && hasBatteryPerm
        if (nextVal && hasAnyCallSelected && !allCallPermsGranted) {
            pendingCallActivation = PendingCallActivation.EnableMasterPush
        } else {
            if (nextVal && !hasOsPermission) {
                requestOrOpenPermission()
            }
            viewModel.setPushNotificationsEnabled(nextVal, hasOsPermission)
        }
    }

    val handleModuleToggleEnabled: (AiModuleNotifyConfig, Boolean) -> Unit = { moduleConfig, nextEnabled ->
        val allCallPermsGranted = hasOsPermission && hasOverlayPerm && hasBatteryPerm
        if (nextEnabled &&
            state.pushEnabled &&
            moduleConfig.alarmMode == AiAlarmMode.Call &&
            !allCallPermsGranted
        ) {
            pendingCallActivation = PendingCallActivation.EnableCallModule(moduleConfig.moduleKey)
        } else {
            viewModel.updateAiModuleNotifyConfig(
                moduleKey = moduleConfig.moduleKey,
                enabled = nextEnabled,
                alarmMode = moduleConfig.alarmMode
            )
        }
    }

    val handleModuleSelectAlarmMode: (AiModuleNotifyConfig, AiAlarmMode) -> Unit = { moduleConfig, nextMode ->
        val allCallPermsGranted = hasOsPermission && hasOverlayPerm && hasBatteryPerm
        if (nextMode == AiAlarmMode.Call &&
            state.pushEnabled &&
            moduleConfig.enabled &&
            !allCallPermsGranted
        ) {
            pendingCallActivation = PendingCallActivation.SwitchToCall(
                moduleKey = moduleConfig.moduleKey,
                moduleEnabled = moduleConfig.enabled
            )
        } else if (nextMode != moduleConfig.alarmMode) {
            viewModel.updateAiModuleNotifyConfig(
                moduleKey = moduleConfig.moduleKey,
                enabled = moduleConfig.enabled,
                alarmMode = nextMode
            )
        }
    }

    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val backgroundColor = colors.pageBg

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .statusBarsPadding()
    ) {
        SettingSubPageHeader(
            title = stringResource(id = R.string.setting_notifications),
            onBackClick = onBackClick,
            backgroundColor = backgroundColor
        )

        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                WaveDotsLoading(dotColor = colors.accent)
            }
        } else {
            var callPermsHeightPx by remember { mutableIntStateOf(-1) }
            var prevCallPermsHeightPx by remember { mutableIntStateOf(-1) }
            LaunchedEffect(callPermsHeightPx) {
                if (callPermsHeightPx < 0) return@LaunchedEffect
                val previous = prevCallPermsHeightPx
                prevCallPermsHeightPx = callPermsHeightPx
                if (previous >= 0) {
                    val deltaPx = callPermsHeightPx - previous
                    if (deltaPx != 0 && scrollState.value > 0) {
                        scrollState.scrollBy(deltaPx.toFloat())
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = spacing.contentMaxWidth)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(spacing.space10)
                ) {
                    val sectionHeaderModifier = Modifier.padding(start = spacing.space4, bottom = spacing.space6)
                    val hasAnyCallModuleSelected = remember(state.aiModules) {
                        state.aiModules.any { it.enabled && it.alarmMode == AiAlarmMode.Call }
                    }

                    SettingsSectionHeader(
                        text = if (isEn) "Device Permissions" else "Quyền trên thiết bị",
                        modifier = sectionHeaderModifier
                    )
                    SettingsGroupCard {
                        if (hasOsPermission) {
                            NotificationSettingRow(
                                icon = LucideIcons.CheckCircle,
                                iconColor = colors.success,
                                title = if (isEn) "Notification permission" else "Quyền thông báo",
                                subtitle = if (isEn) "This device is ready to receive alerts." else "Thiết bị này đã sẵn sàng nhận cảnh báo."
                            ) {
                                StatusChip(
                                    text = if (isEn) "Enabled" else "Đang bật",
                                    color = colors.success
                                )
                            }
                        } else {
                            NotificationSettingRow(
                                icon = LucideIcons.Bell,
                                iconColor = colors.warning,
                                title = if (isEn) "Notification permission" else "Quyền thông báo",
                                subtitle = if (isEn) {
                                    "Notification permission is required to receive alerts for new events."
                                } else {
                                    "Cần cấp quyền thông báo để nhận cảnh báo khi có sự kiện mới."
                                }
                            ) {
                                StatusChip(
                                    text = if (isEn) "Grant now" else "Cấp quyền ngay",
                                    color = colors.accent,
                                    onClick = requestOrOpenPermission
                                )
                            }
                        }

                        val showOverlayRow = hasOverlayPerm || hasAnyCallModuleSelected
                        val showBatteryRow = hasBatteryPerm || hasAnyCallModuleSelected

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { size ->
                                    callPermsHeightPx = size.height
                                }
                        ) {
                            if (showOverlayRow || showBatteryRow) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    if (showOverlayRow) {
                                        HorizontalDivider(
                                            color = colors.divider,
                                            thickness = spacing.borderThin
                                        )

                                        if (hasOverlayPerm) {
                                            NotificationSettingRow(
                                                icon = LucideIcons.PhoneCall,
                                                iconColor = colors.success,
                                                title = if (isEn) "Emergency call" else "Cuộc gọi khẩn cấp",
                                                subtitle = if (isEn) {
                                                    "Allows incoming call alerts to pop up over other apps."
                                                } else {
                                                    "Cho phép bật màn hình cuộc gọi cảnh báo đè lên ứng dụng khác."
                                                }
                                            ) {
                                                StatusChip(
                                                    text = if (isEn) "Enabled" else "Đang bật",
                                                    color = colors.success
                                                )
                                            }
                                        } else {
                                            NotificationSettingRow(
                                                icon = LucideIcons.PhoneCall,
                                                iconColor = colors.warning,
                                                title = if (isEn) "Emergency call" else "Cuộc gọi khẩn cấp",
                                                subtitle = if (isEn) {
                                                    "Required to pop up the incoming call screen when the app is in background."
                                                } else {
                                                    "Cần cấp quyền hiển thị trên ứng dụng khác để bật màn hình cuộc gọi khi có cảnh báo."
                                                }
                                            ) {
                                                StatusChip(
                                                    text = if (isEn) "Grant now" else "Cấp quyền ngay",
                                                    color = colors.accent,
                                                    onClick = openOverlayPermissionSettings
                                                )
                                            }
                                        }
                                    }

                                    if (showBatteryRow) {
                                        HorizontalDivider(
                                            color = colors.divider,
                                            thickness = spacing.borderThin
                                        )

                                        if (hasBatteryPerm) {
                                            NotificationSettingRow(
                                                icon = LucideIcons.CheckCircle,
                                                iconColor = colors.success,
                                                title = if (isEn) "Keep connection active" else "Duy trì kết nối",
                                                subtitle = if (isEn) {
                                                    "Unrestricted battery enabled so incoming alert calls are never missed."
                                                } else {
                                                    "Đã bật pin Không hạn chế để không bỏ lỡ cuộc gọi cảnh báo khi máy ngủ."
                                                }
                                            ) {
                                                StatusChip(
                                                    text = if (isEn) "Enabled" else "Đang bật",
                                                    color = colors.success
                                                )
                                            }
                                        } else {
                                            NotificationSettingRow(
                                                icon = LucideIcons.Bell,
                                                iconColor = colors.warning,
                                                title = if (isEn) "Keep connection active" else "Duy trì kết nối",
                                                subtitle = if (isEn) {
                                                    "Set battery usage to Unrestricted to receive alert calls while asleep."
                                                } else {
                                                    "Cần chọn mức sử dụng Pin Không hạn chế để nhận cuộc gọi khi máy ở chế độ ngủ."
                                                }
                                            ) {
                                                StatusChip(
                                                    text = if (isEn) "Grant now" else "Cấp quyền ngay",
                                                    color = colors.accent,
                                                    onClick = {
                                                        pendingCallActivation = PendingCallActivation.ManualStep(CallPermissionStep.BATTERY)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(spacing.space18))

                    SettingsSectionHeader(
                        text = stringResource(id = R.string.setting_general),
                        modifier = sectionHeaderModifier
                    )
                    SettingsGroupCard {
                        NotificationSettingRow(
                            icon = LucideIcons.Bell,
                            iconColor = colors.warning,
                            title = if (isEn) "Allow push notifications" else "Cho phép nhận thông báo",
                            subtitle = if (!hasOsPermission && state.pushEnabled) {
                                if (isEn) "⚠️ Device permission is not granted so notifications cannot be received" else "⚠️ Thiết bị này chưa cấp quyền nên chưa thể nhận thông báo"
                            } else {
                                null
                            },
                            subtitleColor = colors.warning,
                            subtitleTopSpacing = spacing.space4
                        ) {
                            Switch(
                                checked = state.pushEnabled,
                                enabled = !state.isSaving,
                                onCheckedChange = { nextVal ->
                                    pendingPushState = nextVal
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = colors.onAccent,
                                    checkedTrackColor = colors.accent
                                )
                            )
                        }
                    }

                    if (state.aiModules.isNotEmpty()) {
                        val previewCount = 3
                        val primaryModules = remember(state.aiModules) { state.aiModules.take(previewCount) }
                        val extraModules = remember(state.aiModules) { state.aiModules.drop(previewCount) }
                        val chevronRotationState = animateFloatAsState(
                            targetValue = if (isAiModulesExpanded) 180f else 0f,
                            animationSpec = tween(220),
                            label = "aiModulesChevron"
                        )

                        Spacer(modifier = Modifier.height(spacing.space18))

                        SettingsSectionHeader(
                            text = if (isEn) "AI Event Alert Configuration" else "Cấu hình thông báo theo bài AI",
                            modifier = sectionHeaderModifier
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (state.pushEnabled) {
                                        Modifier
                                    } else {
                                        Modifier.graphicsLayer { alpha = 0.5f }
                                    }
                                )
                        ) {
                            SettingsGroupCard {
                                primaryModules.forEachIndexed { index, moduleConfig ->
                                    androidx.compose.runtime.key(moduleConfig.moduleKey) {
                                        if (index > 0) {
                                            HorizontalDivider(
                                                color = colors.divider,
                                                thickness = spacing.borderThin
                                            )
                                        }
                                        AiModuleNotifyRow(
                                            config = moduleConfig,
                                            isEn = isEn,
                                            masterEnabled = state.pushEnabled,
                                            hasOverlayPermission = hasOverlayPerm,
                                            hasBatteryPermission = hasBatteryPerm,
                                            onToggleEnabled = { handleModuleToggleEnabled(moduleConfig, it) },
                                            onSelectAlarmMode = { handleModuleSelectAlarmMode(moduleConfig, it) }
                                        )
                                    }
                                }

                                if (extraModules.isNotEmpty()) {
                                    AnimatedVisibility(
                                        visible = isAiModulesExpanded,
                                        enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                                        exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            extraModules.forEach { moduleConfig ->
                                                androidx.compose.runtime.key(moduleConfig.moduleKey) {
                                                    HorizontalDivider(
                                                        color = colors.divider,
                                                        thickness = spacing.borderThin
                                                    )
                                                    AiModuleNotifyRow(
                                                        config = moduleConfig,
                                                        isEn = isEn,
                                                        masterEnabled = state.pushEnabled,
                                                        hasOverlayPermission = hasOverlayPerm,
                                                        hasBatteryPermission = hasBatteryPerm,
                                                        onToggleEnabled = { handleModuleToggleEnabled(moduleConfig, it) },
                                                        onSelectAlarmMode = { handleModuleSelectAlarmMode(moduleConfig, it) }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    HorizontalDivider(
                                        color = colors.divider,
                                        thickness = spacing.borderThin
                                    )

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                isAiModulesExpanded = !isAiModulesExpanded
                                            }
                                            .padding(horizontal = spacing.space14, vertical = spacing.space12),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (isAiModulesExpanded) {
                                                if (isEn) "Show less" else "Thu gọn danh sách"
                                            } else {
                                                if (isEn) {
                                                    "View all ${state.aiModules.size} AI modules (+${extraModules.size})"
                                                } else {
                                                    "Xem tất cả ${state.aiModules.size} bài AI (+${extraModules.size} bài khác)"
                                                }
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.accent
                                        )
                                        Spacer(modifier = Modifier.width(spacing.space6))
                                        Icon(
                                            imageVector = LucideIcons.ChevronDown,
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier
                                                .size(spacing.iconSmall)
                                                .graphicsLayer { rotationZ = chevronRotationState.value }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val targetPushState = pendingPushState
        if (targetPushState != null) {
            val accentColor = if (targetPushState) colors.accent else colors.error

            MobileNativeBottomSheet(
                title = null,
                onDismiss = { pendingPushState = null }
            ) {
                ConfirmSheetMessage(
                    icon = LucideIcons.Bell,
                    accentColor = accentColor,
                    title = if (targetPushState) {
                        if (isEn) "Allow push notifications?" else "Bật nhận thông báo?"
                    } else {
                        if (isEn) "Turn off push notifications?" else "Tắt nhận thông báo?"
                    },
                    message = if (targetPushState) {
                        if (isEn) {
                            "Your device will receive instant alerts whenever new AI events are detected."
                        } else {
                            "Thiết bị sẽ nhận cảnh báo tức thì ngay khi hệ thống phát hiện sự kiện mới."
                        }
                    } else {
                        if (isEn) {
                            "You will no longer receive push alerts for new events until you turn notifications back on."
                        } else {
                            "Bạn sẽ không nhận được thông báo đẩy khi có sự kiện mới cho đến khi bật lại."
                        }
                    }
                )
                Spacer(modifier = Modifier.height(spacing.space14))
                SheetActionButtons(
                    cancelText = stringResource(id = R.string.dialog_btn_cancel),
                    confirmText = if (isEn) "Confirm" else "Xác nhận",
                    onCancel = { pendingPushState = null },
                    onConfirm = {
                        pendingPushState = null
                        applyPushNotificationChange(targetPushState)
                    },
                    confirmColor = accentColor
                )
            }
        }

        val activePendingCall = pendingCallActivation
        val settingsPermissionStep: CallPermissionStep? = when (activePendingCall) {
            null -> null
            is PendingCallActivation.ManualStep -> activePendingCall.step
            else -> when {
                !hasOsPermission -> CallPermissionStep.NOTIFICATION
                !hasOverlayPerm -> CallPermissionStep.OVERLAY
                !hasBatteryPerm -> CallPermissionStep.BATTERY
                else -> null
            }
        }
        if (settingsPermissionStep != null) {
            CallPermissionStepSheet(
                step = settingsPermissionStep,
                isMandatory = false,
                onConfirmStep = { step ->
                    when (step) {
                        CallPermissionStep.NOTIFICATION -> requestOrOpenPermission()
                        CallPermissionStep.OVERLAY -> openOverlayPermissionSettings()
                        CallPermissionStep.BATTERY -> openBatteryPermissionSettings()
                    }
                },
                onDismiss = {
                    pendingCallActivation = null
                }
            )
        }
    }
}

@Composable
private fun AiModuleNotifyRow(
    config: AiModuleNotifyConfig,
    isEn: Boolean,
    masterEnabled: Boolean,
    hasOverlayPermission: Boolean,
    hasBatteryPermission: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectAlarmMode: (AiAlarmMode) -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val isInteractive = masterEnabled

    val subtitleText = when {
        !config.enabled -> if (isEn) "Alerts disabled for this AI module" else "Đang tắt thông báo"
        config.alarmMode == AiAlarmMode.Call && !hasOverlayPermission ->
            if (isEn) "Incoming Call • Grant overlay permission" else "Hình thức: Cuộc gọi • Cần cấp quyền đè"
        config.alarmMode == AiAlarmMode.Call && !hasBatteryPermission ->
            if (isEn) "Incoming Call • Enable Keep connection active" else "Hình thức: Cuộc gọi • Cần bật Duy trì kết nối"
        config.alarmMode == AiAlarmMode.Call ->
            if (isEn) "Alert mode: Incoming call" else "Hình thức: Đổ chuông cuộc gọi"
        else ->
            if (isEn) "Alert mode: Push notification" else "Hình thức: Thông báo đẩy"
    }

    val subtitleColor = when {
        !config.enabled -> colors.textPlaceholder
        config.alarmMode == AiAlarmMode.Call && (!hasOverlayPermission || !hasBatteryPermission) -> colors.warning
        config.alarmMode == AiAlarmMode.Call -> colors.error
        else -> colors.textMuted
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.space14, vertical = spacing.space12)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isEn) config.labelEn else config.labelVi,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (config.enabled) MaterialTheme.colorScheme.onBackground else colors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(spacing.space2))
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(spacing.space10))
            Switch(
                checked = config.enabled,
                enabled = isInteractive,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.scale(0.88f),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onAccent,
                    checkedTrackColor = colors.accent
                )
            )
        }

        AnimatedVisibility(
            visible = config.enabled,
            enter = expandVertically(tween(200)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                val modeSelectorShape = remember(spacing.radiusSmallMedium) {
                    RoundedCornerShape(spacing.radiusSmallMedium)
                }
                Spacer(modifier = Modifier.height(spacing.space10))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(modeSelectorShape)
                        .background(colors.controlBg)
                        .padding(spacing.space3),
                    horizontalArrangement = Arrangement.spacedBy(spacing.space4)
                ) {
                    AlarmModeOptionButton(
                        modifier = Modifier.weight(1f),
                        icon = LucideIcons.Bell,
                        label = if (isEn) "Notification" else "Thông báo",
                        selected = config.alarmMode == AiAlarmMode.Push,
                        activeColor = colors.accent,
                        enabled = isInteractive,
                        onClick = { onSelectAlarmMode(AiAlarmMode.Push) }
                    )
                    AlarmModeOptionButton(
                        modifier = Modifier.weight(1f),
                        icon = LucideIcons.PhoneCall,
                        label = if (isEn) "Incoming Call" else "Cuộc gọi",
                        selected = config.alarmMode == AiAlarmMode.Call,
                        activeColor = colors.error,
                        enabled = isInteractive,
                        onClick = { onSelectAlarmMode(AiAlarmMode.Call) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AlarmModeOptionButton(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    selected: Boolean,
    activeColor: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val shape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    val bgColor = if (selected) activeColor else Color.Transparent
    val contentColor = if (selected) colors.onAccent else colors.textMuted

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = spacing.space10, vertical = spacing.space6),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(spacing.iconXSmall)
        )
        Spacer(modifier = Modifier.width(spacing.space6))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun NotificationSettingRow(
    icon: ImageVector,
    iconColor: Color,
    title: String,
    subtitle: String?,
    subtitleColor: Color = MaterialTheme.appColors.textMuted,
    subtitleTopSpacing: Dp = MaterialTheme.spacing.space2,
    trailing: @Composable () -> Unit
) {
    val spacing = MaterialTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(spacing.space16),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(
            icon = icon,
            backgroundColor = iconColor,
            size = spacing.iconButton,
            iconSize = spacing.iconSmallMedium,
            cornerRadius = spacing.radiusSmall
        )
        Spacer(modifier = Modifier.width(spacing.space14))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (subtitle != null) {
                Spacer(modifier = Modifier.height(subtitleTopSpacing))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = subtitleColor
                )
            }
        }
        Spacer(modifier = Modifier.width(spacing.space10))
        trailing()
    }
}

@Composable
private fun StatusChip(
    text: String,
    color: Color,
    onClick: (() -> Unit)? = null
) {
    val spacing = MaterialTheme.spacing
    val chipShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    Box(
        modifier = Modifier
            .then(if (onClick != null) Modifier.heightIn(min = spacing.avatarSmall) else Modifier)
            .clip(chipShape)
            .background(color)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(
                horizontal = if (onClick != null) spacing.space12 else spacing.space10,
                vertical = spacing.space4
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.appColors.onAccent,
            maxLines = 1
        )
    }
}
