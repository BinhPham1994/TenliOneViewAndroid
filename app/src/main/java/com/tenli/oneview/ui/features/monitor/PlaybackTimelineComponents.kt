package com.tenli.oneview.ui.features.monitor

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tenli.oneview.model.network.VideoModel
import com.tenli.oneview.ui.component.AppDatePickerPopup
import com.tenli.oneview.ui.component.CommonEmptyState
import com.tenli.oneview.ui.component.MobileSectionHeader
import com.tenli.oneview.ui.component.WaveDotsLoading
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.theme.ErrorRed
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.SurfaceSubtleDark
import com.tenli.oneview.ui.theme.SurfaceVariant
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.micro
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.PlaybackVideoClipper
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

private const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
private const val MIN_VISIBLE_WINDOW_MS = 15L * 60L * 1000L // 15 phút
private const val MAX_VISIBLE_WINDOW_MS = ONE_DAY_MS        // 24 giờ
private const val DEFAULT_VISIBLE_WINDOW_MS = 60L * 60L * 1000L // 1 giờ
private const val JUMP_DELTA_MS = 15_000L

private val timelineClockFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
}

private val timelineFullDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
}

internal fun formatTimelineClock(epochMs: Long): String {
    if (epochMs <= 0L) return "--:--:--"
    return timelineClockFormatter.get()?.format(Date(epochMs)) ?: "--:--:--"
}

private fun formatTimelineDatePillLabel(dayStartMs: Long, isEn: Boolean): String {
    val todayStart = startOfLocalDay(System.currentTimeMillis())
    val calYesterday = Calendar.getInstance().apply {
        timeInMillis = todayStart
        add(Calendar.DAY_OF_YEAR, -1)
    }
    return when (dayStartMs) {
        todayStart -> if (isEn) "Today" else "Hôm nay"
        calYesterday.timeInMillis -> if (isEn) "Yesterday" else "Hôm qua"
        else -> timelineFullDateFormatter.get()?.format(Date(dayStartMs)).orEmpty()
    }
}

