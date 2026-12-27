package com.tenli.oneview.ui.features.event.detail

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.view.OrientationEventListener
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.Coil
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.compose.rememberAsyncImagePainter
import coil.memory.MemoryCache
import coil.request.ImageRequest
import coil.size.Precision
import com.tenli.oneview.R
import com.tenli.oneview.data.local.MonitorCacheManager
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.ui.component.AnchoredFilterDropdownMenu
import com.tenli.oneview.ui.component.AppConfirmDialog
import com.tenli.oneview.ui.component.CommonEmptyState
import com.tenli.oneview.ui.component.CustomDatePickerDialogModal
import com.tenli.oneview.ui.component.CustomRangePickerDialogModal
import com.tenli.oneview.ui.component.EventCardSkeletonList
import com.tenli.oneview.ui.component.FilterCellRow
import com.tenli.oneview.ui.component.LiveStreamPlayer
import com.tenli.oneview.ui.component.MediaStageEmptyState
import com.tenli.oneview.ui.component.MobileEventCard
import com.tenli.oneview.ui.component.MobileSectionHeader
import com.tenli.oneview.ui.component.MobileTopPopupManager
import com.tenli.oneview.ui.component.SheetCloseButton
import com.tenli.oneview.ui.component.VideoFrameImage
import com.tenli.oneview.ui.component.VideoPlayer
import com.tenli.oneview.ui.component.WaveDotsLoading
import com.tenli.oneview.ui.component.ZoomableMediaBox
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.features.event.buildCameraNameMap
import com.tenli.oneview.ui.features.event.cameraUuidOrNull
import com.tenli.oneview.ui.features.event.formatEventTimeOnly
import com.tenli.oneview.ui.features.event.isPlateBlacklisted
import com.tenli.oneview.ui.features.event.uniqueKey
import com.tenli.oneview.ui.theme.BrandActiveNavDark
import com.tenli.oneview.ui.theme.BrandLight
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.OrangeDeep
import com.tenli.oneview.ui.theme.Slate900
import com.tenli.oneview.ui.theme.WarningAmberDeep
import com.tenli.oneview.ui.theme.WarningOrange
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.caption
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.ui.utils.MediaActionHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun MediaViewport(
    selectedTab: EventMediaTab,
    isScreenActive: Boolean,
    isFullscreen: Boolean,
    isOverlayExpandingOrOpen: Boolean = false,
    isImageHiddenForOverlay: Boolean = false,
    inlineImageResetTrigger: Int = 0,
    inlineMediaResetTrigger: Int = 0,
    eventId: Int,
    cameraId: Int,
    hasSubStream: Boolean,
    display: EventDetailDisplay,
    liveStreamLoading: Boolean,
    liveStreamError: String?,
    liveStreamUrl: String?,
    liveStreamChannel: Int,
    liveCameraSnapshotUrl: String?,
    isEn: Boolean,
    modifier: Modifier = Modifier,
    onToggleFullscreen: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onLoadLiveStream: (Boolean) -> Unit,
    onSwitchLiveChannel: (Int) -> Unit,
    onLiveStreamFirstFrame: () -> Unit,
    onRetryLiveStream: () -> Unit,
    onStopLiveStream: () -> Unit
) {
    val currentOnToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
    val viewportBg = MaterialTheme.appColors.mediaBg
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(viewportBg),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = selectedTab,
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
            transitionSpec = {
                val isForward = MediaTabs.indexOf(targetState) >= MediaTabs.indexOf(initialState)
                val enterSlide = slideInHorizontally(
                    animationSpec = tween(durationMillis = 250, easing = SlideEasing),
                    initialOffsetX = { fullWidth -> if (isForward) fullWidth else -fullWidth }
                )
                val exitSlide = slideOutHorizontally(
                    animationSpec = tween(durationMillis = 250, easing = SlideEasing),
                    targetOffsetX = { fullWidth -> if (isForward) -fullWidth else fullWidth }
                )
                enterSlide togetherWith exitSlide
            },
            label = "mediaViewportTransition"
        ) { activeMediaTab ->
            val isTabActive = isScreenActive && activeMediaTab == selectedTab
            when (activeMediaTab) {
                EventMediaTab.LIVE_CAMERA -> LiveCameraPane(
                    eventId = eventId,
                    cameraId = cameraId,
                    hasSubStream = hasSubStream,
                    channel = liveStreamChannel,
                    snapshotUrl = display.imageUrl ?: liveCameraSnapshotUrl,
                    isCameraFallbackSnapshot = display.imageUrl.isNullOrEmpty(),
                    isLoading = liveStreamLoading,
                    error = liveStreamError,
                    streamUrl = liveStreamUrl,
                    isActive = isTabActive,
                    isFullscreen = isFullscreen,
                    smoothResetTrigger = inlineMediaResetTrigger,
                    isEn = isEn,
                    onToggleFullscreen = { currentOnToggleFullscreen() },
                    onZoomChanged = { currentOnZoomChanged(it) },
                    onLoad = onLoadLiveStream,
                    onSwitchChannel = onSwitchLiveChannel,
                    onFirstFrame = onLiveStreamFirstFrame,
                    onRetry = onRetryLiveStream,
                    onStop = onStopLiveStream
                )

                EventMediaTab.EVENT_IMAGE -> EventImageWithBoxes(
                    imageUrl = display.imageUrl,
                    boxes = display.boxes,
                    isFullscreen = isFullscreen,
                    isHiddenForOverlay = isImageHiddenForOverlay,
                    smoothResetTrigger = inlineImageResetTrigger,
                    isEn = isEn,
                    onToggleFullscreen = { currentOnToggleFullscreen() },
                    onZoomChanged = { currentOnZoomChanged(it) }
                )

                EventMediaTab.EVENT_VIDEO -> {
                    val noVideoText = if (isEn) "No event video" else "Không có video sự kiện"
                    val videoErrorText = if (isEn) "Unable to load video" else "Không thể tải video"
                    val videoUrl = display.videoUrl
                    if (videoUrl != null) {
                        var userWantsVideoPlay by remember(eventId, videoUrl) { mutableStateOf(true) }
                        VideoPlayer(
                            videoUrl = videoUrl,
                            thumbnailUrl = display.imageUrl,
                            deviceKey = UserSession.accessToken,
                            isOriginalRatio = isOverlayExpandingOrOpen,
                            isFullscreen = isFullscreen,
                            playWhenReady = userWantsVideoPlay,
                            isActive = isTabActive,
                            onPlayWhenReadyChange = { wantPlay -> userWantsVideoPlay = wantPlay },
                            errorText = videoErrorText,
                            onFullscreenToggle = { currentOnToggleFullscreen() },
                            enableZoom = true,
                            smoothResetTrigger = inlineMediaResetTrigger,
                            isExternallyTransformed = isOverlayExpandingOrOpen,
                            onZoomChanged = { currentOnZoomChanged(it) }
                        )
                    } else {
                        MediaStageEmptyState(
                            icon = LucideIcons.VideoOff,
                            text = noVideoText,
                            subtitle = if (isEn) {
                                "No video clip recorded for this event"
                            } else {
                                "Sự kiện này không có bản ghi video"
                            },
                            forceDark = isFullscreen,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCameraPane(
    eventId: Int,
    cameraId: Int,
    hasSubStream: Boolean,
    channel: Int,
    snapshotUrl: String?,
    isCameraFallbackSnapshot: Boolean = false,
    isLoading: Boolean,
    error: String?,
    streamUrl: String?,
    isActive: Boolean,
    isFullscreen: Boolean,
    smoothResetTrigger: Int = 0,
    isEn: Boolean,
    onToggleFullscreen: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onLoad: (Boolean) -> Unit,
    onSwitchChannel: (Int) -> Unit,
    onFirstFrame: () -> Unit,
    onRetry: () -> Unit,
    onStop: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    var isPlaying by remember(cameraId, streamUrl) { mutableStateOf(false) }
    var isOriginalRatio by remember(cameraId) { mutableStateOf(false) }
    var showInfo by remember(cameraId) { mutableStateOf(false) }
    var showChannelDropdown by remember(cameraId) { mutableStateOf(false) }
    var autoHideToken by remember(cameraId) { mutableIntStateOf(0) }
    val currentIsActive by rememberUpdatedState(isActive)
    val currentOnLoad by rememberUpdatedState(onLoad)
    val currentOnStop by rememberUpdatedState(onStop)

    LaunchedEffect(eventId, cameraId, isActive) {
        if (isActive) {
            onLoad(false)
        } else {
            isPlaying = false
            onStop()
        }
    }
    DisposableEffect(lifecycleOwner) {
        var stoppedInBackground = false
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                    stoppedInBackground = true
                    isPlaying = false
                    currentOnStop()
                }
                androidx.lifecycle.Lifecycle.Event.ON_START -> {
                    if (stoppedInBackground) {
                        stoppedInBackground = false
                        if (currentIsActive) {
                            currentOnLoad(true)
                        }
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (currentIsActive) {
                currentOnStop()
            }
        }
    }
    LaunchedEffect(showInfo, autoHideToken, isPlaying) {
        if (showInfo && isPlaying) {
            delay(3000L)
            showChannelDropdown = false
            showInfo = false
        }
    }

    ZoomableMediaBox(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isFullscreen) Color.Black else colors.mediaBg),
        zoomResetKey = "$eventId-$cameraId-$channel",
        smoothResetTrigger = smoothResetTrigger,
        enableDoubleTapZoom = true,
        badgeAlignment = Alignment.BottomStart,
        badgePadding = PaddingValues(spacing.space8),
        onZoomChanged = onZoomChanged,
        onTap = {
            if (error != null) {
                onLoad(true)
            } else if (isPlaying) {
                val nextShow = !showInfo
                showInfo = nextShow
                if (!nextShow) {
                    showChannelDropdown = false
                } else {
                    autoHideToken++
                }
            }
        },
        overlay = { _, _ ->
            if (error != null) {
                MediaStageEmptyState(
                    icon = LucideIcons.VideoOff,
                    text = error,
                    actionLabel = if (isEn) "Retry" else "Thử lại",
                    onAction = { onLoad(true) },
                    forceDark = isFullscreen,
                    modifier = Modifier.fillMaxSize()
                )
                if (isFullscreen) {
                    MediaFullscreenFloatingButton(
                        isFullscreen = true,
                        isEn = isEn,
                        onClick = onToggleFullscreen,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(spacing.space10)
                    )
                }
            }

            // Top-Right Stream Controls
            AnimatedVisibility(
                visible = showInfo && isPlaying && error == null,
                enter = fadeIn(animationSpec = tween(200)),
                exit = fadeOut(animationSpec = tween(200)),
                modifier = Modifier.fillMaxSize()
            ) {
                val overlayPillBg = colors.mediaBg.copy(alpha = 0.42f)
                val overlayPillBorder = colors.onMedia.copy(alpha = 0.12f)
                val pillHeight = spacing.iconButtonSmall
                val actionBtnSize = spacing.iconMedium
                val actionIconSize = spacing.iconSmall
                val textStyle = MaterialTheme.typography.labelMedium
                val pillShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
                val tinyShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }

                val currentStreamLabel = if (channel == 1) {
                    if (isEn) "Sub Stream" else "Luồng phụ"
                } else {
                    if (isEn) "Main Stream" else "Luồng chính"
                }
                val alternateStreamLabel = if (channel == 0) {
                    if (isEn) "Sub Stream" else "Luồng phụ"
                } else {
                    if (isEn) "Main Stream" else "Luồng chính"
                }
                val alternateChannel = if (channel == 0) 1 else 0

                Box(modifier = Modifier.fillMaxSize()) {
                    // Action Controls Pill + Channel Dropdown (Top-Right)
                    Column(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(spacing.space8),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Row(
                            modifier = Modifier
                                .height(pillHeight)
                                .clip(pillShape)
                                .background(overlayPillBg)
                                .border(spacing.borderMedium, overlayPillBorder, pillShape)
                                .padding(horizontal = spacing.space2),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.space2)
                        ) {
                            // 1. Channel selector (Luồng chính / Luồng phụ)
                            Row(
                                modifier = Modifier
                                    .height(actionBtnSize)
                                    .clip(tinyShape)
                                    .background(
                                        if (showChannelDropdown && hasSubStream) {
                                            colors.onMedia.copy(alpha = 0.2f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .alpha(if (hasSubStream) 1f else 0.65f)
                                    .then(
                                        if (hasSubStream) {
                                            Modifier.clickable {
                                                showChannelDropdown = !showChannelDropdown
                                                autoHideToken++
                                            }
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .padding(horizontal = spacing.space8),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.space4)
                            ) {
                                Text(
                                    text = currentStreamLabel,
                                    color = colors.onMedia,
                                    style = textStyle,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                                if (hasSubStream) {
                                    Icon(
                                        imageVector = LucideIcons.CaretDown,
                                        contentDescription = null,
                                        tint = colors.onMedia.copy(alpha = 0.85f),
                                        modifier = Modifier.size(spacing.iconTiny)
                                    )
                                }
                            }

                            // 2. Aspect ratio toggle button (Tỷ lệ khung hình gốc / Lấp đầy khung 16:9)
                            Box(
                                modifier = Modifier
                                    .size(actionBtnSize)
                                    .clip(tinyShape)
                                    .background(
                                        if (isOriginalRatio) {
                                            BrandActiveNavDark.copy(alpha = 0.35f)
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        showChannelDropdown = false
                                        autoHideToken++
                                        isOriginalRatio = !isOriginalRatio
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isOriginalRatio) LucideIcons.StretchHorizontal else LucideIcons.Proportions,
                                    contentDescription = if (isOriginalRatio) {
                                        if (isEn) "Fill 16:9 frame" else "Lấp đầy khung 16:9"
                                    } else {
                                        if (isEn) "Original aspect ratio" else "Tỷ lệ khung hình gốc"
                                    },
                                    tint = if (isOriginalRatio) BrandLight else colors.onMedia,
                                    modifier = Modifier.size(actionIconSize)
                                )
                            }

                            // 3. Reload stream button (Tải lại luồng trực tiếp)
                            Box(
                                modifier = Modifier
                                    .size(actionBtnSize)
                                    .clip(tinyShape)
                                    .clickable {
                                        showChannelDropdown = false
                                        autoHideToken++
                                        onLoad(true)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LucideIcons.RotateCw,
                                    contentDescription = if (isEn) "Reload live stream" else "Tải lại luồng trực tiếp",
                                    tint = colors.onMedia,
                                    modifier = Modifier.size(actionIconSize)
                                )
                            }
                        }

                        if (showChannelDropdown && hasSubStream) {
                            Spacer(modifier = Modifier.height(spacing.space4))
                            Box(
                                modifier = Modifier
                                    .padding(start = spacing.space3)
                                    .clip(tinyShape)
                                    .background(colors.mediaOverlay.copy(alpha = 0.95f))
                                    .border(
                                        spacing.borderMedium,
                                        colors.onMedia.copy(alpha = 0.15f),
                                        tinyShape
                                    )
                                    .clickable {
                                        showChannelDropdown = false
                                        autoHideToken++
                                        onSwitchChannel(alternateChannel)
                                    }
                                    .padding(
                                        horizontal = spacing.space10,
                                        vertical = spacing.space5
                                    ),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = alternateStreamLabel,
                                    color = colors.onMedia.copy(alpha = 0.9f),
                                    style = textStyle,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (error == null && (!isPlaying || showInfo)) {
                MediaFullscreenFloatingButton(
                    isFullscreen = isFullscreen,
                    isEn = isEn,
                    onClick = {
                        showChannelDropdown = false
                        onToggleFullscreen()
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(spacing.space8)
                )
            }
        }
    ) {
        if (!streamUrl.isNullOrEmpty() && error == null) {
            LiveStreamPlayer(
                wsUrl = streamUrl,
                cameraId = cameraId,
                isOriginalRatio = isOriginalRatio,
                isPaused = !isActive,
                onPlayingChange = { playing ->
                    isPlaying = playing
                    if (playing) {
                        onFirstFrame()
                    }
                },
                onErrorChange = { isErr ->
                    if (isErr && isActive) {
                        isPlaying = false
                        onRetry()
                    }
                }
            )
        }

        val showPreviewOverlay = (isLoading || !isPlaying) && error == null
        AnimatedVisibility(
            visible = showPreviewOverlay,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(300)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isFullscreen) Color.Black else colors.mediaBg),
                contentAlignment = Alignment.Center
            ) {
                if (!snapshotUrl.isNullOrEmpty()) {
                    val previewRequest = remember(snapshotUrl, cameraId, isCameraFallbackSnapshot) {
                        buildEventPreviewImageRequest(
                            context = context,
                            imageUrl = snapshotUrl,
                            cameraId = cameraId,
                            isCameraFallback = isCameraFallbackSnapshot
                        )
                    }
                    AsyncImage(
                        model = previewRequest,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = if (isFullscreen) ContentScale.Fit else ContentScale.FillBounds
                    )
                }
                if (isActive) {
                    WaveDotsLoading()
                }
            }
        }
    }
}

@Composable
private fun MediaFullscreenFloatingButton(
    isFullscreen: Boolean,
    isEn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val btnShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    Box(
        modifier = modifier
            .size(spacing.iconButtonSmall)
            .clip(btnShape)
            .background(colors.mediaBg.copy(alpha = 0.52f))
            .border(spacing.borderMedium, colors.onMedia.copy(alpha = 0.16f), btnShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isFullscreen) LucideIcons.Minimize else LucideIcons.Maximize,
            contentDescription = if (isFullscreen) {
                if (isEn) "Exit fullscreen" else "Thoát toàn màn hình"
            } else {
                if (isEn) "Fullscreen" else "Toàn màn hình"
            },
            tint = colors.onMedia,
            modifier = Modifier.size(spacing.iconSmall)
        )
    }
}

private fun findCachedEventImageKey(
    context: Context,
    imageUrl: String,
    cameraId: Int = 0
): String? {
    val memCache = Coil.imageLoader(context).memoryCache ?: return null
    fun has(key: String): Boolean = memCache[MemoryCache.Key(key)] != null

    val fullKey = "${imageUrl}_1280x720"
    if (has(fullKey)) return fullKey
    val gridKey = "${imageUrl}_800x450"
    if (has(gridKey)) return gridKey
    val mediumKey = "${imageUrl}_480x270"
    if (has(mediumKey)) return mediumKey
    val listKey = "${imageUrl}_420x236"
    if (has(listKey)) return listKey
    if (cameraId > 0) {
        val liveCamKey = MonitorCacheManager.liveStageMemCacheKey(cameraId, imageUrl)
        if (has(liveCamKey)) return liveCamKey
        val camCardKey = MonitorCacheManager.cardMemCacheKey(cameraId, imageUrl)
        if (has(camCardKey)) return camCardKey
    }
    if (has(imageUrl)) return imageUrl
    return null
}

private fun buildEventPreviewImageRequest(
    context: Context,
    imageUrl: String,
    cameraId: Int = 0,
    isCameraFallback: Boolean = false
): ImageRequest {
    val targetMemKey = if (isCameraFallback && cameraId > 0) {
        MonitorCacheManager.liveStageMemCacheKey(cameraId, imageUrl)
    } else {
        "${imageUrl}_1280x720"
    }
    val placeholderKey = findCachedEventImageKey(context, imageUrl, cameraId)
    return ImageRequest.Builder(context)
        .data(MonitorCacheManager.coilDataModel(imageUrl))
        .size(1280, 720)
        .precision(Precision.INEXACT)
        .allowHardware(true)
        .crossfade(false)
        .memoryCacheKey(targetMemKey)
        .apply {
            if (!imageUrl.startsWith("file://")) {
                diskCacheKey(
                    if (isCameraFallback && cameraId > 0) {
                        MonitorCacheManager.diskCacheKey(cameraId, imageUrl)
                    } else {
                        imageUrl.substringBefore('?')
                    }
                )
            }
            if (placeholderKey != null) {
                placeholderMemoryCacheKey(placeholderKey)
            }
        }
        .build()
}

private fun Modifier.drawEventBoundingBoxes(boxes: List<List<Float>>): Modifier =
    drawWithContent {
        drawContent()
        boxes.forEachIndexed { index, boxArr ->
            if (boxArr.size == 4) {
                val minX = boxArr[0]
                val minY = boxArr[1]
                val maxX = boxArr[2]
                val maxY = boxArr[3]
                drawRect(
                    color = BoundingBoxPalette[index % BoundingBoxPalette.size],
                    topLeft = Offset(minX * size.width, minY * size.height),
                    size = Size((maxX - minX) * size.width, (maxY - minY) * size.height),
                    style = BoundingBoxStroke
                )
            }
        }
    }

@Composable
private fun EventImageWithBoxes(
    imageUrl: String?,
    boxes: List<List<Float>>,
    isFullscreen: Boolean,
    isHiddenForOverlay: Boolean = false,
    smoothResetTrigger: Int = 0,
    isEn: Boolean,
    onToggleFullscreen: () -> Unit,
    onZoomChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val spacing = MaterialTheme.spacing
    var imageLoadError by remember(imageUrl) { mutableStateOf(false) }
    val request = remember(imageUrl) {
        if (imageUrl.isNullOrEmpty()) {
            null
        } else {
            buildEventPreviewImageRequest(context = context, imageUrl = imageUrl)
        }
    }
    if (request != null && !imageLoadError) {
        ZoomableMediaBox(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isFullscreen) Color.Black else MaterialTheme.appColors.mediaBg)
                .graphicsLayer { alpha = if (isHiddenForOverlay) 0f else 1f },
            zoomResetKey = imageUrl,
            smoothResetTrigger = smoothResetTrigger,
            enableDoubleTapZoom = true,
            badgeAlignment = Alignment.BottomStart,
            badgePadding = PaddingValues(spacing.space8),
            onZoomChanged = onZoomChanged,
            overlay = { _, _ ->
                MediaFullscreenFloatingButton(
                    isFullscreen = isFullscreen,
                    isEn = isEn,
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(spacing.space8)
                )
            }
        ) {
            val imageBoxModifier = if (isFullscreen) {
                Modifier.aspectRatio(16f / 9f, matchHeightConstraintsFirst = true)
            } else {
                Modifier.fillMaxSize()
            }
            AsyncImage(
                model = request,
                contentDescription = "Event Image",
                onError = { imageLoadError = true },
                modifier = imageBoxModifier.drawEventBoundingBoxes(boxes),
                contentScale = ContentScale.FillBounds
            )
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            MediaStageEmptyState(
                icon = LucideIcons.ImageOff,
                text = if (isEn) "No event photo" else "Không có ảnh sự kiện",
                forceDark = isFullscreen,
                modifier = Modifier.fillMaxSize()
            )
            if (isFullscreen) {
                MediaFullscreenFloatingButton(
                    isFullscreen = true,
                    isEn = isEn,
                    onClick = onToggleFullscreen,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(spacing.space8)
                )
            }
        }
    }
}

/**
 * Lớp phủ phóng to ngang 120Hz cho Ảnh sự kiện:
 * - Xoay trực tiếp từ khung 16:9 inline sang ngang (±90°) bằng GPU `graphicsLayer`, không làm xoay lại
 *   layout dọc bên dưới của `EventDetailScreen`.
 * - Hỗ trợ cảm biến xoay 2 chiều ngang (+90° / -90°), Pinch-to-Zoom 5x, chạm đúp 2.5x và khi bấm thu nhỏ
 *   sẽ xoay mượt ảnh thẳng về đúng khung inline ban đầu.
 */
@Composable
internal fun FullscreenEventImageOverlay(
    imageUrl: String,
    boxes: List<List<Float>>,
    isOpen: Boolean,
    progressProvider: () -> Float,
    originRect: Rect?,
    smoothResetTrigger: Int,
    isEn: Boolean,
    onRequestClose: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val spacing = MaterialTheme.spacing
    val request = remember(imageUrl) {
        buildEventPreviewImageRequest(context = context, imageUrl = imageUrl)
    }

    var targetLandscapeAngle by remember { mutableStateOf(90f) }
    LaunchedEffect(isOpen) {
        if (!isOpen) {
            delay(300L)
            targetLandscapeAngle = 90f
        }
    }
    DisposableEffect(context, isOpen) {
        if (!isOpen) {
            onDispose { }
        } else {
            val listener = object : OrientationEventListener(context) {
                override fun onOrientationChanged(orientation: Int) {
                    if (orientation == ORIENTATION_UNKNOWN) return
                    when (orientation) {
                        in 235..305 -> if (targetLandscapeAngle != 90f) targetLandscapeAngle = 90f
                        in 55..125 -> if (targetLandscapeAngle != -90f) targetLandscapeAngle = -90f
                    }
                }
            }
            if (listener.canDetectOrientation()) {
                listener.enable()
            }
            onDispose {
                listener.disable()
            }
        }
    }

    val animatedLandscapeAngleState = animateFloatAsState(
        targetValue = targetLandscapeAngle,
        animationSpec = tween(durationMillis = 260, easing = StandardEasing),
        label = "fullscreenImageLandscapeAngle"
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val rootW = constraints.maxWidth
        val rootH = constraints.maxHeight

        // Lớp nền đen mờ dần theo đúng tiến độ xoay mở / thu nhỏ ảnh
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(Color.Black, alpha = progressProvider().coerceIn(0f, 1f))
                }
                .then(
                    if (isOpen) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                    } else {
                        Modifier
                    }
                )
        )

        if (rootW > 0 && rootH > 0) {
            val landW = rootH
            val landH = rootW
            val targetAspect = 16f / 9f
            val fittedImgW: Float
            val fittedImgH: Float
            if (landW.toFloat() / landH.toFloat() >= targetAspect) {
                fittedImgH = landH.toFloat()
                fittedImgW = fittedImgH * targetAspect
            } else {
                fittedImgW = landW.toFloat()
                fittedImgH = fittedImgW / targetAspect
            }
            val fittedImgWidthDp = with(density) { fittedImgW.toDp() }
            val fittedImgHeightDp = with(density) { fittedImgH.toDp() }
            val safeControlPadding = PaddingValues(
                horizontal = spacing.space20,
                vertical = spacing.space12
            )

            Layout(
                content = {
                    ZoomableMediaBox(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = progressProvider().coerceIn(0f, 1f)
                                val startW = originRect?.width?.takeIf { it > 1f } ?: rootW.toFloat()
                                val startH = originRect?.height?.takeIf { it > 1f } ?: (startW * 9f / 16f)
                                val startCx = originRect?.center?.x ?: (rootW * 0.5f)
                                val startCy = originRect?.center?.y ?: (rootH * 0.5f)

                                val startScaleX = startW / fittedImgW
                                val startScaleY = startH / fittedImgH
                                val startTx = startCx - rootW * 0.5f
                                val startTy = startCy - rootH * 0.5f

                                scaleX = startScaleX + (1f - startScaleX) * p
                                scaleY = startScaleY + (1f - startScaleY) * p
                                rotationZ = animatedLandscapeAngleState.value * p
                                translationX = startTx * (1f - p)
                                translationY = startTy * (1f - p)
                            },
                        zoomResetKey = imageUrl,
                        smoothResetTrigger = smoothResetTrigger,
                        enableDoubleTapZoom = isOpen,
                        badgeAlignment = Alignment.BottomStart,
                        badgePadding = safeControlPadding,
                        overlay = { _, resetZoom ->
                            MediaFullscreenFloatingButton(
                                isFullscreen = true,
                                isEn = isEn,
                                onClick = {
                                    if (isOpen) {
                                        resetZoom()
                                        onRequestClose()
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(safeControlPadding)
                                    .graphicsLayer {
                                        alpha = progressProvider().coerceIn(0f, 1f)
                                    }
                            )
                        }
                    ) {
                        AsyncImage(
                            model = request,
                            contentDescription = "Event Image Fullscreen",
                            modifier = Modifier
                                .size(width = fittedImgWidthDp, height = fittedImgHeightDp)
                                .drawEventBoundingBoxes(boxes),
                            contentScale = ContentScale.FillBounds
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            ) { measurables, _ ->
                val placeable = measurables[0].measure(Constraints.fixed(landW, landH))
                layout(rootW, rootH) {
                    placeable.place((rootW - landW) / 2, (rootH - landH) / 2)
                }
            }
        }
    }
}

// =============================================================================================
// Event information board (.event-data-board)
// =============================================================================================

