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
internal fun RelatedEventsHeaderButton(
    isEn: Boolean,
    onClick: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val btnShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    Box(
        modifier = Modifier
            .size(spacing.iconButtonSmall)
            .clip(btnShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = LucideIcons.History,
            contentDescription = if (isEn) "Related events" else "Sự kiện liên quan",
            tint = colors.iconDefault,
            modifier = Modifier.size(spacing.iconSmallMedium)
        )
    }
}

@Composable
internal fun RelatedEventsBottomSheetOverlay(
    visible: Boolean,
    events: List<EventData>,
    activeEventId: Int,
    isLoading: Boolean,
    cameraNameMap: Map<String, String>,
    fallbackCameraName: String?,
    periodLabel: String,
    isPeriodMenuExpanded: Boolean,
    isEn: Boolean,
    periodAnchorModifier: Modifier,
    onTogglePeriodMenu: () -> Unit,
    onSelectEvent: (EventData) -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = MaterialTheme.spacing
    val colors = MaterialTheme.appColors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val relatedListState = rememberLazyListState()
    val sheetShape = remember(spacing.radiusLarge) {
        RoundedCornerShape(topStart = spacing.radiusLarge, topEnd = spacing.radiusLarge)
    }
    val filterCardShape = remember(spacing.radiusMedium) { RoundedCornerShape(spacing.radiusMedium) }
    val dragOffsetY = remember { Animatable(0f) }
    val dismissThresholdPx = remember(density) { with(density) { 64.dp.toPx() } }

    LaunchedEffect(visible) {
        dragOffsetY.snapTo(0f)
    }
    LaunchedEffect(periodLabel) {
        if (relatedListState.firstVisibleItemIndex > 0) {
            relatedListState.scrollToItem(0)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Lớp phủ mờ nhẹ phía dưới khung ảnh sự kiện
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(durationMillis = 200)),
            exit = fadeOut(animationSpec = tween(durationMillis = 180)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.24f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        // Bottom sheet trượt từ dưới lên, đè kín phần nội dung ngay bên dưới khung media 16:9
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                initialOffsetY = { fullHeight -> fullHeight },
                animationSpec = tween(durationMillis = 280, easing = SlideEasing)
            ),
            exit = slideOutVertically(
                targetOffsetY = { fullHeight -> fullHeight },
                animationSpec = tween(durationMillis = 220, easing = StandardEasing)
            ),
            modifier = Modifier.fillMaxSize()
        ) {
            val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = spacing.space6)
                    .graphicsLayer { translationY = dragOffsetY.value }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    ),
                shape = sheetShape,
                color = colors.pageBg,
                shadowElevation = spacing.space12,
                border = if (colors.isDark) BorderStroke(spacing.borderMedium, colors.border) else null
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header có thanh kéo + tiêu đề căn giữa + nút đóng tròn, hỗ trợ kéo xuống để đóng sheet
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(visible) {
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragOffsetY.value >= dismissThresholdPx) {
                                            onDismiss()
                                        } else {
                                            scope.launch {
                                                dragOffsetY.animateTo(
                                                    0f,
                                                    spring(stiffness = Spring.StiffnessMediumLow)
                                                )
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        scope.launch {
                                            dragOffsetY.animateTo(
                                                0f,
                                                spring(stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                    },
                                    onVerticalDrag = { change, dragAmount ->
                                        val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                                        if (next > 0f || dragAmount > 0f) {
                                            change.consume()
                                            scope.launch { dragOffsetY.snapTo(next) }
                                        }
                                    }
                                )
                            }
                            .padding(
                                top = spacing.space10,
                                bottom = spacing.space10,
                                start = spacing.space14,
                                end = spacing.space14
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .width(spacing.sheetHandleWidth)
                                .height(spacing.sheetHandleHeight)
                                .clip(CircleShape)
                                .background(colors.handle)
                        )
                        Spacer(modifier = Modifier.height(spacing.space8))
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (isEn) "Related events" else "Sự kiện liên quan",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.textStrong,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(horizontal = spacing.avatarSmall + spacing.space6)
                            )
                            SheetCloseButton(
                                onClick = onDismiss,
                                modifier = Modifier.align(Alignment.CenterEnd)
                            )
                        }
                    }

                    // Bộ lọc khoảng thời gian (Hôm nay / Hôm qua / 7 ngày qua / Tùy chọn ngày / Tùy chỉnh)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.space10)
                            .padding(bottom = spacing.space8)
                            .then(periodAnchorModifier)
                            .clip(filterCardShape)
                            .background(colors.surface)
                    ) {
                        FilterCellRow(
                            icon = LucideIcons.Clock,
                            badgeColor = WarningOrange,
                            label = periodLabel,
                            textColor = colors.textTitle,
                            secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            isExpanded = isPeriodMenuExpanded,
                            onClick = onTogglePeriodMenu
                        )
                    }

                    // Danh sách sự kiện liên quan
                    when {
                        isLoading -> {
                            EventCardSkeletonList(
                                isListView = true,
                                count = 4,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(top = spacing.space4)
                            )
                        }

                        events.isEmpty() -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(horizontal = spacing.space16),
                                contentAlignment = Alignment.Center
                            ) {
                                CommonEmptyState(
                                    text = if (isEn) "No related events" else "Không có sự kiện liên quan"
                                )
                            }
                        }

                        else -> {
                            LazyColumn(
                                state = relatedListState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(
                                    top = spacing.space2,
                                    bottom = navBarBottomDp + spacing.space20
                                )
                            ) {
                                items(
                                    items = events,
                                    key = { relEv -> "rel_${relEv.uniqueKey()}" },
                                    contentType = { CONTENT_TYPE_HISTORY_CARD }
                                ) { relEv ->
                                    val relCamName = relEv.cameraUuidOrNull?.let { cameraNameMap[it] }
                                        ?: relEv.data?.cameraName?.takeIf { it.isNotBlank() }
                                        ?: relEv.cameraName?.takeIf { it.isNotBlank() }
                                        ?: fallbackCameraName
                                        ?: "Camera"
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = spacing.space10, vertical = spacing.space5)
                                    ) {
                                        MobileEventCard(
                                            event = relEv,
                                            cameraName = relCamName,
                                            isListView = true,
                                            isSelected = relEv.id == activeEventId,
                                            enableSharedElement = false,
                                            onClick = { onSelectEvent(relEv) }
                                        )
                                    }
                                }

                                item(key = KEY_HISTORY_END) {
                                    HistoryEndMessage(
                                        text = if (isEn) "All events displayed" else "Đã hiển thị tất cả sự kiện"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryEndMessage(text: String) {
    val spacing = MaterialTheme.spacing
    val lineColor = MaterialTheme.appColors.textMuted.copy(alpha = 0.25f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = spacing.space28 + spacing.space2, vertical = spacing.space18),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        HorizontalDivider(
            modifier = Modifier.width(spacing.space48),
            thickness = spacing.borderMedium,
            color = lineColor
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.appColors.textMuted.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(horizontal = spacing.space12)
        )
        HorizontalDivider(
            modifier = Modifier.width(spacing.space48),
            thickness = spacing.borderMedium,
            color = lineColor
        )
    }
}

// =============================================================================================
// Building blocks dùng chung trong màn
// =============================================================================================

/** Thẻ nền surface bo 16dp, cách lề ngang 10dp (khung .event-data-board / biển số liên quan) */
