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

private const val LIVE_STAGE_ASPECT_RATIO = 16f / 9f
private const val SNAPSHOT_CARD_WIDTH_PX = 420
private const val SNAPSHOT_CARD_HEIGHT_PX = 236
private const val LIVE_STAGE_SNAPSHOT_WIDTH_PX = 1280
private const val LIVE_STAGE_SNAPSHOT_HEIGHT_PX = 720
private const val LIVE_PAGE_ENTER_DURATION_MS = 260
private const val LIVE_PAGE_EXIT_DURATION_MS = 230
private val LivePageEnterEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val LivePageExitEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
private val LiveSheetDismissTravelDistance = 950.dp
private val LiveSheetPreConsumeVerticalSlop = 5.dp
private val LiveSheetVerticalLockSlop = 14.dp
private const val LIVE_SHEET_DRAG_RESISTANCE = 0.9f
private const val LIVE_SHEET_DRAGGED_THRESHOLD_PX = 2f
private const val LIVE_SHEET_DISMISS_DISTANCE_DP = 85f
private const val LIVE_SHEET_DISMISS_FLICK_DISTANCE_DP = 42f
private const val LIVE_SHEET_DISMISS_FLICK_VELOCITY_DP_PER_MS = 0.45f
private const val LIVE_SHEET_DISMISS_FLICK_MAX_MS = 400L
private const val LIVE_SHEET_SCRIM_MAX_ALPHA = 0.45f
private val GroupFilterSheetMaxHeight = 520.dp
private val GroupFilterEmptyHeight = 160.dp
private val GroupRowBaseHeight = 38.dp