private fun startOfLocalDay(epochMs: Long): Long {
    val cal = Calendar.getInstance().apply {
        timeInMillis = epochMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return cal.timeInMillis
}

private fun endOfLocalDay(dayStartMs: Long): Long = dayStartMs + ONE_DAY_MS - 1L

private fun hourOfEpochMs(epochMs: Long): Int {
    if (epochMs <= 0L) return -1
    return Calendar.getInstance().apply { timeInMillis = epochMs }.get(Calendar.HOUR_OF_DAY)
}

private fun formatSpeedLabel(speed: Float): String = when {
    abs(speed - 0.5f) < 0.05f -> "0.5x"
    abs(speed - 2f) < 0.05f -> "2x"
    abs(speed - 4f) < 0.05f -> "4x"
    else -> "1x"
}

/**
 * Giao diện Xem lại (Playback) dạng Timeline 24h:
 * - Thẻ Timeline chính (`colors.surface`): chọn ngày (`< Hôm nay >` + lịch), đồng hồ thời gian thực,
 *   thước thời gian Canvas 120Hz hỗ trợ kéo tua + quán tính + pinch-zoom 24h/4h/1h/15m,
 *   dải bản ghi liên tục + chấm dấu sự kiện AI, và thanh điều khiển phát (`Tốc độ`, `-15s`, `Phát/Tạm dừng`, `+15s`, `Âm thanh`).
 * - Dải chọn nhanh theo khung giờ có bản ghi + lưới clip trong khung giờ đang chọn để xem trực quan.
 */
@Composable
internal fun CameraPlaybackTimelineContent(
    uiState: MonitorUiState,
    activePlaybackVideo: VideoModel?,
    isPlaybackPlaying: Boolean,
    liveCursorMsProvider: () -> Long,
    liveRecordingEndMsProvider: () -> Long,
    selectedCamera: SelectedCamera,
    isTabVisible: Boolean,
    listState: LazyListState,
    bottomClearance: Dp,
    onSelectDate: (Long) -> Unit,
    onStepDate: (Int) -> Unit,
    onSeekToTime: (Long) -> Unit,
    onSelectClip: (PlaybackClipInterval) -> Unit,
    onSetPlaying: (Boolean) -> Unit,
    onJumpBy: (Long) -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleMute: () -> Unit,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onLoadOlderClipsInDay: () -> Unit,
    onHorizontalTouchExclusionChanged: (String, Rect?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val isEn = rememberIsEnglish()
    val haptic = LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current

    // Cập nhật lại todayStartMs khi màn hình resume hoặc người dùng chuyển ngày (không bị kẹt sau 00:00 nửa đêm)
    var todayStartMs by remember { mutableLongStateOf(startOfLocalDay(System.currentTimeMillis())) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val freshToday = startOfLocalDay(System.currentTimeMillis())
                if (freshToday != todayStartMs) {
                    todayStartMs = freshToday
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val selectedDateMs = uiState.playbackSelectedDateMs.takeIf { it > 0L } ?: todayStartMs
    val dayEndMs = remember(selectedDateMs) { endOfLocalDay(selectedDateMs) }
    val isToday = selectedDateMs == todayStartMs

    // Xin quyền WRITE_EXTERNAL_STORAGE trên Android 8-9 (API < 29) ngay khi Bắt đầu ghi hình
    // (đảm bảo tự động dừng ở 30 phút vẫn xuất file thành công) và giữ kiểm tra dự phòng lúc Dừng ghi.
    val currentOnStartRecording by rememberUpdatedState(onStartRecording)
    val currentOnStopRecording by rememberUpdatedState(onStopRecording)
    var pendingStorageActionIsStart by remember { mutableStateOf<Boolean?>(null) }
    val storagePermLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        val wasStart = pendingStorageActionIsStart
        pendingStorageActionIsStart = null
        if (granted) {
            if (wasStart == true) currentOnStartRecording() else currentOnStopRecording()
        } else {
            com.tenli.oneview.ui.component.MobileTopPopupManager.warning(
                if (isEn) "Storage permission is required to save video to Gallery"
                else "Cần quyền bộ nhớ để lưu video vào Thư viện"
            )
        }
    }
    val runWithStoragePermissionIfNeeded: (isStart: Boolean, action: () -> Unit) -> Unit = { isStart, action ->
        runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            pendingStorageActionIsStart = isStart
            storagePermLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            action()
        }
    }
    val triggerStartRecordingWithPerm: () -> Unit = {
        runWithStoragePermissionIfNeeded(true) { currentOnStartRecording() }
    }
    val triggerStopRecordingWithPerm: () -> Unit = {
        runWithStoragePermissionIfNeeded(false) { currentOnStopRecording() }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var visibleWindowMs by remember(selectedCamera.camera.id) { mutableLongStateOf(DEFAULT_VISIBLE_WINDOW_MS) }
    var isScrubbing by remember { mutableStateOf(false) }
    val scrubPreviewMsState = remember { mutableLongStateOf(0L) }

    val clips = uiState.playbackTimelineClips
    val segments = uiState.playbackTimelineSegments
    val hourBuckets = uiState.playbackHourBuckets
    val hasClips = clips.isNotEmpty()
    val showRecordControls = hasClips || uiState.isPlaybackRecording || uiState.isExportingPlaybackRecording

    val fallbackCursorMs = remember(clips, dayEndMs) {
        clips.lastOrNull()?.startMs ?: minOf(dayEndMs, System.currentTimeMillis())
    }

    // Khung giờ đang chọn: đọc scrubPreviewMsState.longValue BÊN TRONG derivedStateOf để 0 recompose khi kéo tua trong cùng 1 giờ
    val activeHour by remember(selectedDateMs, dayEndMs, hourBuckets, isScrubbing, fallbackCursorMs) {
        derivedStateOf {
            val preview = scrubPreviewMsState.longValue
            val ms = if (isScrubbing && preview > 0L) {
                preview
            } else {
                liveCursorMsProvider().takeIf { it in selectedDateMs..dayEndMs } ?: fallbackCursorMs
            }
            val cursorHour = hourOfEpochMs(ms)
            if (hourBuckets.any { it.hour == cursorHour }) {
                cursorHour
            } else {
                hourBuckets.firstOrNull()?.hour ?: -1
            }
        }
    }

    val currentOnExclusionChanged by rememberUpdatedState(onHorizontalTouchExclusionChanged)
    LaunchedEffect(hasClips) {
        if (!hasClips) {
            currentOnExclusionChanged("pb_timeline_ruler", null)
            currentOnExclusionChanged("pb_hour_strip", null)
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            currentOnExclusionChanged("pb_timeline_ruler", null)
            currentOnExclusionChanged("pb_hour_strip", null)
        }
    }

    val cardShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
    val controlShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    val innerControlShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            top = spacing.space12,
            bottom = bottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // =========================================================================
        // 1. Thẻ Timeline 24h chính (Chọn ngày + Đồng hồ + Thước Canvas + Điều khiển)
        // =========================================================================
        item(key = "pb_timeline_card", contentType = "pb_timeline_card") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.space10)
                    .clip(cardShape)
                    .background(colors.surface)
                    .padding(spacing.space12),
                verticalArrangement = Arrangement.spacedBy(spacing.space10)
            ) {
                // 1a. Hàng trên: Chọn ngày (< Hôm nay, 05/12 >) + trạng thái tải (nếu có)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Bộ chọn ngày đồng bộ bo góc chuẩn của app (radiusSmall)
                    Row(
                        modifier = Modifier
                            .height(spacing.space32)
                            .clip(controlShape)
                            .background(colors.controlBg)
                            .padding(horizontal = spacing.space4),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(spacing.iconButtonSmall)
                                .clip(innerControlShape)
                                .clickable {
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                    onStepDate(-1)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.ChevronLeft,
                                contentDescription = if (isEn) "Previous day" else "Ngày trước",
                                tint = colors.textBody,
                                modifier = Modifier.size(spacing.iconXSmall)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(innerControlShape)
                                .clickable { showDatePicker = true }
                                .padding(horizontal = spacing.space2, vertical = spacing.space4),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = remember(selectedDateMs, isEn) {
                                    formatTimelineDatePillLabel(selectedDateMs, isEn)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(spacing.iconButtonSmall)
                                .clip(innerControlShape)
                                .alpha(if (isToday) 0.3f else 1f)
                                .clickable(enabled = !isToday) {
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                    onStepDate(1)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.ChevronRight,
                                contentDescription = if (isEn) "Next day" else "Ngày sau",
                                tint = colors.textBody,
                                modifier = Modifier.size(spacing.iconXSmall)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space6)
                    ) {
                        if (uiState.isLoadingPlaybacks || uiState.isLoadingOlderClipsInDay) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 1.75.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (showRecordControls) {
                            PlaybackRecordActionControls(
                                canRecord = activePlaybackVideo != null && hasClips,
                                isRecording = uiState.isPlaybackRecording,
                                isExporting = uiState.isExportingPlaybackRecording,
                                recordingStartMs = uiState.playbackRecordingStartMs,
                                liveRecordingEndMsProvider = liveRecordingEndMsProvider,
                                isEn = isEn,
                                onStartRecording = triggerStartRecordingWithPerm,
                                onStopRecording = triggerStopRecordingWithPerm,
                                onCancelRecording = {
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                    onCancelRecording()
                                }
                            )
                        }
                    }
                }

                when {
                    hasClips -> {
                        // 1b. Thước Timeline 24h tương tác (Canvas 120Hz: kéo tua + quán tính + pinch-zoom)
                        PlaybackTimelineRuler(
                            dayStartMs = selectedDateMs,
                            dayEndMs = dayEndMs,
                            isToday = isToday,
                            segments = segments,
                            visibleWindowMs = visibleWindowMs,
                            liveCursorMsProvider = liveCursorMsProvider,
                            isRecording = uiState.isPlaybackRecording,
                            recordingStartMs = uiState.playbackRecordingStartMs,
                            liveRecordingEndMsProvider = liveRecordingEndMsProvider,
                            isScrubbing = isScrubbing,
                            onScrubbingChange = { scrubbing, previewMs ->
                                isScrubbing = scrubbing
                                scrubPreviewMsState.longValue = previewMs
                            },
                            onVisibleWindowChange = { nextWindow ->
                                visibleWindowMs = nextWindow.coerceIn(MIN_VISIBLE_WINDOW_MS, MAX_VISIBLE_WINDOW_MS)
                            },
                            onSeekCommit = { targetMs ->
                                onSeekToTime(targetMs)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .onGloballyPositioned { coords ->
                                    currentOnExclusionChanged("pb_timeline_ruler", coords.boundsInWindow())
                                }
                        )

                        // 1d. Thanh điều khiển phát lại: [Tốc độ] | [-15s] | (Phát / Tạm dừng) | [+15s] | [Âm thanh]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = spacing.space2),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            val isCustomSpeed = abs(uiState.playbackSpeed - 1f) > 0.05f

                            // Tốc độ phát (1x / 2x / 4x / 0.5x)
                            TimelineControlPillButton(
                                enabled = true,
                                highlighted = isCustomSpeed,
                                onClick = {
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                    onCycleSpeed()
                                }
                            ) { tint ->
                                Text(
                                    text = formatSpeedLabel(uiState.playbackSpeed),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = tint
                                )
                            }

                            // Tua lùi 15s
                            TimelineControlPillButton(
                                enabled = true,
                                highlighted = false,
                                onClick = {
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                    onJumpBy(-JUMP_DELTA_MS)
                                }
                            ) { tint ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = LucideIcons.RotateCcw,
                                        contentDescription = "-15s",
                                        tint = tint,
                                        modifier = Modifier.size(spacing.iconXSmall)
                                    )
                                    Text(
                                        text = "15s",
                                        style = MaterialTheme.typography.micro,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tint
                                    )
                                }
                            }

                            // Nút chính: Phát / Tạm dừng
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable {
                                        runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                        if (activePlaybackVideo == null) {
                                            val targetMs = liveCursorMsProvider().takeIf { it in selectedDateMs..dayEndMs }
                                                ?: fallbackCursorMs
                                            onSeekToTime(targetMs)
                                        } else {
                                            onSetPlaying(!isPlaybackPlaying)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaybackPlaying) LucideIcons.Pause else LucideIcons.Play,
                                    contentDescription = if (isPlaybackPlaying) {
                                        if (isEn) "Pause" else "Tạm dừng"
                                    } else {
                                        if (isEn) "Play" else "Phát"
                                    },
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(spacing.iconRegular)
                                )
                            }

                            // Tua tới 15s
                            TimelineControlPillButton(
                                enabled = true,
                                highlighted = false,
                                onClick = {
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                    onJumpBy(JUMP_DELTA_MS)
                                }
                            ) { tint ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "15s",
                                        style = MaterialTheme.typography.micro,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tint
                                    )
                                    Icon(
                                        imageVector = LucideIcons.RotateCw,
                                        contentDescription = "+15s",
                                        tint = tint,
                                        modifier = Modifier.size(spacing.iconXSmall)
                                    )
                                }
                            }

                            // Tắt / bật âm thanh
                            TimelineControlPillButton(
                                enabled = true,
                                highlighted = uiState.isPlaybackMuted,
                                onClick = {
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                    onToggleMute()
                                }
                            ) { tint ->
                                Icon(
                                    imageVector = if (uiState.isPlaybackMuted) LucideIcons.VolumeX else LucideIcons.Volume2,
                                    contentDescription = if (uiState.isPlaybackMuted) {
                                        if (isEn) "Unmute" else "Bật âm thanh"
                                    } else {
                                        if (isEn) "Mute" else "Tắt âm thanh"
                                    },
                                    tint = tint,
                                    modifier = Modifier.size(spacing.iconSmall)
                                )
                            }
                        }
                    }

                    uiState.isLoadingPlaybacks -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = spacing.space28),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isTabVisible) {
                                WaveDotsLoading()
                            }
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = spacing.space12, bottom = spacing.space20),
                            contentAlignment = Alignment.Center
                        ) {
                            CommonEmptyState(
                                icon = LucideIcons.VideoOff,
                                text = if (isEn) {
                                    "No recordings on this day"
                                } else {
                                    "Không có bản ghi hình trong ngày này"
                                }
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 2. Dải chọn nhanh theo khung giờ có bản ghi (21:00, 20:00, 19:00...)
        // =========================================================================
        if (hasClips && hourBuckets.isNotEmpty()) {
            item(key = "pb_hours_section", contentType = "pb_hours") {
                val hourRowState = rememberLazyListState()
                LaunchedEffect(activeHour, hourBuckets.size) {
                    val idx = hourBuckets.indexOfFirst { it.hour == activeHour }
                    if (idx >= 0) {
                        hourRowState.animateScrollToItem((idx - 1).coerceAtLeast(0))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = spacing.space18)
                ) {
                    MobileSectionHeader(
                        title = if (isEn) "Recording hours" else "Khung giờ ghi hình",
                        actionText = if (uiState.playbackDayHasOlderClips && !uiState.isLoadingOlderClipsInDay) {
                            if (isEn) "Load earlier" else "Tải giờ cũ hơn"
                        } else {
                            null
                        },
                        onActionClick = if (uiState.playbackDayHasOlderClips) onLoadOlderClipsInDay else null
                    )

                    LazyRow(
                        state = hourRowState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords ->
                                currentOnExclusionChanged("pb_hour_strip", coords.boundsInWindow())
                            },
                        contentPadding = PaddingValues(horizontal = spacing.space10),
                        horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                    ) {
                        items(
                            items = hourBuckets,
                            key = { "hour_${selectedDateMs}_${it.hour}" }
                        ) { bucket ->
                            val isSelectedHour = bucket.hour == activeHour
                            val chipBg by animateColorAsState(
                                targetValue = if (isSelectedHour) colors.accent else colors.surface,
                                animationSpec = tween(160),
                                label = "pbHourBg"
                            )
                            val labelColor = if (isSelectedHour) colors.onAccent else colors.textTitle
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(spacing.radiusSmall))
                                    .background(chipBg)
                                    .clickable {
                                        runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                        onSelectClip(bucket.latestClip)
                                    }
                                    .padding(horizontal = spacing.space12, vertical = spacing.space8),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = String.format(Locale.US, "%02d:00", bucket.hour),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = labelColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AppDatePickerPopup(
            initialMillis = selectedDateMs,
            preserveTimeOfDay = false,
            isEn = isEn,
            onDismiss = { showDatePicker = false },
            onConfirm = { pickedMillis ->
                showDatePicker = false
                onSelectDate(pickedMillis)
            }
        )
    }
}

@Composable
private fun PlaybackRecordActionControls(
    canRecord: Boolean,
    isRecording: Boolean,
    isExporting: Boolean,
    recordingStartMs: Long,
    liveRecordingEndMsProvider: () -> Long,
    isEn: Boolean,
    onStartRecording: () -> Unit,
    onStopRecording: () -> Unit,
    onCancelRecording: () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val controlShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

    when {
        isExporting -> {
            Row(
                modifier = Modifier
                    .height(spacing.space32)
                    .clip(controlShape)
                    .background(colors.controlBg)
                    .padding(horizontal = spacing.space10),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space6)
            ) {
                CircularProgressIndicator(
                    color = colors.accent,
                    strokeWidth = 1.75.dp,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (isEn) "Saving..." else "Đang lưu...",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.textMuted,
                    maxLines = 1
                )
            }
        }
        isRecording -> {
            val elapsedSeconds by remember(recordingStartMs) {
                derivedStateOf {
                    val endMs = liveRecordingEndMsProvider()
                    ((endMs - recordingStartMs).coerceAtLeast(0L)) / 1000L
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space4)
            ) {
                Row(
                    modifier = Modifier
                        .height(spacing.space32)
                        .clip(controlShape)
                        .background(ErrorRed)
                        .clickable(onClick = onStopRecording)
                        .padding(horizontal = spacing.space10),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space6)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White)
                    )
                    Text(
                        text = if (isEn) "Stop" else "Kết thúc",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1
                    )
                    Text(
                        text = PlaybackVideoClipper.formatRecordingDuration(elapsedSeconds * 1000L),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .size(spacing.space32)
                        .clip(controlShape)
                        .background(colors.controlBg)
                        .clickable(onClick = onCancelRecording),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LucideIcons.X,
                        contentDescription = if (isEn) "Cancel recording" else "Hủy ghi hình",
                        tint = colors.textBody,
                        modifier = Modifier.size(spacing.iconXSmall)
                    )
                }
            }
        }
        else -> {
            val recTintBg = ErrorRed.copy(alpha = if (colors.isDark) 0.18f else 0.10f)
            val recTintBorder = ErrorRed.copy(alpha = if (colors.isDark) 0.34f else 0.24f)
            Row(
                modifier = Modifier
                    .height(spacing.space32)
                    .alpha(if (canRecord) 1f else 0.42f)
                    .clip(controlShape)
                    .background(recTintBg)
                    .border(spacing.borderThin, recTintBorder, controlShape)
                    .clickable(enabled = canRecord, onClick = onStartRecording)
                    .padding(horizontal = spacing.space10),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.space6)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(ErrorRed)
                )
                Text(
                    text = if (isEn) "Record" else "Ghi hình",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ErrorRed,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TimelineControlPillButton(
    enabled: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    content: @Composable (tint: Color) -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val bg by animateColorAsState(
        targetValue = if (highlighted) {
            colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.12f)
        } else {
            colors.controlBg
        },
        animationSpec = tween(160),
        label = "tlCtrlBg"
    )
    val tint by animateColorAsState(
        targetValue = if (highlighted) colors.activeContent else colors.textTitle,
        animationSpec = tween(160),
        label = "tlCtrlTint"
    )
    Box(
        modifier = Modifier
            .heightIn(min = spacing.iconButton)
            .width(52.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(spacing.radiusSmall))
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content(tint)
    }
}

/**
 * Thước thời gian 24h vẽ hoàn toàn trên [Canvas] (120Hz, 0 cấp phát đối tượng mỗi frame):
 * - Kim phát đỏ cố định chính giữa, trục thời gian trượt mượt dưới kim.
 * - Hỗ trợ kéo 1 ngón (kèm quán tính fling), chạm để nhảy nhanh tới mốc bất kỳ, và chụm/mở 2 ngón để thu phóng (15m ↔ 24h).
 */
@Composable
private fun PlaybackTimelineRuler(
    dayStartMs: Long,
    dayEndMs: Long,
    isToday: Boolean,
    segments: List<PlaybackTimelineSegment>,
    visibleWindowMs: Long,
    liveCursorMsProvider: () -> Long,
    isRecording: Boolean,
    recordingStartMs: Long,
    liveRecordingEndMsProvider: () -> Long,
    isScrubbing: Boolean,
    onScrubbingChange: (Boolean, Long) -> Unit,
    onVisibleWindowChange: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val currentDayStartMs by rememberUpdatedState(dayStartMs)
    val currentDayEndMs by rememberUpdatedState(dayEndMs)
    val currentIsToday by rememberUpdatedState(isToday)
    val currentIsScrubbing by rememberUpdatedState(isScrubbing)
    val currentVisibleWindowMs by rememberUpdatedState(visibleWindowMs)
    val currentLiveCursorProvider by rememberUpdatedState(liveCursorMsProvider)
    val currentOnScrubbingChange by rememberUpdatedState(onScrubbingChange)
    val currentOnVisibleWindowChange by rememberUpdatedState(onVisibleWindowChange)
    val currentOnSeekCommit by rememberUpdatedState(onSeekCommit)

    val flingAnim = remember { Animatable(0f) }
    var flingJob by remember { mutableStateOf<Job?>(null) }
    var activeFlingToken by remember { mutableLongStateOf(0L) }
    var localScrubOffsetMs by remember(dayStartMs) { mutableLongStateOf(0L) }
    var isFlinging by remember(dayStartMs) { mutableStateOf(false) }
    val tickLabelBuf = remember { CharArray(5).apply { this[2] = ':' } }

    val trackBgColor = if (colors.isDark) SurfaceSubtleDark else SurfaceVariant
    val emptyBarColor = colors.border
    val segmentColor = colors.accent.copy(alpha = if (colors.isDark) 0.78f else 0.68f)
    val futureMaskColor = if (colors.isDark) {
        Color.Black.copy(alpha = 0.28f)
    } else {
        Color.Black.copy(alpha = 0.055f)
    }
    val majorTickColor = colors.textMuted.copy(alpha = 0.55f)
    val minorTickColor = colors.textMuted.copy(alpha = 0.25f)
    val labelArgb = colors.textMuted.toArgb()
    val needleColor = ErrorRed
    val needleHaloColor = colors.surface
    val rulerShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }

    val labelPaint = remember(density, labelArgb) {
        Paint().apply {
            isAntiAlias = true
            color = labelArgb
            textSize = with(density) { 10.sp.toPx() }
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
    }

    fun clampTimeToDay(rawMs: Long): Long {
        val maxAllowed = if (currentIsToday) {
            minOf(currentDayEndMs, System.currentTimeMillis())
        } else {
            currentDayEndMs
        }
        return rawMs.coerceIn(currentDayStartMs, maxAllowed.coerceAtLeast(currentDayStartMs))
    }

    DisposableEffect(Unit) {
        onDispose { flingJob?.cancel() }
    }

    Box(
        modifier = modifier
            .clip(rulerShape)
            .background(trackBgColor)
            .border(spacing.borderThin, colors.border, rulerShape)
            .pointerInput(dayStartMs) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val wasActiveScrubOrFling = currentIsScrubbing || isFlinging
                    activeFlingToken += 1L
                    flingJob?.cancel()
                    flingJob = null
                    isFlinging = false

                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    val startCenterMs = clampTimeToDay(
                        if (wasActiveScrubOrFling && localScrubOffsetMs > 0L) localScrubOffsetMs else currentLiveCursorProvider()
                    )
                    var workingCenterMs = startCenterMs
                    var lastHapticBucket = -1L
                    var didDrag = false
                    var didPinch = false
                    var accumDragPx = 0f
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount == 0) {
                            break
                        }

                        if (pressedCount >= 2) {
                            val zoom = event.calculateZoom()
                            if (abs(1f - zoom) > 0.008f) {
                                didPinch = true
                                val nextWindow = (currentVisibleWindowMs / zoom).roundToLong()
                                    .coerceIn(MIN_VISIBLE_WINDOW_MS, MAX_VISIBLE_WINDOW_MS)
                                currentOnVisibleWindowChange(nextWindow)
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                            continue
                        }

                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) {
                            break
                        }

                        val dx = change.positionChange().x
                        if (dx != 0f) {
                            accumDragPx += dx
                            if (!didDrag && !didPinch && abs(accumDragPx) > touchSlop) {
                                didDrag = true
                                currentOnScrubbingChange(true, workingCenterMs)
                            }
                            if (didDrag) {
                                change.consume()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                val msPerPx = currentVisibleWindowMs.toDouble() / widthPx.toDouble()
                                val deltaMs = (-dx.toDouble() * msPerPx).roundToLong()
                                workingCenterMs = clampTimeToDay(workingCenterMs + deltaMs)
                                localScrubOffsetMs = workingCenterMs
                                currentOnScrubbingChange(true, workingCenterMs)

                                val majorStep = resolveMajorTickStepMs(currentVisibleWindowMs)
                                val bucket = workingCenterMs / majorStep
                                if (lastHapticBucket != -1L && bucket != lastHapticBucket) {
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                }
                                lastHapticBucket = bucket
                            }
                        }
                    }

                    if (didDrag) {
                        val velPxPerSec = velocityTracker.calculateVelocity().x
                        if (abs(velPxPerSec) > 220f) {
                            val msPerPx = currentVisibleWindowMs.toDouble() / widthPx.toDouble()
                            val startMs = workingCenterMs
                            val myToken = activeFlingToken + 1L
                            activeFlingToken = myToken
                            isFlinging = true
                            flingJob = scope.launch {
                                try {
                                    flingAnim.snapTo(0f)
                                    flingAnim.animateDecay(
                                        initialVelocity = velPxPerSec,
                                        animationSpec = exponentialDecay(frictionMultiplier = 2.4f)
                                    ) {
                                        if (activeFlingToken == myToken) {
                                            val nextMs = clampTimeToDay(startMs + (-value.toDouble() * msPerPx).roundToLong())
                                            localScrubOffsetMs = nextMs
                                            currentOnScrubbingChange(true, nextMs)
                                        }
                                    }
                                } finally {
                                    if (activeFlingToken == myToken) {
                                        val finalMs = clampTimeToDay(localScrubOffsetMs)
                                        isFlinging = false
                                        currentOnScrubbingChange(false, finalMs)
                                        currentOnSeekCommit(finalMs)
                                    }
                                }
                            }
                        } else {
                            val finalMs = clampTimeToDay(workingCenterMs)
                            currentOnScrubbingChange(false, finalMs)
                            currentOnSeekCommit(finalMs)
                        }
                    } else if (!didPinch) {
                        // Chạm trực tiếp vào một vị trí trên thước -> nhảy thẳng tới mốc đó
                        val tapOffsetFromCenterPx = down.position.x - widthPx * 0.5f
                        if (abs(tapOffsetFromCenterPx) > 6f) {
                            val msPerPx = currentVisibleWindowMs.toDouble() / widthPx.toDouble()
                            val tappedMs = clampTimeToDay(startCenterMs + (tapOffsetFromCenterPx * msPerPx).roundToLong())
                            localScrubOffsetMs = tappedMs
                            runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            currentOnScrubbingChange(false, tappedMs)
                            currentOnSeekCommit(tappedMs)
                        } else if (wasActiveScrubOrFling) {
                            val finalMs = clampTimeToDay(startCenterMs)
                            currentOnScrubbingChange(false, finalMs)
                            currentOnSeekCommit(finalMs)
                        }
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val centerX = w * 0.5f
            val nowMs = System.currentTimeMillis()
            val maxAllowedMs = if (isToday) minOf(dayEndMs, nowMs) else dayEndMs
            val centerMs = if (isScrubbing || isFlinging) {
                localScrubOffsetMs.coerceIn(dayStartMs, maxAllowedMs.coerceAtLeast(dayStartMs))
            } else {
                liveCursorMsProvider().takeIf { it in dayStartMs..dayEndMs }
                    ?: maxAllowedMs
            }

            val halfWindowMs = visibleWindowMs.toDouble() * 0.5
            val leftEdgeMs = centerMs - halfWindowMs
            val rightEdgeMs = centerMs + halfWindowMs
            val pxPerMs = w.toDouble() / visibleWindowMs.toDouble()

            fun timeToX(ms: Long): Float = (centerX + (ms - centerMs) * pxPerMs).toFloat()

            // Tọa độ các dải theo chiều dọc bên trong thước 92dp
            val barTop = h * 0.29f
            val barHeight = h * 0.34f
            val barCorner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            // 1. Nền dải 00:00..24:00 của ngày đang chọn
            val dayLeftX = timeToX(dayStartMs).coerceIn(0f, w)
            val dayRightX = timeToX(dayEndMs + 1L).coerceIn(0f, w)
            if (dayRightX > dayLeftX) {
                drawRoundRect(
                    color = emptyBarColor,
                    topLeft = Offset(dayLeftX, barTop),
                    size = Size(dayRightX - dayLeftX, barHeight),
                    cornerRadius = barCorner
                )
            }

            // 2. Các dải bản ghi liên tục (màu xanh accent)
            val minSegWidthPx = 2.dp.toPx()
            for (seg in segments) {
                if (seg.endMs < leftEdgeMs || seg.startMs > rightEdgeMs) continue
                val sx = timeToX(seg.startMs).coerceIn(0f, w)
                val ex = timeToX(seg.endMs).coerceIn(0f, w)
                val segW = (ex - sx).coerceAtLeast(minSegWidthPx)
                drawRoundRect(
                    color = segmentColor,
                    topLeft = Offset(sx, barTop),
                    size = Size(segW.coerceAtMost(w - sx), barHeight),
                    cornerRadius = barCorner
                )
            }

            // 2b. Vùng đang ghi hình cắt đoạn trực tiếp (đồng bộ recording-band trên PlaybackTimeline.vue)
            if (isRecording && recordingStartMs in dayStartMs..dayEndMs) {
                val recEndMs = liveRecordingEndMsProvider()
                    .coerceAtLeast(recordingStartMs)
                    .coerceIn(dayStartMs, dayEndMs)
                if (recEndMs >= leftEdgeMs && recordingStartMs <= rightEdgeMs) {
                    val rx1 = timeToX(recordingStartMs).coerceIn(0f, w)
                    val rx2 = timeToX(recEndMs).coerceIn(0f, w)
                    val recW = (rx2 - rx1).coerceAtLeast(minSegWidthPx).coerceAtMost(w - rx1)
                    drawRoundRect(
                        color = ErrorRed.copy(alpha = 0.36f),
                        topLeft = Offset(rx1, barTop),
                        size = Size(recW, barHeight),
                        cornerRadius = barCorner
                    )
                    val rawStartX = timeToX(recordingStartMs)
                    if (rawStartX in 0f..w) {
                        drawLine(
                            color = ErrorRed,
                            start = Offset(rawStartX, barTop - 3.dp.toPx()),
                            end = Offset(rawStartX, barTop + barHeight + 3.dp.toPx()),
                            strokeWidth = 2.dp.toPx()
                        )
                        drawCircle(
                            color = ErrorRed,
                            radius = 3.dp.toPx(),
                            center = Offset(rawStartX, barTop - 3.dp.toPx())
                        )
                    }
                }
            }

            // 3. Vùng tương lai (sau thời điểm hiện tại nếu đang xem Hôm nay) hoặc ngoài ngày
            if (isToday) {
                val nowX = timeToX(nowMs)
                if (nowX < w) {
                    val startMaskX = nowX.coerceAtLeast(0f)
                    drawRect(
                        color = futureMaskColor,
                        topLeft = Offset(startMaskX, 0f),
                        size = Size(w - startMaskX, h)
                    )
                }
            }
            if (dayLeftX > 0f) {
                drawRect(
                    color = futureMaskColor,
                    topLeft = Offset(0f, 0f),
                    size = Size(dayLeftX, h)
                )
            }
            if (dayRightX < w) {
                drawRect(
                    color = futureMaskColor,
                    topLeft = Offset(dayRightX, 0f),
                    size = Size(w - dayRightX, h)
                )
            }

            // 5. Vạch chia thời gian (Major & Minor ticks) + Nhãn HH:mm
            val majorStepMs = resolveMajorTickStepMs(visibleWindowMs)
            val minorStepMs = resolveMinorTickStepMs(visibleWindowMs)
            val firstMinorOffset = (floor((leftEdgeMs - dayStartMs) / minorStepMs.toDouble()).toLong() * minorStepMs)
                .coerceAtLeast(0L)
            val maxOffset = ONE_DAY_MS
            val tickTopY = 0f
            val majorTickLen = 11.dp.toPx()
            val minorTickLen = 5.5.dp.toPx()
            val labelBaselineY = h - 7.dp.toPx()
            val tickStrokePx = 1.dp.toPx()

            var offsetMs = firstMinorOffset
            while (offsetMs <= maxOffset) {
                val tickEpoch = dayStartMs + offsetMs
                if (tickEpoch > rightEdgeMs + minorStepMs) break
                val x = timeToX(tickEpoch)
                if (x in -24f..(w + 24f)) {
                    val isMajor = offsetMs % majorStepMs == 0L
                    drawLine(
                        color = if (isMajor) majorTickColor else minorTickColor,
                        start = Offset(x, tickTopY),
                        end = Offset(x, tickTopY + if (isMajor) majorTickLen else minorTickLen),
                        strokeWidth = tickStrokePx
                    )
                    if (isMajor && x in 18f..(w - 18f)) {
                        val totalMinutes = (offsetMs / 60_000L).toInt()
                        val hh = totalMinutes / 60
                        val mm = totalMinutes % 60
                        // Ghi trực tiếp vào CharArray(5) đã cấp sẵn => 0 cấp phát String/Formatter mỗi frame 120Hz
                        tickLabelBuf[0] = ('0'.code + (hh / 10)).toChar()
                        tickLabelBuf[1] = ('0'.code + (hh % 10)).toChar()
                        tickLabelBuf[3] = ('0'.code + (mm / 10)).toChar()
                        tickLabelBuf[4] = ('0'.code + (mm % 10)).toChar()
                        drawContext.canvas.nativeCanvas.drawText(tickLabelBuf, 0, 5, x, labelBaselineY, labelPaint)
                    }
                }
                offsetMs += minorStepMs
            }

            // 6. Kim phát đỏ cố định chính giữa thước (nổi bật rõ trên cả nền sáng, tối lẫn dải xanh)
            if (isScrubbing || isFlinging) {
                drawLine(
                    color = needleColor.copy(alpha = 0.16f),
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, h),
                    strokeWidth = 8.dp.toPx()
                )
            }
            // Viền mảnh màu nền phía sau kim để tách rõ trên nền dải xanh
            drawLine(
                color = needleHaloColor.copy(alpha = 0.72f),
                start = Offset(centerX, 4.dp.toPx()),
                end = Offset(centerX, h - 2.dp.toPx()),
                strokeWidth = 3.6.dp.toPx()
            )
            drawLine(
                color = needleColor,
                start = Offset(centerX, 4.dp.toPx()),
                end = Offset(centerX, h - 2.dp.toPx()),
                strokeWidth = 2.dp.toPx()
            )
            drawCircle(
                color = needleColor,
                radius = 4.dp.toPx(),
                center = Offset(centerX, 6.dp.toPx())
            )
            drawCircle(
                color = Color.White,
                radius = 1.6.dp.toPx(),
                center = Offset(centerX, 6.dp.toPx())
            )
        }
    }
}

private fun resolveMajorTickStepMs(visibleWindowMs: Long): Long = when {
    visibleWindowMs >= 12L * 60L * 60L * 1000L -> 3L * 60L * 60L * 1000L // 3h
    visibleWindowMs >= 6L * 60L * 60L * 1000L -> 60L * 60L * 1000L       // 1h
    visibleWindowMs >= 2L * 60L * 60L * 1000L -> 30L * 60L * 1000L       // 30m
    visibleWindowMs >= 40L * 60L * 1000L -> 10L * 60L * 1000L            // 10m
    else -> 2L * 60L * 1000L                                              // 2m
}

private fun resolveMinorTickStepMs(visibleWindowMs: Long): Long = when {
    visibleWindowMs >= 12L * 60L * 60L * 1000L -> 30L * 60L * 1000L      // 30m
    visibleWindowMs >= 6L * 60L * 60L * 1000L -> 15L * 60L * 1000L       // 15m
    visibleWindowMs >= 2L * 60L * 60L * 1000L -> 5L * 60L * 1000L        // 5m
    visibleWindowMs >= 40L * 60L * 1000L -> 2L * 60L * 1000L             // 2m
    else -> 30L * 1000L                                                   // 30s
}
