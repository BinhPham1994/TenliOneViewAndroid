package com.tenli.oneview.ui.features.monitor

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenli.oneview.R
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.ui.component.CameraGridSkeleton
import com.tenli.oneview.ui.component.CommonEmptyState
import com.tenli.oneview.ui.component.MobileTopActionButton
import com.tenli.oneview.ui.component.MobileTopBar
import com.tenli.oneview.ui.component.MobileTopPopupManager
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

internal const val LIVE_STAGE_ASPECT_RATIO = 16f / 9f
internal const val SNAPSHOT_CARD_WIDTH_PX = 420
internal const val SNAPSHOT_CARD_HEIGHT_PX = 236
internal const val LIVE_STAGE_SNAPSHOT_WIDTH_PX = 1280
internal const val LIVE_STAGE_SNAPSHOT_HEIGHT_PX = 720
internal const val LIVE_PAGE_ENTER_DURATION_MS = 260
internal const val LIVE_PAGE_EXIT_DURATION_MS = 230
internal val LivePageEnterEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
internal val LivePageExitEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
internal val LiveSheetDismissTravelDistance = 950.dp
internal val LiveSheetPreConsumeVerticalSlop = 5.dp
internal val LiveSheetVerticalLockSlop = 14.dp
internal const val LIVE_SHEET_DRAG_RESISTANCE = 0.9f
internal const val LIVE_SHEET_DRAGGED_THRESHOLD_PX = 2f
internal const val LIVE_SHEET_DISMISS_DISTANCE_DP = 85f
internal const val LIVE_SHEET_DISMISS_FLICK_DISTANCE_DP = 42f
internal const val LIVE_SHEET_DISMISS_FLICK_VELOCITY_DP_PER_MS = 0.45f
internal const val LIVE_SHEET_DISMISS_FLICK_MAX_MS = 400L
internal const val LIVE_SHEET_SCRIM_MAX_ALPHA = 0.45f
internal val GroupFilterSheetMaxHeight = 520.dp
internal val GroupFilterEmptyHeight = 160.dp
internal val GroupRowBaseHeight = 38.dp

internal class CacheKeyHolder(var key: String? = null)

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

    val hasAvailableCameras = uiState.hasAvailableCameras
    val totalFilteredCamerasCount = uiState.totalFilteredCamerasCount
    val groupTreeRows = uiState.groupTreeRows
    val pagedCameraItems = uiState.pagedCameraItems
    val currentPagedCameraItems by rememberUpdatedState(pagedCameraItems)

    val sheetTitle = if (isEn) "Filter camera groups" else "Lọc nhóm camera"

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