private class CacheKeyHolder(var key: String? = null)
private val cameraFitRatioCache = ConcurrentHashMap<Int, Boolean>()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitorScreen(
    viewModel: MonitorViewModel = viewModel(factory = MonitorViewModel.Factory),
    gridState: LazyGridState = rememberLazyGridState(),
    isTabActive: Boolean = true,
    isLiveOverlayRevealing: Boolean = false,
    onEventClick: (Int) -> Unit = {},
    onFullscreenChange: (Boolean) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isEn = rememberIsEnglish()
    val activity = LocalContext.current as? Activity
    val view = LocalView.current
    val uiScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val searchFocusRequester = remember { FocusRequester() }
    var isSearchExpanded by remember { mutableStateOf(false) }
    val currentSearchQuery by rememberUpdatedState(uiState.searchQuery)
    val dismissKeyboard: () -> Unit = remember(focusManager, keyboardController) {
        {
            focusManager.clearFocus()
            keyboardController?.hide()
            if (currentSearchQuery.isEmpty()) {
                isSearchExpanded = false
            }
        }
    }
    val cameraGridState = gridState
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing

    val activeLiveCamera = uiState.selectedCameras.getOrNull(0)
    val isLiveScreenOpen = activeLiveCamera != null

    val onCardSnapshotError: (CameraModel) -> Unit = remember(viewModel) {
        { cam -> viewModel.onCardSnapshotError(cam) }
    }
    val onCardClick: (CameraModel) -> Unit = remember(viewModel, dismissKeyboard, view, uiScope) {
        { cam ->
            val keyboardWasOpen = ViewCompat.getRootWindowInsets(view)
                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
            dismissKeyboard()
            if (keyboardWasOpen) {
                // Nếu bàn phím đang mở: ưu tiên đóng bàn phím xong hoàn toàn (~240ms) rồi mới trượt mở màn hình Live
                uiScope.launch {
                    delay(240L)
                    viewModel.openLiveCamera(cam)
                }
            } else {
                viewModel.openLiveCamera(cam)
            }
        }
    }
    val onToggleFavorite: (CameraModel) -> Unit = remember(viewModel) {
        { cam -> viewModel.toggleFavoriteCamera(cam.id) }
    }

    LaunchedEffect(uiState.searchQuery) {
        if (uiState.searchQuery.isNotEmpty()) {
            isSearchExpanded = true
        }
    }

    LaunchedEffect(isSearchExpanded) {
        if (isSearchExpanded) {
            delay(32L)
            runCatching { searchFocusRequester.requestFocus() }
            keyboardController?.show()
        }
    }

    BackHandler(
        enabled = isTabActive && isSearchExpanded && uiState.searchQuery.isEmpty() && !isLiveScreenOpen && !uiState.showGroupFilterSheet
    ) {
        dismissKeyboard()
    }

    var wasDeactivated by remember { mutableStateOf(true) }
    LaunchedEffect(isTabActive) {
        viewModel.setMonitorTabActive(isTabActive)
        if (!isTabActive) {
            dismissKeyboard()
            wasDeactivated = true
        } else if (wasDeactivated) {
            wasDeactivated = false
            viewModel.refreshActiveStreams()
            viewModel.loadVisibleCameraSnapshots()
        }
    }

    LaunchedEffect(isLiveScreenOpen) {
        if (isLiveScreenOpen) {
            dismissKeyboard()
        }
    }

    LaunchedEffect(cameraGridState.isScrollInProgress) {
        if (cameraGridState.isScrollInProgress) {
            dismissKeyboard()
        }
    }

    LaunchedEffect(uiState.error, isTabActive) {
        val errMsg = uiState.error ?: return@LaunchedEffect
        if (isTabActive) {
            MobileTopPopupManager.error(errMsg)
            viewModel.clearError()
        }
    }

    // Derived data precomputed on background/ViewModel layer
    val hasAvailableCameras = uiState.hasAvailableCameras
    val totalFilteredCamerasCount = uiState.totalFilteredCamerasCount
    val groupTreeRows = uiState.groupTreeRows
    val pagedCameraItems = uiState.pagedCameraItems
    val currentPagedCameraItems by rememberUpdatedState(pagedCameraItems)

    val sheetTitle = if (isEn) "Filter camera groups" else "Lọc nhóm camera"

    // Theo dõi các camera đang thực sự hiển thị trong khung nhìn của LazyVerticalGrid:
    // - Chỉ tải ảnh snapshot cho những camera đang hiển thị trên màn hình.
    // - Ngay khi camera cuộn khuất (hoặc chuyển sang màn hình Live / rời tab), hủy ngay việc tải đang dở.
    LaunchedEffect(cameraGridState, isTabActive, isLiveScreenOpen) {
        if (!isTabActive || isLiveScreenOpen) {
            viewModel.cancelAllCardSnapshotFetches()
            return@LaunchedEffect
        }
        snapshotFlow {
            val items = currentPagedCameraItems
            if (items.isEmpty()) {
                emptyList()
            } else {
                cameraGridState.layoutInfo.visibleItemsInfo.mapNotNull { info ->
                    items.getOrNull(info.index)?.camera
                }
            }
        }
            .distinctUntilChanged { old, new ->
                old.size == new.size && old.indices.all { idx -> old[idx].id == new[idx].id }
            }
            .collect { visibleCameras ->
                viewModel.onVisibleCamerasChanged(visibleCameras)
            }
    }

    // Scroll camera grid to top on filter / search / quickFilter change (skip initial emission to preserve restored scroll position)
    var lastScrolledFilterKey by remember {
        mutableStateOf(
            Triple(uiState.selectedFilterNodeKey, uiState.searchQuery, uiState.quickFilter)
        )
    }
    LaunchedEffect(
        uiState.selectedFilterNodeKey,
        uiState.searchQuery,
        uiState.quickFilter
    ) {
        val nextKey = Triple(uiState.selectedFilterNodeKey, uiState.searchQuery, uiState.quickFilter)
        if (nextKey != lastScrolledFilterKey) {
            lastScrolledFilterKey = nextKey
            cameraGridState.scrollToItem(0)
        }
    }

    val bottomClearance = spacing.bottomNavHeight + spacing.space20

    // Khi màn hình Live đã trượt vào che kín 100% màn hình (sau 280ms), tạm ngưng place lưới camera bên dưới
    // để GPU không phải vẽ đè (overdraw) danh sách thẻ camera ở mỗi frame phát video 30/60fps.
    // Ngay ở Frame 0 khi bắt đầu vuốt xuống ẩn (isLiveOverlayRevealing = true) hoặc bấm Back (isLiveScreenOpen = false),
    // lưới camera được place lại tức thì (0ms, không cần measure lại) để nội dung bên dưới hiện rõ xuyên suốt lúc kéo.
    var isCoveredByLiveOverlay by remember { mutableStateOf(false) }
    LaunchedEffect(isLiveScreenOpen) {
        if (isLiveScreenOpen) {
            delay(LIVE_PAGE_ENTER_DURATION_MS.toLong() + 16L)
            isCoveredByLiveOverlay = true
        } else {
            isCoveredByLiveOverlay = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    if (!isCoveredByLiveOverlay || !isLiveScreenOpen || isLiveOverlayRevealing) {
                        placeable.placeRelative(0, 0)
                    }
                }
            }
    ) {
        // =========================================================================================
        // 1. MÀN HÌNH DANH SÁCH LƯỚI CAMERA BAN ĐẦU (Không phát live tự động)
        // =========================================================================================
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { dismissKeyboard() })
                }
        ) {
            MobileTopBar(
                title = stringResource(id = R.string.tab_monitor),
                rightAction = {
                    MobileTopActionButton(
                        icon = LucideIcons.ListFilter,
                        contentDescription = if (isEn) "Filter" else "Bộ lọc",
                        hasActiveDot = uiState.selectedFilterNodeKey != MonitorViewModel.FILTER_ALL,
                        onClick = {
                            val isImeOpen = ViewCompat.getRootWindowInsets(view)
                                ?.isVisible(WindowInsetsCompat.Type.ime()) == true
                            dismissKeyboard()
                            if (isImeOpen) {
                                uiScope.launch {
                                    delay(240L)
                                    viewModel.openGroupFilterSheet()
                                }
                            } else {
                                viewModel.openGroupFilterSheet()
                            }
                        }
                    )
                }
            )

            if (uiState.isLoading && !hasAvailableCameras) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = bottomClearance)
                ) {
                    CameraGridSkeleton(
                        rowCount = 3,
                        animate = isTabActive && !isLiveScreenOpen
                    )
                }
            } else if (!hasAvailableCameras) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = bottomClearance),
                    contentAlignment = Alignment.Center
                ) {
                    CommonEmptyState(text = if (isEn) "No cameras available" else "Không có camera nào")
                }
            } else {
                // Camera Panel (.mobile-camera-panel) chiếm toàn bộ chiều cao màn hình
                val controlBg = colors.surface
                val placeholderColor = colors.textPlaceholder
                val searchBarShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
                val searchKeyboardOptions = remember { KeyboardOptions(imeAction = ImeAction.Search) }
                val searchKeyboardActions = remember(dismissKeyboard) {
                    KeyboardActions(
                        onSearch = { dismissKeyboard() },
                        onDone = { dismissKeyboard() }
                    )
                }
                val bodySmallStyle = MaterialTheme.typography.bodySmall
                val searchTextStyle = remember(bodySmallStyle, colors.textStrong) {
                    bodySmallStyle.copy(color = colors.textStrong)
                }
                val searchCursorBrush = remember(colors.accent) { SolidColor(colors.accent) }
                val searchClearBgColor = remember(colors.textMuted) { colors.textMuted.copy(alpha = 0.2f) }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    // .camera-filter-header: Bên trái hiển thị đường dẫn nhóm ("Tất cả camera" hoặc "Nhóm - VMS"),
                    // bên phải là nút icon tìm kiếm thu gọn; khi bấm vào sẽ trượt rộng ra toàn chiều ngang.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = spacing.space10,
                                end = spacing.space10,
                                top = spacing.space4,
                                bottom = spacing.space4
                            )
                            .height(spacing.buttonHeightSmall)
                    ) {
                        val expandProgressState = animateFloatAsState(
                            targetValue = if (isSearchExpanded) 1f else 0f,
                            animationSpec = tween(
                                durationMillis = 280,
                                easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                            ),
                            label = "cameraSearchExpandProgress"
                        )
                        val showPathRow by remember(expandProgressState) {
                            derivedStateOf { expandProgressState.value < 0.535f }
                        }
                        val showSearchInput by remember(expandProgressState) {
                            derivedStateOf { expandProgressState.value > 0.08f }
                        }
                        val collapsedWidth = spacing.buttonHeightSmall
                        val searchHorizontalPad =
                            (spacing.buttonHeightSmall - spacing.iconSmall) / 2

                        if (showPathRow) {
                            val isAllCameras =
                                uiState.selectedFilterNodeKey == MonitorViewModel.FILTER_ALL ||
                                    (uiState.selectedFilterGroupName.isBlank() && uiState.selectedFilterVmsName.isBlank())
                            val basePathText = when {
                                isAllCameras -> if (isEn) "All cameras" else "Tất cả camera"
                                uiState.selectedFilterGroupName.isBlank() -> uiState.selectedFilterVmsName
                                uiState.selectedFilterVmsName.isNotBlank() ->
                                    "${uiState.selectedFilterGroupName} - ${uiState.selectedFilterVmsName}"
                                else -> uiState.selectedFilterGroupName
                            }
                            Row(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .fillMaxHeight()
                                    .padding(
                                        start = spacing.space2,
                                        end = collapsedWidth + spacing.space8
                                    )
                                    .graphicsLayer {
                                        val progress = expandProgressState.value
                                        alpha = (1f - progress * 1.85f).coerceIn(0f, 1f)
                                        translationX = -progress * 16.dp.toPx()
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = LucideIcons.FolderOpen,
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                    modifier = Modifier.size(spacing.iconSmall)
                                )
                                Spacer(modifier = Modifier.width(spacing.space6))
                                Text(
                                    text = basePathText,
                                    color = colors.textMuted,
                                    style = bodySmallStyle,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(modifier = Modifier.width(spacing.space4))
                                Text(
                                    text = "(${totalFilteredCamerasCount})",
                                    color = colors.textMuted,
                                    style = bodySmallStyle,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .layout { measurable, constraints ->
                                    val collapsedPx = collapsedWidth.roundToPx()
                                    val maxW = constraints.maxWidth
                                    val targetW = (collapsedPx + (maxW - collapsedPx) * expandProgressState.value)
                                        .toInt()
                                        .coerceIn(collapsedPx.coerceAtMost(maxW), maxW)
                                    val placeable = measurable.measure(
                                        constraints.copy(minWidth = targetW, maxWidth = targetW)
                                    )
                                    layout(placeable.width, placeable.height) {
                                        placeable.placeRelative(0, 0)
                                    }
                                }
                                .fillMaxHeight()
                                .clip(searchBarShape)
                                .drawBehind {
                                    val a = expandProgressState.value
                                    if (a > 0.001f) {
                                        drawRect(color = controlBg, alpha = a)
                                    }
                                }
                                .then(
                                    if (!isSearchExpanded) {
                                        Modifier.clickable {
                                            isSearchExpanded = true
                                        }
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(horizontal = searchHorizontalPad),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = LucideIcons.Search,
                                contentDescription = if (isEn) "Search camera" else "Tìm camera",
                                tint = if (colors.isDark) colors.accent else colors.textMuted,
                                modifier = Modifier.size(spacing.iconSmall)
                            )
                            if (showSearchInput) {
                                Spacer(modifier = Modifier.width(spacing.space6))
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer {
                                            alpha = ((expandProgressState.value - 0.15f) / 0.85f).coerceIn(0f, 1f)
                                        },
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (uiState.searchQuery.isEmpty()) {
                                        Text(
                                            text = if (isEn) "Search camera..." else "Tìm camera...",
                                            color = placeholderColor,
                                            style = bodySmallStyle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = uiState.searchQuery,
                                        onValueChange = { viewModel.setSearchQuery(it) },
                                        singleLine = true,
                                        keyboardOptions = searchKeyboardOptions,
                                        keyboardActions = searchKeyboardActions,
                                        textStyle = searchTextStyle,
                                        cursorBrush = searchCursorBrush,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(searchFocusRequester)
                                    )
                                }
                                Spacer(modifier = Modifier.width(spacing.space2))
                                Box(
                                    modifier = Modifier
                                        .size(spacing.buttonHeightSmall)
                                        .graphicsLayer {
                                            alpha = ((expandProgressState.value - 0.15f) / 0.85f).coerceIn(0f, 1f)
                                        }
                                        .clip(CircleShape)
                                        .clickable {
                                            if (uiState.searchQuery.isNotEmpty()) {
                                                viewModel.setSearchQuery("")
                                                searchFocusRequester.requestFocus()
                                                keyboardController?.show()
                                            } else {
                                                dismissKeyboard()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(spacing.badgeMinSize)
                                            .clip(CircleShape)
                                            .background(searchClearBgColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = LucideIcons.X,
                                            contentDescription = if (isEn) "Clear or close search" else "Xóa hoặc đóng tìm kiếm",
                                            tint = colors.textMuted,
                                            modifier = Modifier.size(spacing.iconTiny)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CameraQuickFilterRow(
                        selectedFilter = uiState.quickFilter,
                        favoriteCount = uiState.favoriteCamerasCount,
                        offlineCount = uiState.offlineCamerasCount,
                        isEn = isEn,
                        onSelectFilter = { filter ->
                            dismissKeyboard()
                            viewModel.setQuickFilter(filter)
                        }
                    )

                    // .mobile-camera-list-scroll -> Lưới camera 2 cột
                    if (pagedCameraItems.isEmpty()) {
                        val emptyText = when {
                            uiState.searchQuery.isNotBlank() ->
                                if (isEn) "No matching cameras found" else "Không tìm thấy camera phù hợp"
                            uiState.quickFilter == CameraQuickFilter.FAVORITES ->
                                if (isEn) "No favorite cameras pinned yet" else "Chưa ghim camera yêu thích nào"
                            uiState.quickFilter == CameraQuickFilter.OFFLINE ->
                                if (isEn) "All cameras are online" else "Tất cả camera đang hoạt động ổn định"
                            else ->
                                if (isEn) "No matching cameras found" else "Không tìm thấy camera phù hợp"
                        }
                        val emptyActionLabel = when {
                            uiState.searchQuery.isNotBlank() ->
                                if (isEn) "Clear search" else "Xóa tìm kiếm"
                            uiState.quickFilter != CameraQuickFilter.ALL ->
                                if (isEn) "Show all cameras" else "Xem tất cả camera"
                            else -> null
                        }
                        val emptyAction: (() -> Unit)? = when {
                            uiState.searchQuery.isNotBlank() -> {
                                { viewModel.setSearchQuery("") }
                            }
                            uiState.quickFilter != CameraQuickFilter.ALL -> {
                                { viewModel.setQuickFilter(CameraQuickFilter.ALL) }
                            }
                            else -> null
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(spacing.space16)
                                .padding(bottom = bottomClearance),
                            contentAlignment = Alignment.Center
                        ) {
                            CommonEmptyState(
                                text = emptyText,
                                actionLabel = emptyActionLabel,
                                onAction = emptyAction
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            state = cameraGridState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(
                                start = spacing.space10,
                                end = spacing.space10,
                                top = spacing.space6,
                                bottom = bottomClearance
                            ),
                            horizontalArrangement = Arrangement.spacedBy(spacing.space8),
                            verticalArrangement = Arrangement.spacedBy(spacing.space8)
                        ) {
                            items(
                                items = pagedCameraItems,
                                key = { it.key },
                                contentType = { "camera_card" }
                            ) { item ->
                                val hasSnapKey = uiState.cameraSnapshots.containsKey(item.camera.id)
                                val snapUrl = uiState.cameraSnapshots[item.camera.id]
                                val isFav = item.camera.id in uiState.favoriteCameraIds
                                val isOff = item.camera.id in uiState.offlineCameraIds

                                MobileCameraSnapshotCard(
                                    camera = item.camera,
                                    isTabActive = isTabActive && !isLiveScreenOpen,
                                    hasSnapKey = hasSnapKey,
                                    snapshotUrl = snapUrl,
                                    isFavorite = isFav,
                                    isOffline = isOff,
                                    onToggleFavorite = onToggleFavorite,
                                    onSnapshotError = onCardSnapshotError,
                                    onClick = onCardClick
                                )
                            }
                        }
                    }
                }
            }
        }

        // Group Filter Bottom Sheet (.mobile-group-sheet-overlay)
        if (uiState.showGroupFilterSheet && !isLiveScreenOpen) {
            MobileGroupFilterBottomSheet(
                title = sheetTitle,
                rows = groupTreeRows,
                selectedFilterNodeKey = uiState.selectedFilterNodeKey,
                onDismiss = { viewModel.closeGroupFilterSheet() },
                onToggleExpand = { viewModel.toggleNodeExpansion(it) },
                onRowClick = { viewModel.handleGroupRowClick(it) }
            )
        }
    }
}

/**
 * Lớp phủ toàn màn hình cho trang Xem trực tiếp 1x1 (đặt ở zIndex(30f) trong MainScreen,
 * phía trên thanh điều hướng dưới cùng giống hệt màn hình Cấu hình thông báo).
 * Nhờ đó khi trượt vào hoặc bấm Back trượt ra, toàn bộ chiều cao từ đỉnh xuống đáy màn hình
 * (bao gồm phần đè lên menu bottom) cùng di chuyển mượt mà.
 */
@Composable
fun MonitorLiveCameraOverlay(
    viewModel: MonitorViewModel,
    isTabActive: Boolean,
    modifier: Modifier = Modifier,
    onFullscreenChange: (Boolean) -> Unit = {},
    onLiveScreenOpenChange: (Boolean) -> Unit = {},
    onSheetRevealingChange: (Boolean) -> Unit = {},
    onEventClick: (Int) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val activePlaybackVideo = viewModel.activePlaybackVideo ?: uiState.selectedPlaybackVideo
    val isPlaybackPlaying = if (viewModel.activePlaybackVideo != null) {
        viewModel.activePlaybackPlaying
    } else {
        uiState.isPlaybackPlaying
    }
    val activePlaybackInitialSeekMs = if (viewModel.activePlaybackVideo != null) {
        viewModel.activePlaybackInitialSeekMs
    } else {
        uiState.playbackInitialSeekMs
    }
    val activity = LocalContext.current as? Activity

    // fullscreenIndex != null: 1x1 single-camera landscape fullscreen
    var fullscreenIndex by remember { mutableStateOf<Int?>(null) }

    val activeLiveCamera = uiState.selectedCameras.getOrNull(0)
    val isLiveScreenOpen = activeLiveCamera != null

    // Giữ lại thông tin camera cuối cùng trong lúc hiệu ứng trượt đóng từ trên xuống dưới đang chạy
    var displayedLiveCamera by remember { mutableStateOf<SelectedCamera?>(activeLiveCamera) }
    var skipExitAnimation by remember { mutableStateOf(false) }
    var isSlideAnimating by remember { mutableStateOf(false) }
    var animatedForCamId by remember { mutableStateOf(activeLiveCamera?.camera?.id) }
    // Trượt mở/đóng từ dưới lên trên trực tiếp trên GPU RenderThread (khớp 100% với EventDetailScreen)
    val slideFraction = remember { Animatable(if (isLiveScreenOpen) 0f else 1f) }

    LaunchedEffect(activeLiveCamera) {
        if (activeLiveCamera != null) {
            displayedLiveCamera = activeLiveCamera
        }
    }

    LaunchedEffect(isLiveScreenOpen, activeLiveCamera?.camera?.id) {
        val targetCam = activeLiveCamera
        if (targetCam != null) {
            skipExitAnimation = false
            displayedLiveCamera = targetCam
            if (animatedForCamId != targetCam.camera.id) {
                animatedForCamId = targetCam.camera.id
                slideFraction.snapTo(1f)
            }
            if (slideFraction.value > 0f) {
                isSlideAnimating = true
                try {
                    slideFraction.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(
                            durationMillis = LIVE_PAGE_ENTER_DURATION_MS,
                            easing = LivePageEnterEasing
                        )
                    )
                } finally {
                    isSlideAnimating = false
                }
            }
        } else if (displayedLiveCamera != null) {
            animatedForCamId = null
            if (skipExitAnimation) {
                slideFraction.snapTo(1f)
                isSlideAnimating = false
            } else {
                isSlideAnimating = true
                try {
                    slideFraction.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = LIVE_PAGE_EXIT_DURATION_MS,
                            easing = LivePageExitEasing
                        )
                    )
                } finally {
                    isSlideAnimating = false
                }
            }
            if (uiState.selectedCameras.getOrNull(0) == null) {
                displayedLiveCamera = null
            }
        }
    }

    val canUseDetailFullscreen = uiState.cameraStageMode != CameraDetailTab.PLAYBACK ||
        activePlaybackVideo != null
    val isSingleFullscreen =
        fullscreenIndex == 0 && isLiveScreenOpen && canUseDetailFullscreen

    LaunchedEffect(isTabActive, canUseDetailFullscreen) {
        if ((!isTabActive || !canUseDetailFullscreen) && fullscreenIndex != null) {
            restoreSystemOrientationAndBars(activity)
            fullscreenIndex = null
        }
    }

    LaunchedEffect(isLiveScreenOpen) {
        onLiveScreenOpenChange(isLiveScreenOpen)
    }

    LaunchedEffect(isLiveScreenOpen, isSingleFullscreen) {
        if (!isLiveScreenOpen && fullscreenIndex != null) {
            restoreSystemOrientationAndBars(activity)
            fullscreenIndex = null
        }
        onFullscreenChange(isSingleFullscreen)
    }

    val handleCameraDetailBack: () -> Unit = {
        when {
            isSingleFullscreen -> {
                restoreSystemOrientationAndBars(activity)
                fullscreenIndex = null
            }
            uiState.cameraDetailTab != CameraDetailTab.LIVE -> {
                viewModel.selectCameraDetailTab(CameraDetailTab.LIVE)
            }
            else -> {
                skipExitAnimation = false
                viewModel.closeLiveCamera()
            }
        }
    }

    val handleSwipeDismissed: () -> Unit = {
        skipExitAnimation = true
        if (isSingleFullscreen) {
            restoreSystemOrientationAndBars(activity)
            fullscreenIndex = null
        }
        viewModel.closeLiveCamera()
    }

    if (isSingleFullscreen) {
        LandscapeFullscreenHandler(
            activity = activity,
            onExit = {
                restoreSystemOrientationAndBars(activity)
                fullscreenIndex = null
            }
        )
    } else if (isLiveScreenOpen && isTabActive) {
        BackHandler(onBack = handleCameraDetailBack)
    }

    val currentCam = activeLiveCamera ?: displayedLiveCamera
    if (currentCam != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = slideFraction.value * size.height
                }
        ) {
            MobileLiveCameraScreen(
                uiState = uiState,
                activePlaybackVideo = activePlaybackVideo,
                isPlaybackPlaying = isPlaybackPlaying,
                activePlaybackInitialSeekMs = activePlaybackInitialSeekMs,
                liveCursorMsProvider = { viewModel.livePlaybackCursorMs },
                liveRecordingEndMsProvider = { viewModel.livePlaybackRecordingEndMs },
                selectedCamera = currentCam,
                isFavorite = currentCam.camera.id in uiState.favoriteCameraIds,
                onToggleFavorite = { viewModel.toggleFavoriteCamera(currentCam.camera.id) },
                isTabActive = isTabActive && isLiveScreenOpen,
                isFullscreen = isSingleFullscreen,
                isSliding = isSlideAnimating,
                isClosing = !isLiveScreenOpen,
                onBackClick = handleCameraDetailBack,
                onSwipeDismissed = handleSwipeDismissed,
                onSheetRevealingChange = onSheetRevealingChange,
                onToggleFullscreen = {
                    if (isSingleFullscreen) {
                        restoreSystemOrientationAndBars(activity)
                        fullscreenIndex = null
                    } else {
                        fullscreenIndex = 0
                    }
                },
                onRetryClick = { viewModel.retryCameraStream(0) },
                onSuccess = { viewModel.resetRetryCount(0) },
                onSnapshotError = { viewModel.onSnapshotLoadError(0) },
                onReloadClick = { viewModel.reloadLiveCamera() },
                onSwitchChannel = { channel -> viewModel.switchLiveChannel(channel) },
                onSelectDetailTab = { tab -> viewModel.selectCameraDetailTab(tab) },
                onSetPlaybackPlaying = { isPlaying -> viewModel.setPlaybackPlaying(isPlaying) },
                onSelectPlaybackDate = { dayMs -> viewModel.selectPlaybackDate(dayMs) },
                onStepPlaybackDate = { delta -> viewModel.stepPlaybackDate(delta) },
                onSeekPlaybackToTime = { targetMs -> viewModel.seekPlaybackToTime(targetMs) },
                onSelectPlaybackClip = { clip -> viewModel.selectPlaybackClip(clip) },
                onJumpPlaybackBy = { deltaMs -> viewModel.jumpPlaybackBy(deltaMs) },
                onCyclePlaybackSpeed = { viewModel.cyclePlaybackSpeed() },
                onTogglePlaybackMute = { viewModel.togglePlaybackMute() },
                onStartPlaybackRecording = { viewModel.startPlaybackRecording() },
                onStopPlaybackRecording = { viewModel.stopAndExportPlaybackRecording() },
                onCancelPlaybackRecording = { viewModel.cancelPlaybackRecording(silent = false) },
                onLoadOlderPlaybackClipsInDay = { viewModel.loadOlderClipsForSelectedDay() },
                onPlaybackTimeUpdate = { posMs -> viewModel.onPlaybackTimeUpdate(posMs) },
                onPlaybackClipEnded = { viewModel.onPlaybackClipEnded() },
                onApplyEventFilters = { filter, aiType -> viewModel.applyCameraEventFilters(filter, aiType) },
                onResetEventFilters = { viewModel.resetCameraEventFilters() },
                onRefreshEvents = { viewModel.refreshCameraEvents() },
                onLoadMoreEvents = { viewModel.loadMoreCameraEvents() },
                onEventItemClick = { event ->
                    viewModel.cacheClickedCameraEvent(event)
                    onEventClick(event.id)
                }
            )
        }
    }
}

private const val CAMERA_EVENT_LOAD_MORE_THRESHOLD = 5
private const val CAMERA_EVENT_AUTO_FILL_MAX = 12

private val OrderedCameraDetailTabs = listOf(
    CameraDetailTab.LIVE,
    CameraDetailTab.PLAYBACK,
    CameraDetailTab.EVENTS
)

private const val DETAIL_TAB_SWITCH_DURATION_MS = 250
private val DetailTabSwitchEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val DetailTabSwitchAnimSpec = tween<Float>(durationMillis = DETAIL_TAB_SWITCH_DURATION_MS, easing = DetailTabSwitchEasing)

private val DetailSwipeEdgeBuffer = 20.dp
private val DetailSwipeBottomNavExclusion = 96.dp
private val DetailSwipeDirectionLockThreshold = 8.dp
private val DetailSwipeMinFlickDistance = 26.dp
private val DetailSwipeSeekbarZoneHeight = 76.dp
private const val DETAIL_SWIPE_MIN_FLICK_VELOCITY_DP_PER_MS = 0.25f
private const val DETAIL_SWIPE_HORIZONTAL_DOMINANCE = 1.2f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MobileLiveCameraScreen(
    uiState: MonitorUiState,
    activePlaybackVideo: VideoModel?,
    isPlaybackPlaying: Boolean,
    activePlaybackInitialSeekMs: Long,
    liveCursorMsProvider: () -> Long,
    liveRecordingEndMsProvider: () -> Long,
    selectedCamera: SelectedCamera,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    isTabActive: Boolean,
    isFullscreen: Boolean,
    isSliding: Boolean = false,
    isClosing: Boolean = false,
    onBackClick: () -> Unit,
    onSwipeDismissed: () -> Unit = onBackClick,
    onSheetRevealingChange: (Boolean) -> Unit = {},
    onToggleFullscreen: () -> Unit,
    onRetryClick: () -> Unit,
    onSuccess: () -> Unit,
    onSnapshotError: () -> Unit,
    onReloadClick: () -> Unit,
    onSwitchChannel: (Int) -> Unit,
    onSelectDetailTab: (CameraDetailTab) -> Unit,
    onSetPlaybackPlaying: (Boolean) -> Unit,
    onSelectPlaybackDate: (Long) -> Unit,
    onStepPlaybackDate: (Int) -> Unit,
    onSeekPlaybackToTime: (Long) -> Unit,
    onSelectPlaybackClip: (PlaybackClipInterval) -> Unit,
    onJumpPlaybackBy: (Long) -> Unit,
    onCyclePlaybackSpeed: () -> Unit,
    onTogglePlaybackMute: () -> Unit,
    onStartPlaybackRecording: () -> Unit,
    onStopPlaybackRecording: () -> Unit,
    onCancelPlaybackRecording: () -> Unit,
    onLoadOlderPlaybackClipsInDay: () -> Unit,
    onPlaybackTimeUpdate: (Long) -> Unit,
    onPlaybackClipEnded: () -> Unit,
    onApplyEventFilters: (TimeFilter, String?) -> Unit,
    onResetEventFilters: () -> Unit,
    onRefreshEvents: () -> Unit,
    onLoadMoreEvents: () -> Unit,
    onEventItemClick: (EventData) -> Unit
) {
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val permissionState by UserPermissionManager.permissionState.collectAsStateWithLifecycle()

    val visibleDetailTabs = remember(permissionState.canAccessPlayback, permissionState.canAccessEvents) {
        buildList {
            add(CameraDetailTab.LIVE)
            if (permissionState.canAccessPlayback) add(CameraDetailTab.PLAYBACK)
            if (permissionState.canAccessEvents) add(CameraDetailTab.EVENTS)
        }
    }
    val visibleDetailTabsState by rememberUpdatedState(visibleDetailTabs)

    LaunchedEffect(visibleDetailTabs, uiState.cameraDetailTab) {
        if (uiState.cameraDetailTab !in visibleDetailTabs) {
            onSelectDetailTab(CameraDetailTab.LIVE)
        }
    }

    val liveInfoScrollState = rememberScrollState()
    val playbackListState = rememberLazyListState()
    val eventListState = rememberLazyListState()
    val playbackTopSizes = remember { createTopItemSizeCache() }
    val eventTopSizes = remember { createTopItemSizeCache() }
    TrackTopItemSizesEffect(playbackListState, playbackTopSizes)
    TrackTopItemSizesEffect(eventListState, eventTopSizes)

    // Drag-down-to-dismiss giống hệt màn hình Chi tiết sự kiện (EventDetailScreen)
    val sheetOffsetY = remember(selectedCamera.camera.id) { Animatable(0f) }
    var activeDragOffsetY by remember(selectedCamera.camera.id) { mutableFloatStateOf(0f) }
    var isDraggingSheet by remember(selectedCamera.camera.id) { mutableStateOf(false) }
    var isDismissing by remember(selectedCamera.camera.id) { mutableStateOf(false) }
    LaunchedEffect(selectedCamera.camera.id, isClosing) {
        if (!isClosing && (isDismissing || isDraggingSheet || activeDragOffsetY > 0f || sheetOffsetY.value > 0f)) {
            isDismissing = false
            isDraggingSheet = false
            activeDragOffsetY = 0f
            sheetOffsetY.snapTo(0f)
        }
    }
    val dismissTravelPx = remember(density) { with(density) { LiveSheetDismissTravelDistance.toPx() } }
    val preConsumeVerticalSlopPx = remember(density) { with(density) { LiveSheetPreConsumeVerticalSlop.toPx() } }
    val verticalLockSlopPx = remember(density) { with(density) { LiveSheetVerticalLockSlop.toPx() } }
    val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
    val statusBarTopPxState by rememberUpdatedState(statusBarTopPx)
    val currentOnSwipeDismissed by rememberUpdatedState(onSwipeDismissed)
    val currentOnSheetRevealingChange by rememberUpdatedState(onSheetRevealingChange)
    val isClosingState by rememberUpdatedState(isClosing || isDismissing)
    val isSheetDragged by remember(selectedCamera.camera.id, sheetOffsetY) {
        derivedStateOf {
            val effective = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
            effective > LIVE_SHEET_DRAGGED_THRESHOLD_PX
        }
    }
    LaunchedEffect(isSheetDragged, isDismissing) {
        currentOnSheetRevealingChange(isSheetDragged || isDismissing)
    }
    DisposableEffect(Unit) {
        onDispose { currentOnSheetRevealingChange(false) }
    }
    val sheetShape = if (!isFullscreen && isSheetDragged) {
        RoundedCornerShape(topStart = spacing.radiusLarge, topEnd = spacing.radiusLarge)
    } else {
        RectangleShape
    }

    fun triggerSmoothDismiss(startOffsetY: Float) {
        if (isDismissing) return
        isDismissing = true
        scope.launch {
            sheetOffsetY.snapTo(startOffsetY)
            isDraggingSheet = false
            activeDragOffsetY = 0f
            sheetOffsetY.animateTo(
                targetValue = dismissTravelPx,
                animationSpec = tween(durationMillis = 300, easing = LivePageExitEasing)
            )
            currentOnSwipeDismissed()
        }
    }

    val effectiveClosing = isClosing || isDismissing

    var showEventFilterSheet by remember { mutableStateOf(false) }

    val bottomClearance = spacing.bottomNavHeight + spacing.space28

    // Keep-Alive + Simultaneous Edge-to-Edge Slide Transition cho 3 tab chi tiết camera (Trực tiếp / Xem lại / Sự kiện)
    var mountedDetailTabs by remember(selectedCamera.camera.id) { mutableStateOf(setOf(uiState.cameraDetailTab)) }
    var activeDetailTab by remember(selectedCamera.camera.id) { mutableStateOf(uiState.cameraDetailTab) }
    var outgoingDetailTab by remember(selectedCamera.camera.id) { mutableStateOf<CameraDetailTab?>(null) }
    var detailPartnerSide by remember(selectedCamera.camera.id) { mutableIntStateOf(1) }
    var isDraggingDetailTab by remember(selectedCamera.camera.id) { mutableStateOf(false) }
    var detailDragOffsetFraction by remember(selectedCamera.camera.id) { mutableFloatStateOf(0f) }
    val detailActiveOffsetFraction = remember(selectedCamera.camera.id) { Animatable(0f) }

    LaunchedEffect(selectedCamera.camera.id, uiState.cameraDetailTab, visibleDetailTabs) {
        val targetTab = uiState.cameraDetailTab
        if (targetTab !in mountedDetailTabs) {
            mountedDetailTabs = mountedDetailTabs + targetTab
        }
        if (targetTab != activeDetailTab) {
            val fromIdx = OrderedCameraDetailTabs.indexOf(activeDetailTab)
            val toIdx = OrderedCameraDetailTabs.indexOf(targetTab)
            val dir = if (toIdx >= fromIdx) 1 else -1
            outgoingDetailTab = activeDetailTab
            activeDetailTab = targetTab
            detailPartnerSide = -dir
            isDraggingDetailTab = false
            detailActiveOffsetFraction.snapTo(dir.toFloat())
            detailActiveOffsetFraction.animateTo(targetValue = 0f, animationSpec = DetailTabSwitchAnimSpec)
            if (!isDraggingDetailTab) {
                outgoingDetailTab = null
            }
        }

        // Pre-mount & pre-measure toàn bộ 3 tab chi tiết camera khi màn hình nghỉ để vuốt ngang qua lại đạt 0ms measure hitch
        val currIdx = visibleDetailTabs.indexOf(targetTab)
        if (currIdx != -1) {
            val neighbors = buildSet {
                visibleDetailTabs.getOrNull(currIdx - 1)?.let { add(it) }
                visibleDetailTabs.getOrNull(currIdx + 1)?.let { add(it) }
            }
            if (!mountedDetailTabs.containsAll(neighbors)) {
                delay(100L)
                mountedDetailTabs = mountedDetailTabs + neighbors
            }
        }
        if (!mountedDetailTabs.containsAll(visibleDetailTabs)) {
            delay(140L)
            mountedDetailTabs = mountedDetailTabs + visibleDetailTabs
        }
    }

    var isStageZoomed by remember(selectedCamera.camera.id, uiState.cameraStageMode, isFullscreen) {
        mutableStateOf(false)
    }
    val isStageZoomedState by rememberUpdatedState(isStageZoomed)
    val playbackHorizontalExclusionRects = remember(selectedCamera.camera.id) { HashMap<String, Rect>() }
    val detailBoxOriginHolder = remember(selectedCamera.camera.id) { arrayOf(Offset.Zero) }
    val onPlaybackHorizontalExclusionChanged: (String, Rect?) -> Unit = remember(playbackHorizontalExclusionRects) {
        { key, rect ->
            if (rect == null) playbackHorizontalExclusionRects.remove(key)
            else playbackHorizontalExclusionRects[key] = rect
        }
    }

    val currentDetailTabState by rememberUpdatedState(uiState.cameraDetailTab)
    val isPlaybackStageState by rememberUpdatedState(uiState.cameraStageMode == CameraDetailTab.PLAYBACK)
    val isFullscreenState by rememberUpdatedState(isFullscreen)
    val isFilterSheetOpenState by rememberUpdatedState(showEventFilterSheet)
    val hasActivePlaybackVideoState by rememberUpdatedState(activePlaybackVideo != null)
    val isPlaybackPlayingState by rememberUpdatedState(isPlaybackPlaying)
    val currentOnSelectDetailTab by rememberUpdatedState(onSelectDetailTab)
    val currentOnSetPlaybackPlaying by rememberUpdatedState(onSetPlaybackPlaying)
    val topBarHeightDp = spacing.topBarHeight

    val onBottomDetailTabClick: (CameraDetailTab) -> Unit = remember(scope, selectedCamera.camera.id) {
        { targetTab: CameraDetailTab ->
            if (targetTab != activeDetailTab) {
                if (targetTab == CameraDetailTab.LIVE && isPlaybackPlayingState) {
                    currentOnSetPlaybackPlaying(false)
                }
                val fromIdx = OrderedCameraDetailTabs.indexOf(activeDetailTab)
                val toIdx = OrderedCameraDetailTabs.indexOf(targetTab)
                val dir = if (toIdx >= fromIdx) 1 else -1
                if (targetTab !in mountedDetailTabs) {
                    mountedDetailTabs = mountedDetailTabs + targetTab
                }
                outgoingDetailTab = activeDetailTab
                activeDetailTab = targetTab
                detailPartnerSide = -dir
                isDraggingDetailTab = false
                if (activeDetailTab != currentDetailTabState) {
                    currentOnSelectDetailTab(activeDetailTab)
                }
                scope.launch {
                    detailActiveOffsetFraction.snapTo(dir.toFloat())
                    detailActiveOffsetFraction.animateTo(targetValue = 0f, animationSpec = DetailTabSwitchAnimSpec)
                    if (!isDraggingDetailTab) {
                        outgoingDetailTab = null
                        if (activeDetailTab != currentDetailTabState) {
                            currentOnSelectDetailTab(activeDetailTab)
                        }
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                val effectiveOffsetY = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                if (!isFullscreen && (effectiveOffsetY > 0f || isDismissing)) {
                    val dragProgress = (effectiveOffsetY / dismissTravelPx).coerceIn(0f, 1f)
                    drawRect(Color.Black, alpha = LIVE_SHEET_SCRIM_MAX_ALPHA * (1f - dragProgress))
                }
            }
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                detailBoxOriginHolder[0] = coords.positionInWindow()
            }
            .graphicsLayer {
                val effectiveOffsetY = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                translationY = if (isFullscreen) 0f else effectiveOffsetY
            }
            .clip(sheetShape)
            .background(if (isFullscreen) colors.mediaBg else MaterialTheme.colorScheme.background)
            .pointerInput(selectedCamera.camera.id) {
                val edgeBufferPx = DetailSwipeEdgeBuffer.toPx()
                val bottomNavExclusionPx = DetailSwipeBottomNavExclusion.toPx()
                val lockThresholdPx = DetailSwipeDirectionLockThreshold.toPx()
                val minFlickDistPx = DetailSwipeMinFlickDistance.toPx()
                val topBarHeightPx = topBarHeightDp.toPx()
                val seekbarZoneHeightPx = DetailSwipeSeekbarZoneHeight.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val widthPx = size.width.toFloat()
                    val heightPx = size.height.toFloat()
                    val startX = down.position.x
                    val startY = down.position.y

                    val originInWindow = detailBoxOriginHolder[0]
                    val downInWindow = Offset(originInWindow.x + startX, originInWindow.y + startY)
                    val isTouchInTimelineControl = activeDetailTab == CameraDetailTab.PLAYBACK &&
                        playbackHorizontalExclusionRects.values.any { it.contains(downInWindow) }

                    val topHeaderBottomY = statusBarTopPxState + topBarHeightPx
                    val playerStageBottomY = topHeaderBottomY + (widthPx / LIVE_STAGE_ASPECT_RATIO)
                    val isTouchInPlaybackSeekbar =
                        isPlaybackStageState &&
                            hasActivePlaybackVideoState &&
                            startY >= (playerStageBottomY - seekbarZoneHeightPx) &&
                            startY <= playerStageBottomY
                    val isTouchInZoomedStage =
                        isStageZoomedState &&
                            startY >= topHeaderBottomY &&
                            startY <= playerStageBottomY

                    if (isFullscreenState ||
                        isFilterSheetOpenState ||
                        isClosingState ||
                        isTouchInTimelineControl ||
                        isTouchInPlaybackSeekbar ||
                        isTouchInZoomedStage
                    ) {
                        return@awaitEachGesture
                    }

                    val isInsideBottomNav = startY > heightPx - bottomNavExclusionPx
                    val isInsideEdgeBuffer = startX < edgeBufferPx || startX > widthPx - edgeBufferPx
                    val canSwipeHorizontal = !isInsideEdgeBuffer && !isInsideBottomNav && visibleDetailTabsState.size > 1
                    val isInsidePinnedTop = startY <= playerStageBottomY
                    val isLiveBodyAtTop = activeDetailTab == CameraDetailTab.LIVE &&
                        liveInfoScrollState.value == 0 &&
                        startY > playerStageBottomY &&
                        !isInsideBottomNav
                    var canSwipeDismiss = isInsidePinnedTop || isLiveBodyAtTop

                    if (!canSwipeHorizontal && !canSwipeDismiss) {
                        return@awaitEachGesture
                    }

                    val startTime = down.uptimeMillis
                    val startUptimeMs = SystemClock.uptimeMillis()
                    var endTime = startTime
                    var gestureDirection = 0 // 0 = undecided, 1 = horizontal tab, 2 = vertical child scroll, 3 = vertical dismiss
                    var didRevealForCurrentGesture = false
                    var lastX = startX
                    var lastY = startY
                    var dragAnchorX = startX
                    var recentX = startX
                    var recentTime = startTime
                    var prevRecentX = startX
                    var prevRecentTime = startTime

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.changes.count { it.pressed } > 1) {
                            if (isDraggingDetailTab) {
                                val startFrom = detailDragOffsetFraction
                                isDraggingDetailTab = false
                                scope.launch {
                                    detailActiveOffsetFraction.snapTo(startFrom)
                                    detailActiveOffsetFraction.animateTo(0f, DetailTabSwitchAnimSpec)
                                    if (!isDraggingDetailTab) {
                                        outgoingDetailTab = null
                                    }
                                }
                            }
                            val currentOffset = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                            if (currentOffset > 0f || isDraggingSheet) {
                                scope.launch {
                                    sheetOffsetY.snapTo(currentOffset)
                                    isDraggingSheet = false
                                    activeDragOffsetY = 0f
                                    sheetOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                    if (!isDismissing && !isDraggingSheet && sheetOffsetY.value <= LIVE_SHEET_DRAGGED_THRESHOLD_PX) {
                                        currentOnSheetRevealingChange(false)
                                    }
                                }
                            } else if (didRevealForCurrentGesture && !isDismissing) {
                                currentOnSheetRevealingChange(false)
                            }
                            didRevealForCurrentGesture = false
                            gestureDirection = 2
                            break
                        }
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        endTime = change.uptimeMillis

                        if (change.changedToUpIgnoreConsumed()) {
                            lastX = change.position.x
                            lastY = change.position.y
                            if (gestureDirection == 1 || gestureDirection == 3) {
                                change.consume()
                            }
                            break
                        }

                        if (!change.pressed) break

                        if (endTime - recentTime >= 40L) {
                            prevRecentX = recentX
                            prevRecentTime = recentTime
                            recentX = lastX
                            recentTime = endTime
                        }

                        lastX = change.position.x
                        lastY = change.position.y
                        val dx = lastX - startX
                        val dy = lastY - startY
                        val absX = abs(dx)
                        val absY = abs(dy)

                        // Nếu người dùng kéo ngón tay đi lên (cuộn xuống trang), hủy quyền kéo đóng để danh sách bên dưới cuộn bình thường
                        if (gestureDirection == 0 && dy < -preConsumeVerticalSlopPx) {
                            canSwipeDismiss = false
                        }

                        if (gestureDirection == 0) {
                            if (canSwipeHorizontal && absX >= lockThresholdPx && absX > absY * DETAIL_SWIPE_HORIZONTAL_DOMINANCE) {
                                gestureDirection = 1
                                canSwipeDismiss = false
                                val currentVisibleTabs = visibleDetailTabsState
                                val currIdx = currentVisibleTabs.indexOf(activeDetailTab)
                                val inFlightOffset =
                                    if (!isDraggingDetailTab && outgoingDetailTab != null) detailActiveOffsetFraction.value else 0f
                                val canCatchInFlight =
                                    (inFlightOffset > 0.002f && outgoingDetailTab == currentVisibleTabs.getOrNull(currIdx - 1)) ||
                                        (inFlightOffset < -0.002f && outgoingDetailTab == currentVisibleTabs.getOrNull(currIdx + 1))
                                dragAnchorX = if (canCatchInFlight) lastX - inFlightOffset * widthPx else lastX
                                if (canCatchInFlight) {
                                    detailDragOffsetFraction = inFlightOffset
                                    isDraggingDetailTab = true
                                    scope.launch { detailActiveOffsetFraction.stop() }
                                }
                                recentX = lastX
                                recentTime = endTime
                                prevRecentX = lastX
                                prevRecentTime = endTime
                            } else if (canSwipeDismiss && dy > verticalLockSlopPx && dy > absX * 1.35f) {
                                gestureDirection = 3
                                if (!didRevealForCurrentGesture) {
                                    didRevealForCurrentGesture = true
                                    currentOnSheetRevealingChange(true)
                                }
                            } else if (canSwipeDismiss && dy > preConsumeVerticalSlopPx && dy > absX * 1.25f) {
                                if (!didRevealForCurrentGesture) {
                                    didRevealForCurrentGesture = true
                                    currentOnSheetRevealingChange(true)
                                }
                                change.consume()
                            } else if (absY >= lockThresholdPx && (!canSwipeDismiss || dy < 0f)) {
                                gestureDirection = 2
                            }
                        }

                        if (gestureDirection == 2) {
                            break
                        } else if (gestureDirection == 3) {
                            change.consume()
                            activeDragOffsetY = ((dy - verticalLockSlopPx) * LIVE_SHEET_DRAG_RESISTANCE).coerceAtLeast(0f)
                            isDraggingSheet = true
                        } else if (gestureDirection == 1) {
                            change.consume()
                            val currentVisibleTabs = visibleDetailTabsState
                            val currIdx = currentVisibleTabs.indexOf(activeDetailTab)
                            val effectiveDx = lastX - dragAnchorX
                            val rawFraction = if (widthPx > 0f) effectiveDx / widthPx else 0f

                            if (rawFraction < 0f) {
                                val nextTab = currentVisibleTabs.getOrNull(currIdx + 1)
                                if (nextTab != null) {
                                    if (nextTab !in mountedDetailTabs) mountedDetailTabs = mountedDetailTabs + nextTab
                                    outgoingDetailTab = nextTab
                                    detailPartnerSide = 1
                                    detailDragOffsetFraction = rawFraction.coerceIn(-1f, 0f)
                                    isDraggingDetailTab = true
                                } else {
                                    outgoingDetailTab = null
                                    detailDragOffsetFraction = 0f
                                    isDraggingDetailTab = false
                                }
                            } else if (rawFraction > 0f) {
                                val prevTab = currentVisibleTabs.getOrNull(currIdx - 1)
                                if (prevTab != null) {
                                    if (prevTab !in mountedDetailTabs) mountedDetailTabs = mountedDetailTabs + prevTab
                                    outgoingDetailTab = prevTab
                                    detailPartnerSide = -1
                                    detailDragOffsetFraction = rawFraction.coerceIn(0f, 1f)
                                    isDraggingDetailTab = true
                                } else {
                                    outgoingDetailTab = null
                                    detailDragOffsetFraction = 0f
                                    isDraggingDetailTab = false
                                }
                            } else {
                                detailDragOffsetFraction = 0f
                            }
                        }
                    }

                    if (gestureDirection == 3) {
                        val releaseOffsetY = activeDragOffsetY
                        val elapsedMs = (SystemClock.uptimeMillis() - startUptimeMs).coerceAtLeast(1L)
                        val pulledDp = releaseOffsetY.toDp().value
                        val totalDyDp = (lastY - startY).toDp().value
                        val velocityDpPerMs = totalDyDp / elapsedMs.toFloat()
                        val shouldDismiss = pulledDp >= LIVE_SHEET_DISMISS_DISTANCE_DP ||
                            (pulledDp >= LIVE_SHEET_DISMISS_FLICK_DISTANCE_DP &&
                                velocityDpPerMs >= LIVE_SHEET_DISMISS_FLICK_VELOCITY_DP_PER_MS &&
                                elapsedMs < LIVE_SHEET_DISMISS_FLICK_MAX_MS)
                        if (shouldDismiss) {
                            triggerSmoothDismiss(releaseOffsetY)
                        } else {
                            scope.launch {
                                sheetOffsetY.snapTo(releaseOffsetY)
                                isDraggingSheet = false
                                activeDragOffsetY = 0f
                                sheetOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                if (!isDismissing && !isDraggingSheet && sheetOffsetY.value <= LIVE_SHEET_DRAGGED_THRESHOLD_PX) {
                                    currentOnSheetRevealingChange(false)
                                }
                            }
                        }
                    } else if (gestureDirection == 1 && isDraggingDetailTab) {
                        val neighborTab = outgoingDetailTab
                        val side = detailPartnerSide
                        val draggedProgress = (-detailDragOffsetFraction * side).coerceIn(0f, 1f)
                        val usePrevWindow = (endTime - recentTime) < 20L && prevRecentTime < recentTime
                        val refX = if (usePrevWindow) prevRecentX else recentX
                        val refTime = if (usePrevWindow) prevRecentTime else recentTime
                        val dt = (endTime - refTime).coerceAtLeast(1L).toFloat()
                        val velocityX = (lastX - refX).toDp().value / dt
                        val velocityTowardPartner = -velocityX * side
                        val totalAbsX = abs(lastX - startX)

                        val isFlickTowardPartner =
                            velocityTowardPartner >= DETAIL_SWIPE_MIN_FLICK_VELOCITY_DP_PER_MS &&
                                totalAbsX >= minFlickDistPx &&
                                draggedProgress >= 0.03f
                        val isFlickBack = velocityTowardPartner <= -DETAIL_SWIPE_MIN_FLICK_VELOCITY_DP_PER_MS
                        val isDraggedPastThreshold = !isFlickBack && draggedProgress >= 0.26f

                        if (neighborTab != null && (isFlickTowardPartner || isDraggedPastThreshold)) {
                            if (neighborTab == CameraDetailTab.LIVE && isPlaybackPlayingState) {
                                currentOnSetPlaybackPlaying(false)
                            }
                            try {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } catch (_: Exception) {
                            }
                            val newStartOffset = (detailDragOffsetFraction + side).coerceIn(-1f, 1f)
                            val settleDurationMs = (140 + (abs(newStartOffset) * 115f).toInt()).coerceIn(140, 250)
                            outgoingDetailTab = activeDetailTab
                            activeDetailTab = neighborTab
                            detailPartnerSide = -side
                            detailDragOffsetFraction = newStartOffset
                            if (activeDetailTab != currentDetailTabState) {
                                currentOnSelectDetailTab(activeDetailTab)
                            }
                            scope.launch {
                                detailActiveOffsetFraction.snapTo(newStartOffset)
                                isDraggingDetailTab = false
                                detailActiveOffsetFraction.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = settleDurationMs, easing = DetailTabSwitchEasing)
                                )
                                if (!isDraggingDetailTab) {
                                    outgoingDetailTab = null
                                    if (activeDetailTab != currentDetailTabState) {
                                        currentOnSelectDetailTab(activeDetailTab)
                                    }
                                }
                            }
                        } else {
                            val startFrom = detailDragOffsetFraction
                            val settleDurationMs = (130 + (abs(startFrom) * 120f).toInt()).coerceIn(130, 230)
                            scope.launch {
                                detailActiveOffsetFraction.snapTo(startFrom)
                                isDraggingDetailTab = false
                                detailActiveOffsetFraction.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = settleDurationMs, easing = DetailTabSwitchEasing)
                                )
                                if (!isDraggingDetailTab) {
                                    outgoingDetailTab = null
                                    if (activeDetailTab != currentDetailTabState) {
                                        currentOnSelectDetailTab(activeDetailTab)
                                    }
                                }
                            }
                        }
                    } else {
                        val currentOffset = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                        if (currentOffset > 0f || isDraggingSheet) {
                            scope.launch {
                                sheetOffsetY.snapTo(currentOffset)
                                isDraggingSheet = false
                                activeDragOffsetY = 0f
                                sheetOffsetY.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                if (!isDismissing && !isDraggingSheet && sheetOffsetY.value <= LIVE_SHEET_DRAGGED_THRESHOLD_PX) {
                                    currentOnSheetRevealingChange(false)
                                }
                            }
                        }
                    }

                    val currentEffectiveOffset = if (isDraggingSheet) activeDragOffsetY else sheetOffsetY.value
                    if (didRevealForCurrentGesture &&
                        gestureDirection != 3 &&
                        !isDismissing &&
                        currentEffectiveOffset <= LIVE_SHEET_DRAGGED_THRESHOLD_PX
                    ) {
                        currentOnSheetRevealingChange(false)
                    }
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!isFullscreen) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.pageBg)
                        .statusBarsPadding()
                ) {
                    MobileTopBar(
                        title = selectedCamera.camera.name,
                        leftAction = {
                            com.tenli.oneview.ui.component.SheetBackButton(
                                onClick = onBackClick,
                                icon = LucideIcons.ChevronDown
                            )
                        },
                        rightAction = {
                            when (activeDetailTab) {
                                CameraDetailTab.LIVE -> {
                                    MobileTopActionButton(
                                        icon = if (isFavorite) LucideIcons.StarFilled else LucideIcons.Star,
                                        contentDescription = if (isEn) "Favorite camera" else "Camera yêu thích",
                                        iconTint = if (isFavorite) Color(0xFFF59E0B) else colors.iconDefault,
                                        onClick = {
                                            try {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } catch (_: Exception) {
                                            }
                                            onToggleFavorite()
                                        }
                                    )
                                }
                                CameraDetailTab.PLAYBACK -> Unit
                                CameraDetailTab.EVENTS -> {
                                    MobileTopActionButton(
                                        icon = LucideIcons.ListFilter,
                                        contentDescription = stringResource(id = R.string.filter_title),
                                        hasActiveDot = uiState.hasActiveCameraEventFilter,
                                        onClick = { showEventFilterSheet = true }
                                    )
                                }
                            }
                        }
                    )
                }
            }

            val effectiveMountedDetailTabs = remember(mountedDetailTabs, uiState.cameraDetailTab) {
                mountedDetailTabs + uiState.cameraDetailTab
            }
            val isEnteringLivePage = isSliding && !effectiveClosing
            val isLiveStageMode = uiState.cameraStageMode == CameraDetailTab.LIVE

            // 1. Khung trình phát 16:9 cố định ở đầu màn hình (giữ nguyên vị trí khi chuyển giữa Trực tiếp / Xem lại / Sự kiện)
            Box(
                modifier = if (isFullscreen) {
                    Modifier
                        .fillMaxSize()
                        .background(colors.mediaBg)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(LIVE_STAGE_ASPECT_RATIO)
                        .background(colors.mediaBg)
                }
            ) {
                if (isLiveStageMode) {
                    CameraGridItem(
                        selectedCamera = selectedCamera,
                        isTabActive = isTabActive && isLiveStageMode,
                        isEntering = isEnteringLivePage,
                        isClosing = effectiveClosing,
                        onClick = {},
                        onRetryClick = onRetryClick,
                        onSuccess = onSuccess,
                        onSnapshotError = onSnapshotError,
                        onFullscreenClick = onToggleFullscreen,
                        onBackToLiveClick = onReloadClick,
                        onSwitchChannel = onSwitchChannel,
                        onRemoveClick = onBackClick,
                        onZoomChanged = { isStageZoomed = it },
                        isFullscreen = isFullscreen,
                        isCompact = false,
                        showOverlayControls = isFullscreen,
                        showFullscreenButton = isFullscreen,
                        showCloseButton = false
                    )
                } else {
                    CameraPlaybackStage(
                        activePlaybackVideo = activePlaybackVideo,
                        isPlaybackPlaying = isPlaybackPlaying,
                        initialSeekPositionMs = activePlaybackInitialSeekMs,
                        seekRequest = uiState.playbackSeekRequest,
                        playbackSpeed = uiState.playbackSpeed,
                        isMuted = uiState.isPlaybackMuted,
                        liveCursorMsProvider = liveCursorMsProvider,
                        isPlaybackRecording = uiState.isPlaybackRecording,
                        playbackRecordingStartMs = uiState.playbackRecordingStartMs,
                        liveRecordingEndMsProvider = liveRecordingEndMsProvider,
                        isLoadingPlaybacks = uiState.isLoadingPlaybacks,
                        selectedCamera = selectedCamera,
                        isTabActive = isTabActive && !isLiveStageMode && activeDetailTab != CameraDetailTab.LIVE && !effectiveClosing,
                        isFullscreen = isFullscreen,
                        onSnapshotError = onSnapshotError,
                        onToggleFullscreen = onToggleFullscreen,
                        onSetPlaybackPlaying = onSetPlaybackPlaying,
                        onTimeUpdate = onPlaybackTimeUpdate,
                        onVideoEnded = onPlaybackClipEnded,
                        onZoomChanged = { isStageZoomed = it }
                    )
                }
            }

            // 2. Phần danh sách bên dưới khung 16:9 trượt ngang mượt mà giữa 3 tab
            if (!isFullscreen) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clipToBounds()
                ) {
                    OrderedCameraDetailTabs.forEach { tab ->
                        if (tab in effectiveMountedDetailTabs) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .layout { measurable, constraints ->
                                        val placeable = measurable.measure(constraints)
                                        layout(placeable.width, placeable.height) {
                                            val currentActive = activeDetailTab
                                            val currentOutgoing = outgoingDetailTab
                                            if (tab == currentActive || tab == currentOutgoing) {
                                                val offsetFraction =
                                                    if (isDraggingDetailTab) detailDragOffsetFraction else detailActiveOffsetFraction.value
                                                val tabFraction = when (tab) {
                                                    currentActive -> if (currentOutgoing != null) offsetFraction else 0f
                                                    else -> offsetFraction + detailPartnerSide
                                                }
                                                val offsetX = (tabFraction * placeable.width).toInt()
                                                placeable.placeRelative(
                                                    x = offsetX,
                                                    y = 0,
                                                    zIndex = if (tab == currentActive) 2f else 1f
                                                )
                                            }
                                        }
                                    }
                            ) {
                                when (tab) {
                                    CameraDetailTab.LIVE -> {
                                        CameraLiveTabInfoContent(
                                            uiState = uiState,
                                            selectedCamera = selectedCamera,
                                            isTabVisible = isTabActive && uiState.cameraDetailTab == CameraDetailTab.LIVE,
                                            canAccessPlayback = permissionState.canAccessPlayback,
                                            canAccessEvents = permissionState.canAccessEvents,
                                            bottomClearance = bottomClearance,
                                            onSwitchChannel = onSwitchChannel,
                                            onReloadClick = onReloadClick,
                                            onToggleFullscreen = onToggleFullscreen,
                                            onOpenPlaybackTab = { onBottomDetailTabClick(CameraDetailTab.PLAYBACK) },
                                            onOpenEventsTab = { onBottomDetailTabClick(CameraDetailTab.EVENTS) },
                                            onEventClick = onEventItemClick,
                                            scrollState = liveInfoScrollState,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    CameraDetailTab.PLAYBACK -> {
                                        CameraPlaybackTimelineContent(
                                            uiState = uiState,
                                            activePlaybackVideo = activePlaybackVideo,
                                            isPlaybackPlaying = isPlaybackPlaying,
                                            liveCursorMsProvider = liveCursorMsProvider,
                                            liveRecordingEndMsProvider = liveRecordingEndMsProvider,
                                            selectedCamera = selectedCamera,
                                            isTabVisible = isTabActive && uiState.cameraDetailTab == CameraDetailTab.PLAYBACK,
                                            listState = playbackListState,
                                            bottomClearance = bottomClearance,
                                            onSelectDate = onSelectPlaybackDate,
                                            onStepDate = onStepPlaybackDate,
                                            onSeekToTime = onSeekPlaybackToTime,
                                            onSelectClip = onSelectPlaybackClip,
                                            onSetPlaying = onSetPlaybackPlaying,
                                            onJumpBy = onJumpPlaybackBy,
                                            onCycleSpeed = onCyclePlaybackSpeed,
                                            onToggleMute = onTogglePlaybackMute,
                                            onStartRecording = onStartPlaybackRecording,
                                            onStopRecording = onStopPlaybackRecording,
                                            onCancelRecording = onCancelPlaybackRecording,
                                            onLoadOlderClipsInDay = onLoadOlderPlaybackClipsInDay,
                                            onHorizontalTouchExclusionChanged = onPlaybackHorizontalExclusionChanged,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    CameraDetailTab.EVENTS -> {
                                        CameraEventsTabContent(
                                            uiState = uiState,
                                            cameraName = selectedCamera.camera.name,
                                            isTabVisible = isTabActive && uiState.cameraDetailTab == CameraDetailTab.EVENTS,
                                            listState = eventListState,
                                            bottomClearance = bottomClearance,
                                            onApplyEventFilters = onApplyEventFilters,
                                            onResetEventFilters = onResetEventFilters,
                                            onRefresh = onRefreshEvents,
                                            onLoadMore = onLoadMoreEvents,
                                            onEventClick = onEventItemClick,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Menu bottom 3 tính năng của Camera: Trực tiếp | Xem lại | Sự kiện
        if (!isFullscreen && visibleDetailTabs.size > 1) {
            Box(
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                CameraDetailBottomNavigation(
                    currentTab = activeDetailTab,
                    onTabClick = onBottomDetailTabClick,
                    onScrollToTop = { tab ->
                        scope.launch {
                            when (tab) {
                                CameraDetailTab.PLAYBACK -> playbackListState.smoothScrollToTop(playbackTopSizes)
                                CameraDetailTab.EVENTS -> eventListState.smoothScrollToTop(eventTopSizes)
                                CameraDetailTab.LIVE -> Unit
                            }
                        }
                    },
                    visibleTabs = visibleDetailTabs
                )
            }
        }

        if (showEventFilterSheet) {
            MobileFilterBottomSheet(
                showScope = false,
                showTime = true,
                showCamera = false,
                showEventType = true,
                selectedTimeFilter = uiState.cameraEventTimeFilter,
                selectedAiType = uiState.cameraEventAiType,
                onApply = { _, timeFilter, _, aiType ->
                    onApplyEventFilters(timeFilter, aiType)
                },
                onReset = onResetEventFilters,
                onDismiss = { showEventFilterSheet = false }
            )
        }
    }
    }
}

/**
 * Khung trình phát 16:9 cố định cho chế độ Xem lại (Playback):
 * - Trong lúc đang tải danh sách video hoặc đang nạp luồng video phát lại, hiển thị ngay ảnh snapshot có sẵn của camera
 *   kèm hiệu ứng loading để chuyển đổi từ ô Live sang Playback hoàn toàn liền mạch.
 */
@Composable
private fun CameraPlaybackStage(
    activePlaybackVideo: VideoModel?,
    isPlaybackPlaying: Boolean,
    initialSeekPositionMs: Long,
    seekRequest: Pair<Long, Long>?,
    playbackSpeed: Float,
    isMuted: Boolean,
    liveCursorMsProvider: () -> Long,
    isPlaybackRecording: Boolean,
    playbackRecordingStartMs: Long,
    liveRecordingEndMsProvider: () -> Long,
    isLoadingPlaybacks: Boolean,
    selectedCamera: SelectedCamera,
    isTabActive: Boolean,
    isFullscreen: Boolean,
    onSnapshotError: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onSetPlaybackPlaying: (Boolean) -> Unit,
    onTimeUpdate: (Long) -> Unit,
    onVideoEnded: () -> Unit,
    onZoomChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val activeVideo = activePlaybackVideo
    val videoLink = activeVideo?.videoLink.orEmpty()

    var isPlaybackVideoReady by remember(videoLink) { mutableStateOf(false) }
    var isPlaybackError by remember(videoLink) { mutableStateOf(false) }
    var isControllerVisible by remember(videoLink) { mutableStateOf(false) }
    var snapshotFailed by remember(selectedCamera.camera.id, selectedCamera.fallbackImageUrl) { mutableStateOf(false) }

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

    val stateOverlayBg = if (isFullscreen) colors.mediaBg else colors.surface
    val showSnapshotOverlay = activeVideo == null || (!isPlaybackVideoReady && !isPlaybackError)
    val showLoadingDots = isTabActive && (
        (activeVideo == null && isLoadingPlaybacks) ||
            (activeVideo != null && isPlaybackPlaying && !isPlaybackVideoReady && !isPlaybackError)
        )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(stateOverlayBg)
    ) {
        if (activeVideo != null) {
            VideoPlayer(
                videoUrl = activeVideo.videoLink,
                thumbnailUrl = null,
                deviceKey = UserSession.accessToken,
                isOriginalRatio = false,
                isFullscreen = isFullscreen,
                playWhenReady = isPlaybackPlaying && isTabActive,
                isActive = isTabActive,
                showLoadingOverlay = false,
                initialSeekPositionMs = initialSeekPositionMs.takeIf { it > 0L },
                seekRequest = seekRequest,
                playbackSpeed = playbackSpeed,
                isMuted = isMuted,
                enableZoom = true,
                onZoomChanged = onZoomChanged,
                onPlayingChange = { isPlaybackVideoReady = it },
                onPlayWhenReadyChange = onSetPlaybackPlaying,
                onErrorChange = { isPlaybackError = it },
                onControllerVisibilityChange = { isControllerVisible = it },
                onFullscreenToggle = onToggleFullscreen,
                onTimeUpdate = onTimeUpdate,
                onVideoEnded = onVideoEnded
            )
        }

        // Ảnh snapshot có sẵn của camera hiển thị trong suốt quá trình tải danh sách / nạp video playback
        AnimatedVisibility(
            visible = showSnapshotOverlay,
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
                        contentScale = ContentScale.Crop,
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
                if (showLoadingDots) {
                    WaveDotsLoading(dotColor = colors.accent)
                }
            }
        }

        if (activeVideo != null) {
            val fallbackDateTimeText = remember(activeVideo.displayDateTime, activeVideo.time) {
                activeVideo.displayDateTime.ifEmpty {
                    formatPlaybackDateTime(activeVideo.time)
                }
            }
            val pillShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
            val overlayPillBg = colors.mediaBg.copy(alpha = 0.42f)
            val overlayPillBorder = colors.onMedia.copy(alpha = 0.12f)
            val pillHeight = spacing.iconButtonSmall
            val actionIconSize = spacing.iconSmall

            AnimatedVisibility(
                visible = isPlaybackVideoReady && !isPlaybackError && isControllerVisible,
                enter = fadeIn(animationSpec = tween(200)),
                exit = fadeOut(animationSpec = tween(200)),
                modifier = Modifier.fillMaxSize()
            ) {
                val liveMs = liveCursorMsProvider()
                val activeDateTimeText = if (liveMs > 0L) {
                    formatTimelineClock(liveMs)
                } else {
                    fallbackDateTimeText
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(spacing.space8)
                            .height(pillHeight)
                            .clip(pillShape)
                            .background(overlayPillBg)
                            .border(spacing.borderMedium, overlayPillBorder, pillShape)
                            .padding(horizontal = spacing.space8),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space6)
                    ) {
                        Icon(
                            imageVector = LucideIcons.Clock,
                            contentDescription = null,
                            tint = colors.onMedia,
                            modifier = Modifier.size(actionIconSize)
                        )
                        Text(
                            text = activeDateTimeText,
                            color = colors.onMedia,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (isPlaybackRecording && playbackRecordingStartMs > 0L) {
            PlaybackRecViewportBadge(
                recordingStartMs = playbackRecordingStartMs,
                liveRecordingEndMsProvider = liveRecordingEndMsProvider,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(spacing.space8)
            )
        }
    }
}

@Composable
private fun PlaybackRecViewportBadge(
    recordingStartMs: Long,
    liveRecordingEndMsProvider: () -> Long,
    modifier: Modifier = Modifier
) {
    val spacing = MaterialTheme.spacing
    val badgeShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    val pulseTransition = rememberInfiniteTransition(label = "playbackRecPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "playbackRecDotAlpha"
    )
    val recEndSec by remember(recordingStartMs) {
        derivedStateOf {
            liveRecordingEndMsProvider().coerceAtLeast(recordingStartMs) / 1000L
        }
    }
    val recEndMs = recEndSec * 1000L
    val startClock = remember(recordingStartMs) { formatTimelineClock(recordingStartMs) }
    val endClock = formatTimelineClock(recEndMs)
    val durText = PlaybackVideoClipper.formatRecordingDuration((recEndMs - recordingStartMs).coerceAtLeast(0L))

    Row(
        modifier = modifier
            .clip(badgeShape)
            .background(Color.Black.copy(alpha = 0.64f))
            .border(1.dp, ErrorRed.copy(alpha = 0.55f), badgeShape)
            .padding(horizontal = spacing.space8, vertical = spacing.space4),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.space6)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .alpha(dotAlpha)
                .clip(CircleShape)
                .background(ErrorRed)
        )
        Text(
            text = "REC",
            style = MaterialTheme.typography.micro,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
        Text(
            text = "$startClock → $endClock",
            style = MaterialTheme.typography.micro.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = Color.White.copy(alpha = 0.88f),
            maxLines = 1
        )
        Text(
            text = durText,
            style = MaterialTheme.typography.micro.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun CameraPlaybackTabContent(
    uiState: MonitorUiState,
    activePlaybackVideo: VideoModel?,
    isPlaybackPlaying: Boolean,
    selectedCamera: SelectedCamera,
    isTabVisible: Boolean,
    listState: LazyListState,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onSelectVideo: (VideoModel?) -> Unit,
    onLoadMoreForDay: (String) -> Unit,
    onLoadMoreDays: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val isEn = rememberIsEnglish()
    val activeVideo = activePlaybackVideo
    val activeVideoKey = if (activeVideo != null) "${activeVideo.videoLink}|${activeVideo.time}" else ""

    Column(modifier = modifier) {
        // Danh sách file ghi hình từ VMS nhóm theo ngày (đồng bộ PlaybackPage.vue)
        if (uiState.isLoadingPlaybacks && uiState.playbackDayGroups.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = bottomClearance),
                contentAlignment = Alignment.Center
            ) {
                if (isTabVisible) {
                    WaveDotsLoading()
                }
            }
        } else if (uiState.playbackDayGroups.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = spacing.space16)
                    .padding(bottom = bottomClearance),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CommonEmptyState(
                    text = if (isEn) {
                        "No recordings in this time range"
                    } else {
                        "Không có dữ liệu ghi hình trong khoảng thời gian này"
                    }
                )
                if (uiState.hasMorePlaybackDays) {
                    Spacer(modifier = Modifier.height(spacing.space12))
                    LoadMoreDaysButton(
                        isLoading = uiState.isLoadingMorePlaybackDays,
                        isTabVisible = isTabVisible,
                        isEn = isEn,
                        onClick = onLoadMoreDays
                    )
                }
            }
        } else {
            val camId = selectedCamera.camera.id
            val fallbackSnapUrl = selectedCamera.fallbackImageUrl

            // Virtualize theo từng hàng (mỗi hàng 2 thẻ video) thay vì dồn cả ngày vào 1 item duy nhất,
            // giúp LazyColumn tái sử dụng node (contentType = "pb_video_row") và cuộn mượt 60/120fps kể cả khi tải nhiều trang.
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = spacing.space10,
                    end = spacing.space10,
                    top = spacing.space6,
                    bottom = bottomClearance
                ),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                uiState.playbackDayGroups.forEachIndexed { groupIdx, group ->
                    if (groupIdx > 0) {
                        item(
                            key = "pb_spacer_${group.dateKey}",
                            contentType = "pb_day_spacer"
                        ) {
                            Spacer(modifier = Modifier.height(spacing.space10))
                        }
                    }

                    val totalCells = group.videos.size + if (group.hasMore) 1 else 0
                    val rowCount = (totalCells + 1) / 2

                    // 1. Header của ngày (.day-header)
                    item(
                        key = "pb_header_${group.dateKey}",
                        contentType = "pb_day_header"
                    ) {
                        val dayLabel = remember(group.dateKey, group.labelEn, group.labelVi, isEn) {
                            if (isEn) {
                                group.labelEn.ifEmpty { formatPlaybackDayLabel(group.dateKey, true) }
                            } else {
                                group.labelVi.ifEmpty { formatPlaybackDayLabel(group.dateKey, false) }
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = spacing.space4,
                                    end = spacing.space4,
                                    top = spacing.space6,
                                    bottom = spacing.space6
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.space6)
                        ) {
                            Icon(
                                imageVector = LucideIcons.Calendar,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(spacing.iconSmall)
                            )
                            Text(
                                text = dayLabel,
                                color = colors.textMuted,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // 2. Các hàng video 2 cột được virtualize riêng lẻ
                    items(
                        count = rowCount,
                        key = { rowIdx -> "pb_row_${group.dateKey}_$rowIdx" },
                        contentType = { "pb_video_row" }
                    ) { rowIdx ->
                        val isLastRow = rowIdx == rowCount - 1
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = if (isLastRow) spacing.space4 else spacing.space8),
                            horizontalArrangement = Arrangement.spacedBy(spacing.space8)
                        ) {
                            for (colIdx in 0..1) {
                                val cellIdx = rowIdx * 2 + colIdx
                                if (cellIdx < group.videos.size) {
                                    val video = group.videos[cellIdx]
                                    val isSelected = activeVideoKey.isNotEmpty() &&
                                        activeVideo?.videoLink == video.videoLink &&
                                        activeVideo.time == video.time
                                    val isItemPlaying = isSelected && isPlaybackPlaying && isTabVisible
                                    PlaybackVideoGridCard(
                                        video = video,
                                        cameraId = camId,
                                        fallbackSnapshotUrl = fallbackSnapUrl,
                                        isSelected = isSelected,
                                        isPlaying = isItemPlaying,
                                        onClick = { onSelectVideo(video) },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else if (cellIdx == group.videos.size && group.hasMore) {
                                    LoadMoreDayVideosCard(
                                        isLoading = group.isLoadingMore,
                                        isTabVisible = isTabVisible,
                                        isEn = isEn,
                                        onClick = { onLoadMoreForDay(group.dateKey) },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                if (uiState.hasMorePlaybackDays) {
                    item(
                        key = "load_more_playback_days",
                        contentType = "pb_load_more_days"
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = spacing.space12, bottom = spacing.space6),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadMoreDaysButton(
                                isLoading = uiState.isLoadingMorePlaybackDays,
                                isTabVisible = isTabVisible,
                                isEn = isEn,
                                onClick = onLoadMoreDays
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackVideoGridCard(
    video: VideoModel,
    cameraId: Int,
    fallbackSnapshotUrl: String,
    isSelected: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val shape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
    val timeBadgeShape = remember(spacing.radiusXSmall) { RoundedCornerShape(spacing.radiusXSmall) }

    // Đồng bộ màu nền với các nút điều khiển trong ô Live Camera (CameraGridItem)
    val overlayPillBg = colors.mediaBg.copy(alpha = 0.42f)

    // Ưu tiên ảnh thumbnail/image của bản ghi, nếu không có hoặc bị lỗi thì fallback sang ảnh snapshot đã cache của camera
    val primaryThumbUrl = video.thumbnailLink.ifEmpty { video.imageLink }
    var primaryThumbFailed by remember(cameraId, primaryThumbUrl) {
        mutableStateOf(
            primaryThumbUrl.isNotEmpty() && MonitorCacheManager.failedPlaybackThumbUrls.contains(primaryThumbUrl)
        )
    }
    val effectiveThumbUrl = if (primaryThumbUrl.isNotEmpty() && !primaryThumbFailed) {
        primaryThumbUrl
    } else {
        fallbackSnapshotUrl
    }
    val isUsingFallbackSnap = effectiveThumbUrl == fallbackSnapshotUrl && fallbackSnapshotUrl.isNotEmpty()

    val fallbackCardMemKey = remember(cameraId, fallbackSnapshotUrl) {
        if (fallbackSnapshotUrl.isEmpty()) null else MonitorCacheManager.cardMemCacheKey(cameraId, fallbackSnapshotUrl)
    }
    val targetMemKey = remember(cameraId, effectiveThumbUrl, isUsingFallbackSnap, fallbackCardMemKey) {
        when {
            effectiveThumbUrl.isEmpty() -> null
            isUsingFallbackSnap -> fallbackCardMemKey
            else -> MonitorCacheManager.playbackThumbMemCacheKey(cameraId, effectiveThumbUrl)
        }
    }
    val imageRequest = remember(context, cameraId, effectiveThumbUrl, isUsingFallbackSnap, fallbackCardMemKey) {
        if (effectiveThumbUrl.isEmpty()) {
            null
        } else {
            val diskKey = if (isUsingFallbackSnap) {
                MonitorCacheManager.diskCacheKey(cameraId, fallbackSnapshotUrl)
            } else {
                MonitorCacheManager.playbackThumbDiskCacheKey(cameraId, effectiveThumbUrl)
            }
            ImageRequest.Builder(context)
                .data(MonitorCacheManager.coilDataModel(effectiveThumbUrl))
                .size(SNAPSHOT_CARD_WIDTH_PX, SNAPSHOT_CARD_HEIGHT_PX)
                .precision(Precision.INEXACT)
                .allowHardware(true)
                .allowRgb565(true)
                .crossfade(false)
                .memoryCacheKey(targetMemKey)
                .diskCacheKey(diskKey)
                .placeholderMemoryCacheKey(fallbackCardMemKey)
                .build()
        }
    }

    val timeOnlyText = remember(video.time, video.displayTime) {
        video.displayTime.ifEmpty { formatPlaybackTimeOnly(video.time) }
    }

    Box(
        modifier = modifier
            .aspectRatio(LIVE_STAGE_ASPECT_RATIO)
            .clip(shape)
            .background(colors.surface)
            .then(
                if (isSelected) {
                    Modifier.border(
                        width = spacing.borderFocus,
                        color = colors.accent,
                        shape = shape
                    )
                } else {
                    Modifier.border(
                        width = spacing.borderThin,
                        color = colors.border,
                        shape = shape
                    )
                }
            )
            .clickable(onClick = onClick)
    ) {
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = timeOnlyText,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onError = {
                    if (!isUsingFallbackSnap && primaryThumbUrl.isNotEmpty()) {
                        MonitorCacheManager.failedPlaybackThumbUrls.add(primaryThumbUrl)
                        primaryThumbFailed = true
                    }
                }
            )
        }

        // Phủ lớp nền tối nhẹ lên các item chưa phát; khi item được chọn phát thì bỏ lớp tối để nổi bật rõ
        if (!isSelected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.mediaBg.copy(alpha = 0.24f))
            )
        }

        // Play / Pause icon overlay (.play-overlay)
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(spacing.iconButton)
                .clip(CircleShape)
                .background(overlayPillBg),
            contentAlignment = Alignment.Center
        ) {
            if (isPlaying) {
                PlayingBarsIndicator(
                    color = colors.onMedia,
                    modifier = Modifier.size(spacing.iconRegular)
                )
            } else {
                Icon(
                    imageVector = LucideIcons.Play,
                    contentDescription = null,
                    tint = colors.onMedia,
                    modifier = Modifier.size(spacing.iconRegular)
                )
            }
        }

        // .video-time-overlay
        if (timeOnlyText.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(spacing.space6)
                    .clip(timeBadgeShape)
                    .background(overlayPillBg)
                    .padding(horizontal = spacing.space6, vertical = spacing.space3)
            ) {
                Text(
                    text = timeOnlyText,
                    color = colors.onMedia,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Icon 2 thanh song song bo tròn có hiệu ứng nhô lên nhô xuống luân phiên khi video đang phát.
 */
@Composable
private fun PlayingBarsIndicator(
    color: Color,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val staticPhaseState = remember { mutableFloatStateOf(0.5f) }
    val phaseState = if (isStarted) {
        val infiniteTransition = rememberInfiniteTransition(label = "playbackPlayingBars")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 460, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "playingBarPhase"
        )
    } else {
        staticPhaseState
    }

    Spacer(
        modifier = modifier.drawWithCache {
            val scale = size.width / 24f
            val stroke = Stroke(width = 2f * scale)
            val cornerPx = CornerRadius(1.75f * scale, 1.75f * scale)
            val barWidthPx = 4f * scale
            val leftBarX = 6f * scale
            val rightBarX = 14f * scale

            onDrawBehind {
                // Thanh trái và thanh phải nhấp nhô ngược pha nhau (1 thanh vươn lên thì thanh kia hạ xuống)
                val pLeft = phaseState.value
                val pRight = 1f - pLeft

                val topLeftY = (10.8f - 6.8f * pLeft) * scale
                val bottomLeftY = (19.6f - 1.1f * pLeft) * scale

                val topRightY = (10.8f - 6.8f * pRight) * scale
                val bottomRightY = (19.6f - 1.1f * pRight) * scale

                drawRoundRect(
                    color = color,
                    topLeft = Offset(leftBarX, topLeftY),
                    size = Size(barWidthPx, (bottomLeftY - topLeftY).coerceAtLeast(barWidthPx)),
                    cornerRadius = cornerPx,
                    style = stroke
                )

                drawRoundRect(
                    color = color,
                    topLeft = Offset(rightBarX, topRightY),
                    size = Size(barWidthPx, (bottomRightY - topRightY).coerceAtLeast(barWidthPx)),
                    cornerRadius = cornerPx,
                    style = stroke
                )
            }
        }
    )
}

@Composable
private fun LoadMoreDayVideosCard(
    isLoading: Boolean,
    isTabVisible: Boolean = true,
    isEn: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val shape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }

    Box(
        modifier = modifier
            .aspectRatio(LIVE_STAGE_ASPECT_RATIO)
            .clip(shape)
            .background(colors.surface)
            .clickable(enabled = !isLoading, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.space4),
            modifier = Modifier.padding(spacing.space8)
        ) {
            if (isLoading) {
                if (isTabVisible) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        modifier = Modifier.size(spacing.iconRegular),
                        strokeWidth = spacing.progressStroke
                    )
                } else {
                    Spacer(modifier = Modifier.size(spacing.iconRegular))
                }
            } else {
                Icon(
                    imageVector = LucideIcons.PlusCircle,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(spacing.iconRegular)
                )
            }
            Text(
                text = if (isLoading) {
                    if (isEn) "Loading..." else "Đang tải..."
                } else {
                    if (isEn) "View more videos" else "Xem thêm video"
                },
                color = colors.textStrong,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LoadMoreDaysButton(
    isLoading: Boolean,
    isTabVisible: Boolean = true,
    isEn: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val shape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }

    Row(
        modifier = Modifier
            .clip(shape)
            .background(colors.surface)
            .border(
                width = spacing.borderThin,
                color = colors.border,
                shape = shape
            )
            .clickable(enabled = !isLoading, onClick = onClick)
            .padding(horizontal = spacing.space14, vertical = spacing.space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.space8)
    ) {
        if (isLoading) {
            if (isTabVisible) {
                CircularProgressIndicator(
                    color = colors.accent,
                    modifier = Modifier.size(spacing.iconSmall),
                    strokeWidth = spacing.progressStroke
                )
            } else {
                Spacer(modifier = Modifier.size(spacing.iconSmall))
            }
        } else {
            Icon(
                imageVector = LucideIcons.Calendar,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(spacing.iconSmall)
            )
        }
        Text(
            text = if (isLoading) {
                if (isEn) "Loading older days..." else "Đang tải thêm ngày..."
            } else {
                if (isEn) "Load older days" else "Tải thêm ngày cũ hơn"
            },
            color = colors.textStrong,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun CameraLiveTabInfoContent(
    uiState: MonitorUiState,
    selectedCamera: SelectedCamera,
    isTabVisible: Boolean,
    canAccessPlayback: Boolean,
    canAccessEvents: Boolean,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onSwitchChannel: (Int) -> Unit,
    onReloadClick: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenPlaybackTab: () -> Unit,
    onOpenEventsTab: () -> Unit,
    onEventClick: (EventData) -> Unit,
    scrollState: ScrollState = rememberScrollState(),
    modifier: Modifier = Modifier
) {
    val isEn = rememberIsEnglish()
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val haptic = LocalHapticFeedback.current
    val camera = selectedCamera.camera
    val isOffline = camera.id in uiState.offlineCameraIds
    val isRecording = remember(camera) {
        val mainSched = camera.recordSchedule?.repeat?.any { day -> day.any { it.to > it.from } } == true
        val subSched = camera.subRecordSchedule?.repeat?.any { day -> day.any { it.to > it.from } } == true
        camera.enableRecord || camera.enableSubRecord || mainSched || subSched || camera.extra?.recording == true
    }
    val hasSubStream = camera.sub.isNotBlank()
    val isHdStream = selectedCamera.channel == 0
    val cardShape = remember(spacing.radiusCompact) { RoundedCornerShape(spacing.radiusCompact) }
    val pillShape = remember(spacing.radiusSmall) { RoundedCornerShape(spacing.radiusSmall) }
    val recentCameraEvents = remember(uiState.cameraEvents) { uiState.cameraEvents.take(3) }
    val isTodayEventFilter = uiState.cameraEventTimeFilter == TimeFilter.TODAY && uiState.cameraEventAiType == null

    Column(
        modifier = modifier
            .verticalScroll(scrollState)
            .padding(top = spacing.space12, bottom = bottomClearance),
        verticalArrangement = Arrangement.spacedBy(spacing.space18)
    ) {
        // 1. Thẻ trạng thái camera & thanh thao tác nhanh (lấp đầy hợp lý khoảng trống bên dưới luồng trực tiếp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.space10)
                .clip(cardShape)
                .background(colors.surface)
                .padding(spacing.space14),
            verticalArrangement = Arrangement.spacedBy(spacing.space12)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val statusColor = if (isOffline) colors.error else colors.success
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(statusColor)
                        .padding(horizontal = spacing.space10, vertical = spacing.space5),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space6)
                ) {
                    Box(
                        modifier = Modifier
                            .size(spacing.statusDot)
                            .clip(CircleShape)
                            .background(colors.onAccent)
                    )
                    Text(
                        text = if (isOffline) {
                            if (isEn) "Offline" else "Mất kết nối"
                        } else {
                            if (isEn) "Online" else "Trực tuyến"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onAccent,
                        maxLines = 1
                    )
                }

                val recBg = if (isRecording) colors.orange else colors.controlBg
                val recFg = if (isRecording) colors.onAccent else colors.textMuted
                Row(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(recBg)
                        .padding(horizontal = spacing.space10, vertical = spacing.space5),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.space5)
                ) {
                    Icon(
                        imageVector = LucideIcons.Disc,
                        contentDescription = null,
                        tint = recFg,
                        modifier = Modifier.size(spacing.iconXSmall)
                    )
                    Text(
                        text = if (isRecording) {
                            if (isEn) "Recording" else "Đang ghi hình"
                        } else {
                            if (isEn) "No recording" else "Không ghi hình"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isRecording) FontWeight.SemiBold else FontWeight.Medium,
                        color = recFg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                val qualityBadgeShape = remember(spacing.radiusTiny) { RoundedCornerShape(spacing.radiusTiny) }
                val qualityBadgeBgState = animateColorAsState(
                    targetValue = if (isHdStream) {
                        colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.11f)
                    } else {
                        colors.controlBg
                    },
                    animationSpec = tween(durationMillis = 180),
                    label = "liveQualityBadgeBg"
                )
                Box(
                    modifier = Modifier
                        .clip(qualityBadgeShape)
                        .drawBehind { drawRect(qualityBadgeBgState.value) }
                        .padding(horizontal = spacing.space8, vertical = spacing.space4),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isHdStream) "HD" else "SD",
                        style = MaterialTheme.typography.caption,
                        fontWeight = FontWeight.Bold,
                        color = if (isHdStream) colors.activeContent else colors.textSubtle
                    )
                }
            }

            HorizontalDivider(
                thickness = spacing.borderThin,
                color = colors.divider
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.space8)
            ) {
                if (hasSubStream) {
                    CameraLiveQuickActionTile(
                        icon = LucideIcons.Layers,
                        label = if (isHdStream) {
                            if (isEn) "Quality: HD" else "Luồng HD"
                        } else {
                            if (isEn) "Quality: SD" else "Luồng SD"
                        },
                        isSelected = isHdStream,
                        onClick = {
                            try {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } catch (_: Exception) {
                            }
                            onSwitchChannel(if (isHdStream) 1 else 0)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
                CameraLiveQuickActionTile(
                    icon = LucideIcons.RefreshCw,
                    label = if (isEn) "Reload" else "Tải lại",
                    tint = colors.iconDefault,
                    onClick = {
                        try {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } catch (_: Exception) {
                        }
                        onReloadClick()
                    },
                    modifier = Modifier.weight(1f)
                )
                CameraLiveQuickActionTile(
                    icon = LucideIcons.Maximize,
                    label = if (isEn) "Fullscreen" else "Phóng to",
                    tint = colors.iconDefault,
                    onClick = {
                        try {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } catch (_: Exception) {
                        }
                        onToggleFullscreen()
                    },
                    modifier = Modifier.weight(1f)
                )
                if (canAccessPlayback) {
                    CameraLiveQuickActionTile(
                        icon = LucideIcons.History,
                        label = if (isEn) "Playback" else "Xem lại",
                        tint = colors.iconDefault,
                        onClick = {
                            try {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } catch (_: Exception) {
                            }
                            onOpenPlaybackTab()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 2. Danh sách sự kiện gần đây của camera này (tận dụng dữ liệu đã pre-warm sẵn 0ms)
        if (canAccessEvents) {
            Column(modifier = Modifier.fillMaxWidth()) {
                MobileSectionHeader(
                    title = if (isTodayEventFilter) {
                        if (isEn) "Today's events" else "Sự kiện hôm nay"
                    } else {
                        if (isEn) "Recent events" else "Sự kiện gần đây"
                    },
                    actionText = if (isEn) "View all" else "Xem tất cả",
                    onActionClick = onOpenEventsTab
                )

                if (uiState.isLoadingCameraEvents && recentCameraEvents.isEmpty()) {
                    EventCardSkeletonList(
                        isListView = true,
                        count = 2,
                        animate = isTabVisible
                    )
                } else if (recentCameraEvents.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.space10)
                            .clip(cardShape)
                            .background(colors.surface)
                            .padding(horizontal = spacing.space14, vertical = spacing.space14),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing.space12)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(spacing.avatarMedium)
                                .clip(CircleShape)
                                .background(colors.success.copy(alpha = if (colors.isDark) 0.16f else 0.11f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LucideIcons.CheckCircle,
                                contentDescription = null,
                                tint = colors.success,
                                modifier = Modifier.size(spacing.iconRegular)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(spacing.space2)
                        ) {
                            Text(
                                text = if (isEn) "No events detected today" else "Chưa ghi nhận sự kiện nào hôm nay",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textTitle
                            )
                            Text(
                                text = if (isEn) {
                                    "New AI alerts for this camera will appear here"
                                } else {
                                    "Các cảnh báo AI mới của camera này sẽ hiển thị tại đây"
                                },
                                style = MaterialTheme.typography.caption,
                                color = colors.textMuted
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = spacing.space10),
                        verticalArrangement = Arrangement.spacedBy(spacing.space10)
                    ) {
                        recentCameraEvents.forEach { event ->
                            androidx.compose.runtime.key("live_cam_ev_${event.uniqueKey()}") {
                                MobileEventCard(
                                    event = event,
                                    cameraName = camera.name,
                                    isListView = true,
                                    enableSharedElement = false,
                                    onClick = { onEventClick(event) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraLiveQuickActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.appColors.iconDefault,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    val shape = remember(spacing.radiusSmallMedium) { RoundedCornerShape(spacing.radiusSmallMedium) }

    val targetBg = if (isSelected) {
        colors.accent.copy(alpha = if (colors.isDark) 0.22f else 0.11f)
    } else {
        colors.controlBg
    }
    val targetIconTint = if (isSelected) colors.activeContent else tint
    val targetLabelColor = if (isSelected) colors.activeContent else colors.textTitle

    val bgColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 180),
        label = "liveQuickActionTileBg"
    )
    val iconTint by animateColorAsState(
        targetValue = targetIconTint,
        animationSpec = tween(durationMillis = 180),
        label = "liveQuickActionTileIconTint"
    )
    val labelColor by animateColorAsState(
        targetValue = targetLabelColor,
        animationSpec = tween(durationMillis = 180),
        label = "liveQuickActionTileLabelColor"
    )

    Column(
        modifier = modifier
            .heightIn(min = spacing.space56)
            .clip(shape)
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = spacing.space6, vertical = spacing.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = iconTint,
            modifier = Modifier.size(spacing.iconSmallMedium)
        )
        Spacer(modifier = Modifier.height(spacing.space5))
        Text(
            text = label,
            style = MaterialTheme.typography.caption,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CameraEventsTabContent(
    uiState: MonitorUiState,
    cameraName: String,
    isTabVisible: Boolean,
    listState: LazyListState,
    bottomClearance: androidx.compose.ui.unit.Dp,
    onApplyEventFilters: (TimeFilter, String?) -> Unit,
    onResetEventFilters: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onEventClick: (EventData) -> Unit,
    modifier: Modifier = Modifier
) {
    val isEn = rememberIsEnglish()
    val spacing = MaterialTheme.spacing

    val cameraEventFilterChips = remember(
        uiState.cameraEventTimeFilter,
        uiState.cameraEventCustomStartMs,
        uiState.cameraEventCustomEndMs,
        uiState.cameraEventCustomRangeFromMs,
        uiState.cameraEventCustomRangeToMs,
        uiState.cameraEventAiType,
        isEn
    ) {
        buildList {
            if (uiState.cameraEventTimeFilter != TimeFilter.TODAY) {
                add(
                    ActiveFilterChipItem(
                        key = "cam_time_${uiState.cameraEventTimeFilter.name}_${uiState.cameraEventCustomStartMs}_${uiState.cameraEventCustomRangeFromMs}_${uiState.cameraEventCustomRangeToMs}",
                        label = formatCameraEventTimeFilterLabel(uiState, isEn),
                        onRemove = { onApplyEventFilters(TimeFilter.TODAY, uiState.cameraEventAiType) }
                    )
                )
            }
            uiState.cameraEventAiType?.let { aiType ->
                val aiLabel = AiTypeHelper.activeModules.find { it.sensorType == aiType }?.let {
                    if (isEn) it.labelEn else it.labelVi
                } ?: AiTypeHelper.getTypeName(aiType, isEn)
                add(
                    ActiveFilterChipItem(
                        key = "cam_ai_$aiType",
                        label = aiLabel,
                        onRemove = { onApplyEventFilters(uiState.cameraEventTimeFilter, null) }
                    )
                )
            }
        }
    }

    val shouldLoadMore by remember(listState) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 1 && lastVisibleIndex >= totalItems - CAMERA_EVENT_LOAD_MORE_THRESHOLD
        }
    }

    LaunchedEffect(isTabVisible, shouldLoadMore, uiState.cameraEvents.size, uiState.hasMoreCameraEvents) {
        if (isTabVisible &&
            (shouldLoadMore || uiState.cameraEvents.size in 1..CAMERA_EVENT_AUTO_FILL_MAX) &&
            uiState.hasMoreCameraEvents &&
            !uiState.isLoadingCameraEvents &&
            !uiState.isPaginatingCameraEvents
        ) {
            onLoadMore()
        }
    }

    Column(modifier = modifier) {
        ActiveFilterChipsRow(
            chips = cameraEventFilterChips,
            onClearAll = onResetEventFilters,
            modifier = Modifier.padding(top = spacing.space6)
        )

        PullToRefreshBox(
            isRefreshing = uiState.isRefreshingCameraEvents,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = spacing.space8, bottom = bottomClearance),
                verticalArrangement = Arrangement.spacedBy(spacing.space10)
            ) {
                if (uiState.isLoadingCameraEvents && uiState.cameraEvents.isEmpty()) {
                    item(key = "cam_event_loading", contentType = "state") {
                        EventCardSkeletonList(
                            isListView = true,
                            count = 4,
                            animate = isTabVisible
                        )
                    }
                } else if (uiState.cameraEvents.isEmpty()) {
                    item(key = "cam_event_empty", contentType = "state") {
                        Box(
                            modifier = Modifier.fillParentMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CommonEmptyState(
                                text = stringResource(id = R.string.event_empty_state),
                                subtitle = if (uiState.hasActiveCameraEventFilter) {
                                    if (isEn) "Try clearing the active filters" else "Thử xóa bộ lọc đang áp dụng"
                                } else {
                                    null
                                },
                                actionLabel = if (uiState.hasActiveCameraEventFilter) {
                                    if (isEn) "Clear filters" else "Xóa bộ lọc"
                                } else {
                                    null
                                },
                                onAction = if (uiState.hasActiveCameraEventFilter) onResetEventFilters else null
                            )
                        }
                    }
                } else {
                    items(
                        items = uiState.cameraEvents,
                        key = { event -> "cam_ev_${event.uniqueKey()}" },
                        contentType = { "cam_event_card" }
                    ) { event ->
                        Box(modifier = Modifier.padding(horizontal = spacing.space10)) {
                            MobileEventCard(
                                event = event,
                                cameraName = cameraName,
                                isListView = true,
                                enableSharedElement = false,
                                onClick = { onEventClick(event) }
                            )
                        }
                    }

                    if (uiState.isPaginatingCameraEvents) {
                        item(key = "cam_event_paging", contentType = "paging") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(spacing.space16),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isTabVisible) {
                                    WaveDotsLoading(
                                        dotSize = spacing.space6,
                                        dotColor = MaterialTheme.appColors.accent,
                                        maxOffset = spacing.space6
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

private val DayDisplayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.getDefault())
private val TimeOnlyFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", Locale.getDefault())
private val DateTimeFormatterFull: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy", Locale.getDefault())
private val ShortDateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm", Locale.getDefault())

private fun formatCameraEventTimeFilterLabel(uiState: MonitorUiState, isEn: Boolean): String {
    return when (val filter = uiState.cameraEventTimeFilter) {
        TimeFilter.CUSTOM_DATE -> {
            val prefix = if (isEn) filter.titleEn else filter.title
            val startMs = uiState.cameraEventCustomStartMs.takeIf { it > 0L } ?: TimeFilter.customDateStartMs
            val formatted = Instant.ofEpochMilli(startMs).atZone(ZoneId.systemDefault()).format(DayDisplayFormatter)
            "$prefix ($formatted)"
        }
        TimeFilter.CUSTOM_RANGE -> {
            val fromMs = uiState.cameraEventCustomRangeFromMs.takeIf { it > 0L } ?: TimeFilter.customRangeFromMs
            val toMs = uiState.cameraEventCustomRangeToMs.takeIf { it > 0L } ?: TimeFilter.customRangeToMs
            val zone = ZoneId.systemDefault()
            val fromStr = Instant.ofEpochMilli(fromMs).atZone(zone).format(ShortDateTimeFormatter)
            val toStr = Instant.ofEpochMilli(toMs).atZone(zone).format(ShortDateTimeFormatter)
            "$fromStr - $toStr"
        }
        else -> TimeFilter.formatDisplayLabel(filter, isEn)
    }
}

private fun formatPlaybackDayLabel(dateKey: String, isEn: Boolean): String {
    val targetDate = try {
        LocalDate.parse(dateKey)
    } catch (_: Exception) {
        return dateKey
    }
    val today = LocalDate.now()
    return when {
        targetDate == today -> if (isEn) "Today" else "Hôm nay"
        targetDate == today.minusDays(1) -> if (isEn) "Yesterday" else "Hôm qua"
        else -> targetDate.format(DayDisplayFormatter)
    }
}

private fun formatPlaybackTimeOnly(timeStr: String): String {
    val millis = parseVideoQueryTime(timeStr) ?: return timeStr
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(TimeOnlyFormatter)
}

private fun formatPlaybackDateTime(timeStr: String): String {
    val millis = parseVideoQueryTime(timeStr) ?: return timeStr
    return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatterFull)
}

@Composable
private fun LandscapeFullscreenHandler(
    activity: Activity?,
    onExit: () -> Unit
) {
    DisposableEffect(Unit) {
        val originalOrientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        val window = activity?.window
        val insetsController = window?.let {
            WindowCompat.getInsetsController(it, it.decorView)
        }

        if (insetsController != null) {
            insetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            insetsController.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            activity?.requestedOrientation =
                originalOrientation ?: ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    BackHandler {
        onExit()
    }
}

private fun restoreSystemOrientationAndBars(activity: Activity?) {
    val window = activity?.window
    val insetsController = window?.let {
        WindowCompat.getInsetsController(it, it.decorView)
    }
    insetsController?.show(WindowInsetsCompat.Type.systemBars())
}

@Composable
private fun CameraQuickFilterRow(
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
private fun MobileCameraSnapshotCard(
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.space8),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(spacing.iconButton)
                            .clip(CircleShape)
                            .background(colors.controlBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isOffline) LucideIcons.VideoOff else LucideIcons.ImageOff,
                            contentDescription = null,
                            tint = noImageTint,
                            modifier = Modifier.size(spacing.iconSmallMedium)
                        )
                    }
                    Spacer(modifier = Modifier.height(spacing.space5))
                    Text(
                        text = if (isEn) "No preview" else "Chưa có ảnh",
                        style = MaterialTheme.typography.micro,
                        fontWeight = FontWeight.Medium,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
private fun MobileGroupFilterBottomSheet(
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

    // Đồng bộ camera_fit_ratio_${camId} ('contain' / 'cover') từ LiveVideoView.vue mà không chặn Main thread bằng SharedPreferences trên Frame 0
    val ratioCamId = selectedCamera.camera.id
    val ratioScope = rememberCoroutineScope()
    var isOriginalRatio by remember(ratioCamId) {
        mutableStateOf(cameraFitRatioCache[ratioCamId] ?: false)
    }
    LaunchedEffect(ratioCamId, context) {
        val cached = cameraFitRatioCache[ratioCamId]
        if (cached != null) {
            isOriginalRatio = cached
        } else {
            val loaded = withContext(Dispatchers.IO) {
                val prefs = context.applicationContext.getSharedPreferences("tenli_camera_prefs", Context.MODE_PRIVATE)
                val isContain = prefs.getString("camera_fit_ratio_$ratioCamId", "cover") == "contain"
                cameraFitRatioCache[ratioCamId] = isContain
                isContain
            }
            isOriginalRatio = loaded
        }
    }
    val toggleAspectRatio: () -> Unit = remember(ratioCamId, context, ratioScope) {
        {
            val next = !isOriginalRatio
            isOriginalRatio = next
            cameraFitRatioCache[ratioCamId] = next
            val appCtx = context.applicationContext
            ratioScope.launch(Dispatchers.IO) {
                appCtx.getSharedPreferences("tenli_camera_prefs", Context.MODE_PRIVATE)
                    .edit()
                    .putString("camera_fit_ratio_$ratioCamId", if (next) "contain" else "cover")
                    .apply()
            }
        }
    }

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
                    CommonEmptyState(text = errorMsg)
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
