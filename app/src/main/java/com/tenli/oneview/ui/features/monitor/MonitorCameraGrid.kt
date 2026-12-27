package com.tenli.oneview.ui.features.monitor

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.tenli.oneview.R
import com.tenli.oneview.data.local.MonitorCacheManager
import com.tenli.oneview.data.local.UserPermissionManager
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.VideoModel
import com.tenli.oneview.ui.component.ActiveFilterChipItem
import com.tenli.oneview.ui.component.ActiveFilterChipsRow
import com.tenli.oneview.ui.component.CameraGridSkeleton
import com.tenli.oneview.ui.component.CardPressIndication
import com.tenli.oneview.ui.component.CommonEmptyState
import com.tenli.oneview.ui.component.EventCardSkeletonList
import com.tenli.oneview.ui.component.IconBadge
import com.tenli.oneview.ui.component.LiveStreamPlayer
import com.tenli.oneview.ui.component.MediaStageEmptyState
import com.tenli.oneview.ui.component.MobileEventCard
import com.tenli.oneview.ui.component.MobileFilterBottomSheet
import com.tenli.oneview.ui.component.MobileFullScreenOverlay
import com.tenli.oneview.ui.component.MobileSectionHeader
import com.tenli.oneview.ui.component.MobileTopActionButton
import com.tenli.oneview.ui.component.MobileTopBar
import com.tenli.oneview.ui.component.MobileTopPopupManager
import com.tenli.oneview.ui.component.SheetCloseButton
import com.tenli.oneview.ui.component.VideoPlayer
import com.tenli.oneview.ui.component.WaveDotsLoading
import com.tenli.oneview.ui.component.ZoomableMediaBox
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.features.event.parseVideoQueryTime
import com.tenli.oneview.ui.features.event.uniqueKey
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.features.main.CameraDetailBottomNavigation
import com.tenli.oneview.ui.features.main.CameraDetailTab
import com.tenli.oneview.ui.theme.BrandActiveNavDark
import com.tenli.oneview.ui.theme.BrandLight
import com.tenli.oneview.ui.theme.ErrorRed
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.caption
import com.tenli.oneview.ui.theme.micro
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.ui.utils.PlaybackVideoClipper
import com.tenli.oneview.ui.utils.TrackTopItemSizesEffect
import com.tenli.oneview.ui.utils.createTopItemSizeCache
import com.tenli.oneview.ui.utils.smoothScrollToTop
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

@Composable
internal fun CameraQuickFilterRow(
    selectedFilter: CameraQuickFilter,
    favoriteCount: Int,
    offlineCount: Int,
    isEn: Boolean,
    onSelectFilter: (CameraQuickFilter) -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val scrollState = rememberScrollState()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(
                start = spacing.space10,
                end = spacing.space10,
                top = spacing.space2,
                bottom = spacing.space4
            ),
        horizontalArrangement = Arrangement.spacedBy(spacing.space6),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Tất cả
        val isAllSelected = selectedFilter == CameraQuickFilter.ALL
        CameraQuickFilterChip(
            label = if (isEn) "All" else "Tất cả",
            isSelected = isAllSelected,
            activeBg = colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.12f),
            activeContentColor = colors.accent,
            leadingContent = null,
            onClick = { onSelectFilter(CameraQuickFilter.ALL) }
        )

        // 2. Yêu thích
        val isFavSelected = selectedFilter == CameraQuickFilter.FAVORITES
        val favStarColor = Color(0xFFF59E0B)
        val favLabel = if (isEn) {
            if (favoriteCount > 0) "Favorites ($favoriteCount)" else "Favorites"
        } else {
            if (favoriteCount > 0) "Yêu thích ($favoriteCount)" else "Yêu thích"
        }
        CameraQuickFilterChip(
            label = favLabel,
            isSelected = isFavSelected,
            activeBg = favStarColor.copy(alpha = if (colors.isDark) 0.22f else 0.14f),
            activeContentColor = if (colors.isDark) Color(0xFFFBBF24) else Color(0xFFB45309),
            leadingContent = {
                Icon(
                    imageVector = if (isFavSelected || favoriteCount > 0) LucideIcons.StarFilled else LucideIcons.Star,
                    contentDescription = null,
                    tint = if (isFavSelected || favoriteCount > 0) favStarColor else colors.textMuted,
                    modifier = Modifier.size(13.dp)
                )
            },
            onClick = { onSelectFilter(CameraQuickFilter.FAVORITES) }
        )

        // 3. Mất kết nối
        val isOffSelected = selectedFilter == CameraQuickFilter.OFFLINE
        val offlineRed = Color(0xFFEF4444)
        val offLabel = if (isEn) {
            "Offline ($offlineCount)"
        } else {
            "Mất kết nối ($offlineCount)"
        }
        CameraQuickFilterChip(
            label = offLabel,
            isSelected = isOffSelected,
            activeBg = offlineRed.copy(alpha = if (colors.isDark) 0.22f else 0.12f),
            activeContentColor = if (colors.isDark) Color(0xFFF87171) else Color(0xFFDC2626),
            leadingContent = {
                Icon(
                    imageVector = LucideIcons.WifiOff,
                    contentDescription = null,
                    tint = if (isOffSelected || offlineCount > 0) offlineRed else colors.textMuted,
                    modifier = Modifier.size(13.dp)
                )
            },
            onClick = { onSelectFilter(CameraQuickFilter.OFFLINE) }
        )
    }
}

@Composable
private fun CameraQuickFilterChip(
    label: String,
    isSelected: Boolean,
    activeBg: Color,
    activeContentColor: Color,
    leadingContent: (@Composable () -> Unit)?,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val shape = RoundedCornerShape(spacing.radiusSmall)
    val bgColor = if (isSelected) activeBg else colors.surface
    val textColor = if (isSelected) activeContentColor else colors.textMuted

    Row(
        modifier = Modifier
            .height(30.dp)
            .clip(shape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space10),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.space5)
    ) {
        leadingContent?.invoke()
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
internal fun MobileCameraSnapshotCard(
    camera: CameraModel,
    @Suppress("UNUSED_PARAMETER")
    isTabActive: Boolean,
    hasSnapKey: Boolean,
    snapshotUrl: String?,
    isFavorite: Boolean = false,
    isOffline: Boolean = false,
    onToggleFavorite: (CameraModel) -> Unit = {},
    onSnapshotError: (CameraModel) -> Unit,
    onClick: (CameraModel) -> Unit
) {
    val context = LocalContext.current
    val isEn = rememberIsEnglish()
    val haptic = LocalHapticFeedback.current
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing

    val currentCamera by rememberUpdatedState(camera)
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnToggleFavorite by rememberUpdatedState(onToggleFavorite)
    val currentOnSnapshotError by rememberUpdatedState(onSnapshotError)

    val handleCardClick: () -> Unit = remember {
        { currentOnClick(currentCamera) }
    }

    val cardShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
    val offlineBadgeShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }
    val pressIndication = remember(spacing.radiusCompact, colors.isDark) {
        CardPressIndication(
            pressedScale = 0.98f,
            pressOverlayColor = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f),
            cornerRadius = spacing.radiusCompact
        )
    }
    val noImageTint = remember(colors.textMuted) { colors.textMuted.copy(alpha = 0.72f) }
    val nameColor = colors.textTitle

    // Giữ cache key của ảnh đã tải thành công trước đó trong holder không gây recompose để tránh tạo lại ImageRequest 2 lần
    val lastLoadedCacheKeyHolder = remember(camera.id) { CacheKeyHolder() }
    var hasLoadedAnyImage by remember(camera.id) { mutableStateOf(false) }
    var isImageLoading by remember(camera.id, snapshotUrl) {
        mutableStateOf(!snapshotUrl.isNullOrEmpty() && !hasLoadedAnyImage)
    }
    var isImageError by remember(camera.id, snapshotUrl) { mutableStateOf(false) }

    val targetMemKey = remember(camera.id, snapshotUrl) {
        if (snapshotUrl.isNullOrEmpty()) null else MonitorCacheManager.cardMemCacheKey(camera.id, snapshotUrl)
    }
    val imageRequest = remember(camera.id, snapshotUrl) {
        if (snapshotUrl.isNullOrEmpty()) {
            null
        } else {
            ImageRequest.Builder(context)
                .data(MonitorCacheManager.coilDataModel(snapshotUrl))
                .size(SNAPSHOT_CARD_WIDTH_PX, SNAPSHOT_CARD_HEIGHT_PX)
                .precision(Precision.INEXACT)
                .allowHardware(true)
                .allowRgb565(true)
                .crossfade(false)
                .memoryCacheKey(targetMemKey)
                .diskCacheKey(MonitorCacheManager.diskCacheKey(camera.id, snapshotUrl))
                .placeholderMemoryCacheKey(lastLoadedCacheKeyHolder.key)
                .build()
        }
    }

    val isSnapshotLoading = !hasLoadedAnyImage &&
        (!hasSnapKey || (imageRequest != null && isImageLoading && !isImageError))
    val hasVisiblePhoto = imageRequest != null && !isImageError && hasLoadedAnyImage

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = null,
                indication = pressIndication,
                onClick = handleCardClick
            )
            .clip(cardShape)
            .background(colors.surface)
    ) {
        // .cam-card-thumb (16:9) - Giữ đồng bộ nền thẻ colors.surface (trắng ở Light mode, tối ở Dark mode) khi đang tải hoặc lỗi ảnh
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(LIVE_STAGE_ASPECT_RATIO),
            contentAlignment = Alignment.Center
        ) {
            if (imageRequest != null && !isImageError) {
                AsyncImage(
                    model = imageRequest,
                    contentDescription = camera.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    onSuccess = {
                        isImageLoading = false
                        isImageError = false
                        hasLoadedAnyImage = true
                        lastLoadedCacheKeyHolder.key = targetMemKey
                    },
                    onError = {
                        isImageLoading = false
                        if (!hasLoadedAnyImage) {
                            isImageError = true
                        }
                        currentOnSnapshotError(currentCamera)
                    }
                )
            } else if (hasSnapKey) {
                Box(
                    modifier = Modifier
                        .size(spacing.avatarMedium)
                        .clip(CircleShape)
                        .background(colors.controlBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isOffline) LucideIcons.VideoOff else LucideIcons.ImageOff,
                        contentDescription = null,
                        tint = noImageTint,
                        modifier = Modifier.size(spacing.iconRegular)
                    )
                }
            }

            if (!hasVisiblePhoto && !isSnapshotLoading) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(spacing.borderHairline)
                        .background(colors.divider)
                )
            }

            if (isOffline && !isSnapshotLoading) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = spacing.space6, top = spacing.space6)
                        .clip(offlineBadgeShape)
                        .background(Color(0xFFDC2626).copy(alpha = 0.88f))
                        .padding(horizontal = spacing.space6, vertical = spacing.space2),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space3)
                ) {
                    Icon(
                        imageVector = LucideIcons.WifiOff,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = if (isEn) "Offline" else "Mất kết nối",
                        color = Color.White,
                        style = MaterialTheme.typography.micro,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            if (!isSnapshotLoading) {
                val starContainerBg = if (hasVisiblePhoto) {
                    Color.Black.copy(alpha = if (isFavorite) 0.48f else 0.34f)
                } else {
                    colors.controlBg
                }
                val starIconTint = when {
                    isFavorite -> Color(0xFFF59E0B)
                    hasVisiblePhoto -> Color.White.copy(alpha = 0.88f)
                    else -> colors.textMuted.copy(alpha = 0.72f)
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = spacing.space6, top = spacing.space6)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(starContainerBg)
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = {
                                try {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } catch (_: Exception) {
                                }
                                currentOnToggleFavorite(currentCamera)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorite) LucideIcons.StarFilled else LucideIcons.Star,
                        contentDescription = if (isEn) "Favorite" else "Yêu thích",
                        tint = starIconTint,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // .cam-card-footer: ẩn tên camera trong lúc đang loading ảnh snapshot, chỉ hiển thị sau khi tải xong
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = spacing.avatarSmall)
                .padding(horizontal = spacing.space10, vertical = spacing.space6)
                .graphicsLayer {
                    alpha = if (isSnapshotLoading) 0f else 1f
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = camera.name,
                color = nameColor,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
internal fun MobileGroupFilterBottomSheet(
    title: String,
    rows: List<GroupSheetRow>,
    selectedFilterNodeKey: String,
    onDismiss: () -> Unit,
    onToggleExpand: (String) -> Unit,
    onRowClick: (String) -> Unit
) {
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing

    MobileFullScreenOverlay(
        onDismissRequest = onDismiss
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = spacing.contentMaxWidth)
                    .fillMaxWidth()
                    .heightIn(max = GroupFilterSheetMaxHeight)
                    .clip(RoundedCornerShape(topStart = spacing.radiusLarge, topEnd = spacing.radiusLarge))
                    .background(colors.surfaceGrouped)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = spacing.space16)
                    .padding(top = spacing.space10, bottom = spacing.space20)
            ) {
                // Sheet Header (drag handle + icon ở giữa + tiêu đề căn giữa + nút đóng)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(spacing.sheetHandleWidth)
                        .height(spacing.sheetHandleHeight)
                        .clip(CircleShape)
                        .background(colors.handle)
                )

                Spacer(modifier = Modifier.height(spacing.space10))

                Box(modifier = Modifier.fillMaxWidth()) {
                    IconBadge(
                        icon = LucideIcons.ListFilter,
                        backgroundColor = colors.accent,
                        size = spacing.avatarLarge,
                        iconSize = spacing.space28,
                        cornerRadius = spacing.radiusMedium,
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = spacing.space4)
                    )

                    SheetCloseButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.TopEnd)
                    )
                }

                Spacer(modifier = Modifier.height(spacing.space14))

                Text(
                    text = title,
                    color = colors.textStrong,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = spacing.space8)
                        .padding(bottom = spacing.space16)
                )

                // Sheet Body
                if (rows.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(GroupFilterEmptyHeight)
                            .clip(RoundedCornerShape(spacing.radiusMedium))
                            .background(colors.surfaceRaised),
                        contentAlignment = Alignment.Center
                    ) {
                        CommonEmptyState(text = if (isEn) "No camera groups" else "Không có nhóm camera")
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(spacing.radiusMedium))
                            .background(colors.surfaceRaised)
                            .padding(vertical = spacing.space4),
                        verticalArrangement = Arrangement.spacedBy(spacing.space2)
                    ) {
                        // Top option: "Tất cả camera" / "All cameras"
                        item(key = MonitorViewModel.FILTER_ALL) {
                            val isAllSelected = selectedFilterNodeKey == MonitorViewModel.FILTER_ALL
                            val allIconTint = if (isAllSelected) colors.accent else colors.textMuted
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = GroupRowBaseHeight)
                                    .clip(RoundedCornerShape(spacing.radiusSmall))
                                    .background(
                                        if (isAllSelected) colors.accent.copy(alpha = 0.12f) else Color.Transparent
                                    )
                                    .clickable { onRowClick(MonitorViewModel.FILTER_ALL) }
                                    .padding(
                                        start = spacing.space10,
                                        end = spacing.space10,
                                        top = spacing.space6,
                                        bottom = spacing.space6
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                            ) {
                                Spacer(modifier = Modifier.size(spacing.iconMedium))

                                Icon(
                                    imageVector = LucideIcons.Folder,
                                    contentDescription = null,
                                    tint = allIconTint,
                                    modifier = Modifier.size(spacing.iconSmall)
                                )

                                Text(
                                    text = if (isEn) "All cameras" else "Tất cả camera",
                                    color = if (isAllSelected) colors.accent else colors.textStrong,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isAllSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                if (isAllSelected) {
                                    Icon(
                                        imageVector = LucideIcons.Check,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(spacing.iconSmall)
                                    )
                                }
                            }
                        }

                        items(items = rows, key = { it.key }) { row ->
                            val isSelected = selectedFilterNodeKey == row.key
                            val indentDp = spacing.space10 + (spacing.space16 * minOf(row.depth, 5))
                            val iconTint = if (isSelected) colors.accent else colors.textMuted

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = GroupRowBaseHeight)
                                    .clip(RoundedCornerShape(spacing.radiusSmall))
                                    .background(
                                        if (isSelected) colors.accent.copy(alpha = 0.12f) else Color.Transparent
                                    )
                                    .clickable { onRowClick(row.key) }
                                    .padding(
                                        start = indentDp,
                                        end = spacing.space10,
                                        top = spacing.space6,
                                        bottom = spacing.space6
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                            ) {
                                if (row.hasSubGroups) {
                                    Box(
                                        modifier = Modifier
                                            .size(spacing.iconMedium)
                                            .clip(RoundedCornerShape(spacing.radiusTiny))
                                            .clickable { onToggleExpand(row.key) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = LucideIcons.ChevronDown,
                                            contentDescription = if (isEn) "Expand group" else "Mở rộng nhóm",
                                            tint = iconTint,
                                            modifier = Modifier
                                                .size(spacing.iconSmall)
                                                .rotate(if (row.isExpanded) 0f else -90f)
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.size(spacing.iconMedium))
                                }

                                Icon(
                                    imageVector = if (row.isExpanded && row.hasSubGroups) {
                                        LucideIcons.FolderOpen
                                    } else {
                                        LucideIcons.Folder
                                    },
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(spacing.iconSmall)
                                )

                                Text(
                                    text = row.title,
                                    color = if (isSelected) colors.accent else colors.textStrong,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected || row.isVmsNode) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                if (isSelected) {
                                    Icon(
                                        imageVector = LucideIcons.Check,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(spacing.iconSmall)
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
fun CameraGridItem(
    selectedCamera: SelectedCamera,
    isTabActive: Boolean = true,
    isEntering: Boolean = false,
    isClosing: Boolean = false,
    onClick: () -> Unit,
    onRetryClick: () -> Unit,
    onSuccess: () -> Unit,
    onSnapshotError: () -> Unit = {},
    onFullscreenClick: () -> Unit,
    onBackToLiveClick: () -> Unit,
    onSwitchChannel: (Int) -> Unit = {},
    onRemoveClick: () -> Unit = {},
    onZoomChanged: (Boolean) -> Unit = {},
    isOriginalRatio: Boolean = false,
    onToggleOriginalRatio: () -> Unit = {},
    isFullscreen: Boolean = false,
    isCompact: Boolean = false,
    showOverlayControls: Boolean = true,
    showFullscreenButton: Boolean = true,
    showCloseButton: Boolean = true
) {
    val context = LocalContext.current
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val deviceKey = UserSession.accessToken
    // Không reset isLiveViewPlaying về false ngay ở Frame 1 khi bấm Back (isClosing = true)
    // để giữ nguyên khung hình video cuối cùng trong suốt 240ms trượt đóng mà không bật lại vòng xoay loading
    var isLiveViewPlaying by remember(selectedCamera.camera.id, selectedCamera.streamUrl) { mutableStateOf(false) }
    var isLiveViewError by remember(selectedCamera.camera.id, selectedCamera.streamUrl) { mutableStateOf(false) }
    var snapshotFailed by remember(selectedCamera.camera.id, selectedCamera.fallbackImageUrl) { mutableStateOf(false) }
    val hasError = isLiveViewError || selectedCamera.streamUrl.startsWith("error://")
    val hasSub = remember(selectedCamera.camera.id, selectedCamera.camera.sub, selectedCamera.camera.main) {
        selectedCamera.camera.sub.isNotBlank() && selectedCamera.camera.main.isNotBlank()
    }

    // Tỉ lệ khung hình live ('contain' / 'cover') do MonitorViewModel + MonitorRepository quản lý (chuẩn MVVM)
    val toggleAspectRatio = onToggleOriginalRatio

    // Khi showOverlayControls = false (ô live inline trong tab Trực tiếp): không hiển thị tên cam,
    // các nút điều khiển hay nút phóng to, và chạm vào ô live sẽ không bật overlay.
    // Khi showOverlayControls = true (chế độ toàn màn hình): chạm để bật/tắt overlay và tự ẩn sau 3 giây.
    var showInfo by remember(selectedCamera.camera.id) { mutableStateOf(false) }
    var showChannelDropdown by remember(selectedCamera.camera.id) { mutableStateOf(false) }
    var autoHideToken by remember(selectedCamera.camera.id) { mutableIntStateOf(0) }
    LaunchedEffect(showOverlayControls) {
        if (!showOverlayControls) {
            showInfo = false
            showChannelDropdown = false
        }
    }
    LaunchedEffect(showInfo, autoHideToken, showOverlayControls) {
        if (showOverlayControls && showInfo) {
            delay(3000L)
            showInfo = false
            showChannelDropdown = false
        } else {
            showChannelDropdown = false
        }
    }

    val surfaceBg = if (isFullscreen || isOriginalRatio || !showCloseButton) colors.mediaBg else colors.surface
    val stateOverlayBg = if (isFullscreen) colors.mediaBg else colors.surface

    // Chờ hoàn tất hiệu ứng trượt mở (isEntering = false, ~280ms) mới mount ExoPlayer/TextureView để trượt vào mượt 120fps;
    // Khi trượt đóng (isClosing = true), giữ PlayerView với trạng thái isPaused = true (ngắt ngay WS & giải mã) cho đến khi trượt xong mới tháo View.
    val isStreamPaused = isClosing || !isTabActive
    val canPlayStream = (isTabActive || (isClosing && isLiveViewPlaying)) &&
        !isEntering &&
        selectedCamera.streamUrl.isNotEmpty() &&
        !selectedCamera.streamUrl.startsWith("error://")

    ZoomableMediaBox(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaceBg),
        zoomResetKey = "${selectedCamera.camera.id}_${selectedCamera.streamUrl}_$isFullscreen",
        enableDoubleTapZoom = false,
        showZoomBadge = !isCompact,
        badgeAlignment = Alignment.BottomStart,
        badgePadding = PaddingValues(if (isCompact) spacing.space4 else spacing.space8),
        onTap = if (showOverlayControls) {
            {
                onClick()
                if (showInfo) {
                    showInfo = false
                    showChannelDropdown = false
                } else {
                    showInfo = true
                    autoHideToken++
                }
            }
        } else null,
        onDoubleTap = if (showOverlayControls) {
            {
                if (!isCompact && showFullscreenButton) {
                    showInfo = false
                    showChannelDropdown = false
                    onFullscreenClick()
                } else {
                    onClick()
                    showInfo = !showInfo
                    if (showInfo) autoHideToken++ else showChannelDropdown = false
                }
            }
        } else null,
        onZoomChanged = onZoomChanged,
        overlay = { _, _ ->
            // Error Overlay (chạm để tải lại luồng live giống reloadStream trong LiveVideoView.vue)
            if (hasError) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(stateOverlayBg)
                        .clickable {
                            onClick()
                            if (showOverlayControls) {
                                showInfo = true
                                autoHideToken++
                            }
                            showChannelDropdown = false
                            onBackToLiveClick()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val errorMsg = when {
                        selectedCamera.streamUrl.startsWith("error://no-video") -> if (isEn) "No signal" else "Không có tín hiệu"
                        selectedCamera.streamUrl.startsWith("error://failed") -> if (isEn) "Camera connection error" else "Lỗi kết nối camera"
                        else -> if (isEn) "Video load error" else "Lỗi tải video"
                    }
                    MediaStageEmptyState(
                        icon = LucideIcons.VideoOff,
                        text = errorMsg,
                        forceDark = isFullscreen
                    )
                }
            }

            // Top-Left Camera Name Pill (.info-name), Top-Right Action Pill (.info-action),
            // & Bottom-Right Fullscreen Button (.fullscreen-btn) — chỉ hiển thị khi showOverlayControls = true
            if (showOverlayControls) {
            AnimatedVisibility(
                visible = showInfo,
                enter = fadeIn(animationSpec = tween(200)),
                exit = fadeOut(animationSpec = tween(200)),
                modifier = Modifier.fillMaxSize()
            ) {
                val overlayPillBg = colors.mediaBg.copy(alpha = 0.42f)
                val overlayPillBorder = colors.onMedia.copy(alpha = 0.12f)
                val edgePadding = if (isCompact) spacing.space4 else spacing.space8
                val pillHeight = if (isCompact) spacing.iconMedium else spacing.iconButtonSmall
                val pillInnerPad = if (isCompact) spacing.space1 else spacing.space2
                val actionBtnSize = if (isCompact) spacing.iconRegular else spacing.iconMedium
                val actionIconSize = if (isCompact) spacing.iconXSmall else spacing.iconSmall
                val textStyle = if (isCompact) MaterialTheme.typography.caption else MaterialTheme.typography.labelMedium

                val currentStreamLabel = if (selectedCamera.channel == 1) {
                    if (isEn) "Sub Stream" else "Luồng phụ"
                } else {
                    if (isEn) "Main Stream" else "Luồng chính"
                }
                val alternateStreamLabel = if (selectedCamera.channel == 0) {
                    if (isEn) "Sub Stream" else "Luồng phụ"
                } else {
                    if (isEn) "Main Stream" else "Luồng chính"
                }
                val alternateChannel = if (selectedCamera.channel == 0) 1 else 0

                Box(modifier = Modifier.fillMaxSize()) {
                    // .info-container -> .info
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(edgePadding),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        // .info-name (cùng chiều cao pillHeight với .info-action để cân đối trên 1 hàng)
                        Box(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(end = spacing.space8)
                                .height(pillHeight)
                                .clip(RoundedCornerShape(spacing.radiusSmall))
                                .background(overlayPillBg)
                                .border(spacing.borderMedium, overlayPillBorder, RoundedCornerShape(spacing.radiusSmall))
                                .padding(horizontal = if (isCompact) spacing.space6 else spacing.space8),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = selectedCamera.camera.name,
                                color = colors.onMedia,
                                style = textStyle,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // .info-action + .channel-dropdown
                        Column(
                            horizontalAlignment = Alignment.Start
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(pillHeight)
                                    .clip(RoundedCornerShape(spacing.radiusSmall))
                                    .background(overlayPillBg)
                                    .border(spacing.borderMedium, overlayPillBorder, RoundedCornerShape(spacing.radiusSmall))
                                    .padding(horizontal = pillInnerPad),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(spacing.space2)
                            ) {
                                // 1. .channel-selector (Luồng chính / Luồng phụ)
                                Row(
                                    modifier = Modifier
                                        .height(actionBtnSize)
                                        .clip(RoundedCornerShape(spacing.radiusTiny))
                                        .background(
                                            if (showChannelDropdown && hasSub) {
                                                colors.onMedia.copy(alpha = 0.2f)
                                            } else {
                                                Color.Transparent
                                            }
                                        )
                                        .alpha(if (hasSub) 1f else 0.65f)
                                        .then(
                                            if (hasSub) {
                                                Modifier.clickable {
                                                    showChannelDropdown = !showChannelDropdown
                                                    autoHideToken++
                                                }
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .padding(horizontal = if (isCompact) spacing.space6 else spacing.space8),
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
                                    if (hasSub) {
                                        Icon(
                                            imageVector = LucideIcons.CaretDown,
                                            contentDescription = null,
                                            tint = colors.onMedia.copy(alpha = 0.85f),
                                            modifier = Modifier.size(spacing.iconTiny)
                                        )
                                    }
                                }

                                // 2. .aspect-ratio-btn (Tỷ lệ khung hình gốc / Lấp đầy khung 16:9)
                                Box(
                                    modifier = Modifier
                                        .size(actionBtnSize)
                                        .clip(RoundedCornerShape(spacing.radiusTiny))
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
                                            toggleAspectRatio()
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

                                // 3. .reload-button (Tải lại luồng trực tiếp)
                                Box(
                                    modifier = Modifier
                                        .size(actionBtnSize)
                                        .clip(RoundedCornerShape(spacing.radiusTiny))
                                        .clickable {
                                            showChannelDropdown = false
                                            autoHideToken++
                                            onBackToLiveClick()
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

                                // 4. .action-button (Close x-circle, nếu bật showCloseButton)
                                if (!isFullscreen && showCloseButton) {
                                    Box(
                                        modifier = Modifier
                                            .size(actionBtnSize)
                                            .clip(RoundedCornerShape(spacing.radiusTiny))
                                            .clickable {
                                                showChannelDropdown = false
                                                onRemoveClick()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = LucideIcons.XCircle,
                                            contentDescription = if (isEn) "Close live stream" else "Đóng luồng trực tiếp",
                                            tint = colors.onMedia,
                                            modifier = Modifier.size(actionIconSize)
                                        )
                                    }
                                }
                            }

                            // .channel-dropdown (nằm ngay dưới .channel-selector, cách 4dp)
                            if (showChannelDropdown && hasSub) {
                                Spacer(modifier = Modifier.height(spacing.space4))
                                Box(
                                    modifier = Modifier
                                        .padding(start = if (isCompact) spacing.space2 else spacing.space3)
                                        .clip(RoundedCornerShape(spacing.radiusTiny))
                                        .background(colors.mediaOverlay.copy(alpha = 0.95f))
                                        .border(
                                            spacing.borderMedium,
                                            colors.onMedia.copy(alpha = 0.15f),
                                            RoundedCornerShape(spacing.radiusTiny)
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

                    // Bottom-Right Fullscreen Button (.fullscreen-btn)
                    if (showFullscreenButton && (isLiveViewPlaying || isFullscreen)) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(if (isCompact) spacing.space4 else spacing.space6)
                                .size(if (isFullscreen) spacing.iconLarge else spacing.iconButtonSmall)
                                .clip(RoundedCornerShape(spacing.radiusSmall))
                                .background(overlayPillBg)
                                .border(spacing.borderMedium, overlayPillBorder, RoundedCornerShape(spacing.radiusSmall))
                                .clickable {
                                    showInfo = false
                                    showChannelDropdown = false
                                    onFullscreenClick()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) LucideIcons.Minimize else LucideIcons.Maximize,
                                contentDescription = if (isEn) "Fullscreen" else "Toàn màn hình",
                                tint = colors.onMedia,
                                modifier = Modifier.size(if (isFullscreen) spacing.iconSmallMedium else spacing.iconSmall)
                            )
                        }
                    }
                }
            }
            }
        }
    ) {
        if (canPlayStream) {
            if (selectedCamera.streamUrl.startsWith("ws")) {
                LiveStreamPlayer(
                    wsUrl = selectedCamera.streamUrl,
                    cameraId = selectedCamera.camera.id,
                    isOriginalRatio = isOriginalRatio,
                    isPaused = isStreamPaused,
                    showInternalOverlay = false,
                    onPlayingChange = {
                        isLiveViewPlaying = it
                        if (it) {
                            onSuccess()
                        }
                    },
                    onErrorChange = { isError ->
                        if (!isStreamPaused) {
                            isLiveViewError = isError
                            if (isError) {
                                onRetryClick()
                            }
                        }
                    }
                )
            } else {
                VideoPlayer(
                    videoUrl = selectedCamera.streamUrl,
                    thumbnailUrl = null,
                    deviceKey = deviceKey,
                    isOriginalRatio = isOriginalRatio,
                    playWhenReady = !isStreamPaused,
                    isActive = !isStreamPaused,
                    onPlayingChange = {
                        isLiveViewPlaying = it
                        if (it) {
                            onSuccess()
                        }
                    },
                    onErrorChange = { isLiveViewError = it }
                )
            }
        }

        // Cached Snapshot Preview + Loading Overlay (.cached-snapshot-preview & fade-snapshot 0.35s)
        val isLoadingStream = !isLiveViewPlaying && !hasError
        val camId = selectedCamera.camera.id
        val fallbackUrl = selectedCamera.fallbackImageUrl
        val lastFallbackKeyHolder = remember(camId) { CacheKeyHolder() }
        val targetFallbackMemKey = remember(camId, fallbackUrl) {
            if (fallbackUrl.isEmpty()) null else MonitorCacheManager.liveStageMemCacheKey(camId, fallbackUrl)
        }
        val cardFallbackMemKey = remember(camId, fallbackUrl) {
            if (fallbackUrl.isEmpty()) null else MonitorCacheManager.cardMemCacheKey(camId, fallbackUrl)
        }
        val fallbackImageRequest = remember(camId, fallbackUrl) {
            if (fallbackUrl.isEmpty()) {
                null
            } else {
                ImageRequest.Builder(context)
                    .data(MonitorCacheManager.coilDataModel(fallbackUrl))
                    .size(LIVE_STAGE_SNAPSHOT_WIDTH_PX, LIVE_STAGE_SNAPSHOT_HEIGHT_PX)
                    .precision(Precision.INEXACT)
                    .allowHardware(true)
                    .allowRgb565(true)
                    .crossfade(false)
                    .memoryCacheKey(targetFallbackMemKey)
                    .diskCacheKey(MonitorCacheManager.diskCacheKey(camId, fallbackUrl))
                    .placeholderMemoryCacheKey(lastFallbackKeyHolder.key ?: cardFallbackMemKey)
                    .build()
            }
        }
        AnimatedVisibility(
            visible = isLoadingStream,
            enter = fadeIn(animationSpec = tween(150)),
            exit = fadeOut(animationSpec = tween(350)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(stateOverlayBg),
                contentAlignment = Alignment.Center
            ) {
                if (fallbackImageRequest != null && !snapshotFailed) {
                    AsyncImage(
                        model = fallbackImageRequest,
                        contentDescription = selectedCamera.camera.name,
                        contentScale = if (isOriginalRatio) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        onSuccess = {
                            lastFallbackKeyHolder.key = targetFallbackMemKey
                        },
                        onError = {
                            if (lastFallbackKeyHolder.key == null) {
                                snapshotFailed = true
                            }
                            onSnapshotError()
                        }
                    )
                }
                if (isTabActive && !isClosing) {
                    WaveDotsLoading(dotColor = colors.accent)
                }
            }
        }
    }
}
