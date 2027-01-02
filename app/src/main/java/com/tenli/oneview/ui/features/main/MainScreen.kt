package com.tenli.oneview.ui.features.main

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tenli.oneview.BuildConfig
import com.tenli.oneview.R
import com.tenli.oneview.main.CallPermissionStep
import com.tenli.oneview.main.CallPermissionStepSheet
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.ui.component.IconBadge
import com.tenli.oneview.ui.component.LocalMobileOverlayHost
import com.tenli.oneview.ui.component.MobileNativeBottomSheet
import com.tenli.oneview.ui.component.MobileOverlayHostState
import com.tenli.oneview.ui.component.MobileSectionHeader
import com.tenli.oneview.ui.component.MobileTopBar
import com.tenli.oneview.ui.component.MobileTopPopupManager
import com.tenli.oneview.ui.component.SheetActionButtons
import com.tenli.oneview.ui.component.WaveDotsLoading
import com.tenli.oneview.ui.component.rememberIsEnglish
import com.tenli.oneview.ui.features.dashboard.AiDashboardScreen
import com.tenli.oneview.ui.features.dashboard.AiDashboardViewModel
import com.tenli.oneview.ui.features.event.EventScreen
import com.tenli.oneview.ui.features.event.EventViewModel
import com.tenli.oneview.ui.features.home.CustomTimeBounds
import com.tenli.oneview.ui.features.home.HomeScreen
import com.tenli.oneview.ui.features.home.HomeViewModel
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.features.monitor.CameraQuickFilter
import com.tenli.oneview.ui.features.monitor.MonitorLiveCameraOverlay
import com.tenli.oneview.ui.features.monitor.MonitorScreen
import com.tenli.oneview.ui.features.monitor.MonitorViewModel
import com.tenli.oneview.ui.theme.LucideIcons
import com.tenli.oneview.ui.theme.Slate300
import com.tenli.oneview.ui.theme.Slate500
import com.tenli.oneview.ui.theme.ThemeManager
import com.tenli.oneview.ui.theme.appColors
import com.tenli.oneview.ui.theme.spacing
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.ui.utils.LocaleManager
import com.tenli.oneview.ui.utils.TrackTopItemSizesEffect
import com.tenli.oneview.ui.utils.TrackTopRowSizesEffect
import com.tenli.oneview.ui.utils.createTopItemSizeCache
import com.tenli.oneview.ui.utils.smoothScrollToTop
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

private val OrderedMainTabs = listOf(
    MainTab.Home,
    MainTab.Event,
    MainTab.Dashboard,
    MainTab.Monitor,
    MainTab.Setting
)

// --- Animation (cubic-bezier khớp tenli-oneview MobileLayout.vue / MobileNotificationConfigModal.vue) ---
private const val TAB_SWITCH_DURATION_MS = 250
private val TabSwitchEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val TabSwitchAnimSpec = tween<Float>(durationMillis = TAB_SWITCH_DURATION_MS, easing = TabSwitchEasing)
private const val PAGE_ENTER_DURATION_MS = 280
private const val PAGE_EXIT_DURATION_MS = 240
private val PageEnterEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private val PageExitEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

// --- Ngưỡng cử chỉ vuốt chuyển tab (khớp MobileLayout.vue) ---
/** Bỏ qua chạm sát mép trái/phải để nhường cử chỉ Back hệ thống */
private val SwipeEdgeBuffer = 20.dp
/** Bỏ qua vùng thanh điều hướng dưới cùng (bao gồm nút "Điều hành" nhô cao ở giữa) */
private val SwipeBottomNavExclusion = 116.dp
/** Khoảng di chuyển tối thiểu để khóa hướng (ngang/dọc) */
private val SwipeDirectionLockThreshold = 8.dp
private val SwipeMinFlickDistance = 26.dp
private const val SWIPE_MIN_FLICK_VELOCITY_DP_PER_MS = 0.25f
private const val SWIPE_HORIZONTAL_DOMINANCE = 1.45f

// --- Cuộn về đầu danh sách ---
private const val SCROLL_TO_TOP_JUMP_THRESHOLD = 12
private const val SCROLL_TO_TOP_JUMP_TARGET = 8
private const val EXIT_BACK_CONFIRM_WINDOW_MS = 5000L

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory),
    onLogoutRequest: () -> Unit,
    isOverlayCovered: Boolean = false,
    onNavigateToEventDetail: (Int) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val visibleMainTabs = remember(uiState.canAccessEvents, uiState.canAccessLiveStream) {
        buildList {
            add(MainTab.Home)
            if (uiState.canAccessEvents) add(MainTab.Event)
            if (uiState.canAccessEvents) add(MainTab.Dashboard)
            if (uiState.canAccessLiveStream) add(MainTab.Monitor)
            add(MainTab.Setting)
        }
    }
    val visibleMainTabsState by rememberUpdatedState(visibleMainTabs)

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val saveableStateHolder = rememberSaveableStateHolder()
    var showBottomBar by remember { mutableStateOf(true) }
    val bottomBarScrollState = rememberScrollHideBottomBarState()
    var showNotificationConfigPage by remember { mutableStateOf(false) }
    var showAboutPage by remember { mutableStateOf(false) }
    var showProductShowcasePage by remember { mutableStateOf(false) }
    var isLiveCameraPageOpen by remember { mutableStateOf(false) }
    var isLiveCameraSheetRevealing by remember { mutableStateOf(false) }
    val overlayHostState = remember { MobileOverlayHostState() }

    LaunchedEffect(visibleMainTabs, uiState.currentTab) {
        if (uiState.currentTab !in visibleMainTabs) {
            viewModel.onTabSelected(MainTab.Home)
        }
    }

    // Cache window gọn (0.35x phía trước, 1.0x phía sau): prefetch vừa đủ 1-2 hàng bài AI kế tiếp mà không tạo
    // cơn bão subcompose + giải mã 10+ ảnh đồng thời khi cuộn dọc, đồng thời giữ sẵn màn phía trên khi kéo lên.
    val homeCacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 0.35f, behindFraction = 1.0f) }
    val homeListState = rememberLazyListState(cacheWindow = homeCacheWindow)
    val monitorGridState: LazyGridState = rememberLazyGridState()
    val eventListState = rememberLazyListState()
    val dashboardListState = rememberLazyListState()
    val settingListState = rememberLazyListState()

    val homeTopSizes = remember { createTopItemSizeCache() }
    val eventTopSizes = remember { createTopItemSizeCache() }
    val dashboardTopSizes = remember { createTopItemSizeCache() }
    val settingTopSizes = remember { createTopItemSizeCache() }
    val monitorTopRowSizes = remember { createTopItemSizeCache() }

    TrackTopItemSizesEffect(homeListState, homeTopSizes)
    TrackTopItemSizesEffect(eventListState, eventTopSizes)
    TrackTopItemSizesEffect(dashboardListState, dashboardTopSizes)
    TrackTopItemSizesEffect(settingListState, settingTopSizes)
    TrackTopRowSizesEffect(monitorGridState, monitorTopRowSizes)

    // Keep-Alive (<keep-alive>) state + simultaneous edge-to-edge GPU slide animation.
    // Chỉ khởi tạo tab khi người dùng thực sự chuyển tới tab đó lần đầu (dữ liệu cache đã được pre-warm vào RAM
    // từ TenliApp.onCreate nên mở tab lần đầu vẫn đạt 0ms blank flash mà không tốn mạng/pin chạy ngầm).
    val homeViewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
    var mountedTabs by remember { mutableStateOf(setOf(uiState.currentTab)) }

    var activeTab by remember { mutableStateOf(uiState.currentTab) }
    var outgoingTab by remember { mutableStateOf<MainTab?>(null) }
    var partnerSide by remember { mutableIntStateOf(1) }
    var isDraggingTab by remember { mutableStateOf(false) }
    var dragOffsetFraction by remember { mutableFloatStateOf(0f) }
    val activeOffsetFraction = remember { Animatable(0f) }

    LaunchedEffect(uiState.currentTab, visibleMainTabs) {
        val targetTab = uiState.currentTab
        bottomBarScrollState.show(resetDepth = true)
        if (targetTab !in mountedTabs) {
            mountedTabs = mountedTabs + targetTab
        }
        if (targetTab != MainTab.Monitor) {
            showBottomBar = true
        }
        if (targetTab != MainTab.Setting) {
            showNotificationConfigPage = false
            showAboutPage = false
            showProductShowcasePage = false
        }

        // Chỉ chạy hiệu ứng chuyển tab tự động khi bấm thanh điều hướng dưới / nút Back (targetTab != activeTab).
        // Nếu người dùng vừa vuốt tay sang targetTab thì pointerInput đã tự khởi chạy animation settle ở ngay Frame 0.
        if (targetTab != activeTab) {
            val fromIdx = OrderedMainTabs.indexOf(activeTab)
            val toIdx = OrderedMainTabs.indexOf(targetTab)
            val dir = if (toIdx >= fromIdx) 1 else -1
            outgoingTab = activeTab
            activeTab = targetTab
            partnerSide = -dir
            isDraggingTab = false
            activeOffsetFraction.snapTo(dir.toFloat())
            activeOffsetFraction.animateTo(targetValue = 0f, animationSpec = TabSwitchAnimSpec)
            if (!isDraggingTab) {
                outgoingTab = null
            }
        }

        // Chỉ pre-mount các tab lân cận khi người dùng thực sự đứng yên liên tục ít nhất 2.5s (không đang cuộn / vuốt),
        // tuyệt đối không dựng EventScreen / MonitorScreen chen ngang vào thao tác cuộn Trang chủ ngay lúc mới mở app.
        // Nếu người dùng bấm hoặc vuốt ngang sớm hơn, switchToTab / pointerInput tự mount tab đích ngay ở Frame 0.
        suspend fun awaitUserIdle(idleMs: Long) {
            while (true) {
                snapshotFlow {
                    !homeListState.isScrollInProgress &&
                        !eventListState.isScrollInProgress &&
                        !dashboardListState.isScrollInProgress &&
                        !monitorGridState.isScrollInProgress &&
                        !isDraggingTab
                }.first { it }
                val resumedScrolling = withTimeoutOrNull(idleMs) {
                    snapshotFlow {
                        homeListState.isScrollInProgress ||
                            eventListState.isScrollInProgress ||
                            dashboardListState.isScrollInProgress ||
                            monitorGridState.isScrollInProgress ||
                            isDraggingTab
                    }.first { it }
                } != null
                if (!resumedScrolling) return
            }
        }

        val currIdx = visibleMainTabs.indexOf(targetTab)
        if (currIdx != -1) {
            val neighbors = buildSet {
                visibleMainTabs.getOrNull(currIdx - 1)?.let { add(it) }
                visibleMainTabs.getOrNull(currIdx + 1)?.let { add(it) }
            }
            if (!mountedTabs.containsAll(neighbors)) {
                awaitUserIdle(2500L)
                mountedTabs = mountedTabs + neighbors
            }
        }
        if (!mountedTabs.containsAll(visibleMainTabs)) {
            awaitUserIdle(2500L)
            mountedTabs = mountedTabs + visibleMainTabs
        }
    }

    val currentOnLogoutRequest by rememberUpdatedState(onLogoutRequest)
    LaunchedEffect(viewModel) {
        viewModel.event.collect { event ->
            when (event) {
                MainEvent.Logout -> currentOnLogoutRequest()
            }
        }
    }

    val currentTabState by rememberUpdatedState(uiState.currentTab)
    val showBottomBarState by rememberUpdatedState(showBottomBar)
    val isBottomBarScrollVisibleState by rememberUpdatedState(bottomBarScrollState.isVisible)
    val showNotificationConfigPageState by rememberUpdatedState(showNotificationConfigPage)

    // Đảm bảo thanh menu dưới luôn hiện lại khi kéo chuyển tab hoặc khi danh sách tab hiện tại quay về đỉnh / rỗng
    LaunchedEffect(isDraggingTab) {
        if (isDraggingTab) {
            bottomBarScrollState.show()
        }
    }
    LaunchedEffect(uiState.currentTab) {
        snapshotFlow {
            when (uiState.currentTab) {
                MainTab.Home -> homeListState.canScrollBackward
                MainTab.Event -> eventListState.canScrollBackward
                MainTab.Dashboard -> dashboardListState.canScrollBackward
                MainTab.Monitor -> monitorGridState.canScrollBackward
                MainTab.Setting -> settingListState.canScrollBackward
            }
        }
            .distinctUntilChanged()
            .collect { canScrollBackward ->
                if (!canScrollBackward) {
                    bottomBarScrollState.show(resetDepth = true)
                }
            }
    }
    val showAboutPageState by rememberUpdatedState(showAboutPage)
    val showProductShowcasePageState by rememberUpdatedState(showProductShowcasePage)
    val isLiveCameraPageOpenState by rememberUpdatedState(isLiveCameraPageOpen)

    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleStarted by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner, viewModel) {
        val initialStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        isLifecycleStarted = initialStarted
        viewModel.setAppForeground(initialStarted)
        val observer = LifecycleEventObserver { _, _ ->
            val started = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
            isLifecycleStarted = started
            viewModel.setAppForeground(started)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isScreenUncovered = isLifecycleStarted &&
        !showNotificationConfigPage &&
        !showAboutPage &&
        !showProductShowcasePage &&
        !isOverlayCovered
    val isHomeActive = uiState.currentTab == MainTab.Home && isScreenUncovered
    val isEventActive = uiState.currentTab == MainTab.Event && isScreenUncovered
    val isDashboardActive = uiState.currentTab == MainTab.Dashboard && isScreenUncovered
    val isMonitorActive = uiState.currentTab == MainTab.Monitor && isScreenUncovered

    LaunchedEffect(isHomeActive) {
        homeViewModel.setHomeTabActive(isHomeActive)
    }

    // Khi mở màn Chi tiết sự kiện (hoặc màn phủ toàn màn hình khác), khôi phục sẵn trạng thái hiện menu bottom
    // trong lúc MainScreen đang bị che phủ để khi đóng / vuốt xuống là menu bottom hiển thị lại ngay lập tức.
    LaunchedEffect(
        isOverlayCovered,
        isLiveCameraPageOpen,
        showNotificationConfigPage,
        showAboutPage,
        showProductShowcasePage
    ) {
        if (isOverlayCovered ||
            isLiveCameraPageOpen ||
            showNotificationConfigPage ||
            showAboutPage ||
            showProductShowcasePage
        ) {
            bottomBarScrollState.show()
        }
    }

    // Callback ổn định (không tạo lambda mới mỗi lần recompose -> các tab con được skip)
    val currentOnNavigateToEventDetail by rememberUpdatedState(onNavigateToEventDetail)
    val onEventIdClick: (Int) -> Unit = remember { { id: Int -> currentOnNavigateToEventDetail(id) } }
    val onHomeEventClick: (String) -> Unit = remember {
        { eventId: String -> eventId.toIntOrNull()?.let { currentOnNavigateToEventDetail(it) } }
    }
    val onMonitorFullscreenChange: (Boolean) -> Unit = remember { { isFullscreen: Boolean -> showBottomBar = !isFullscreen } }
    val onLiveCameraPageOpenChange: (Boolean) -> Unit = remember {
        { isOpen: Boolean ->
            isLiveCameraPageOpen = isOpen
            if (!isOpen) {
                isLiveCameraSheetRevealing = false
            }
        }
    }
    val onLiveCameraSheetRevealingChange: (Boolean) -> Unit = remember {
        { revealing: Boolean -> isLiveCameraSheetRevealing = revealing }
    }
    val onLogoutClick: () -> Unit = remember(viewModel) { { viewModel.logout() } }
    val onOpenNotificationConfig: () -> Unit = remember(viewModel) {
        {
            viewModel.loadNotificationConfig()
            showNotificationConfigPage = true
        }
    }
    val onCloseNotificationConfig: () -> Unit = remember { { showNotificationConfigPage = false } }
    val onOpenAbout: () -> Unit = remember { { showAboutPage = true } }
    val onCloseAbout: () -> Unit = remember { { showAboutPage = false } }
    val onOpenProductShowcase: () -> Unit = remember { { showProductShowcasePage = true } }
    val onCloseProductShowcase: () -> Unit = remember { { showProductShowcasePage = false } }

    val activeScrollJobHolder = remember { arrayOfNulls<Job>(1) }
    val activeScrollTabHolder = remember { arrayOfNulls<MainTab>(1) }

    val scrollTabToTop: (MainTab) -> Unit = remember(scope, haptic) {
        { targetTab: MainTab ->
            if (activeScrollJobHolder[0]?.isActive != true || activeScrollTabHolder[0] != targetTab) {
                activeScrollJobHolder[0]?.cancel()
                activeScrollTabHolder[0] = targetTab
                activeScrollJobHolder[0] = scope.launch {
                    if (targetTab == MainTab.Monitor) {
                        if (monitorGridState.firstVisibleItemIndex > 0 || monitorGridState.firstVisibleItemScrollOffset > 0) {
                            try {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } catch (_: Exception) {
                            }
                            monitorGridState.smoothScrollToTop(
                                knownTopRowSizes = monitorTopRowSizes
                            )
                        }
                        return@launch
                    }

                    val (targetListState, knownSizes) = when (targetTab) {
                        MainTab.Home -> homeListState to homeTopSizes
                        MainTab.Event -> eventListState to eventTopSizes
                        MainTab.Dashboard -> dashboardListState to dashboardTopSizes
                        MainTab.Setting -> settingListState to settingTopSizes
                        MainTab.Monitor -> eventListState to eventTopSizes
                    }
                    if (targetListState.firstVisibleItemIndex > 0 || targetListState.firstVisibleItemScrollOffset > 0) {
                        try {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        } catch (_: Exception) {
                        }
                        targetListState.smoothScrollToTop(
                            knownTopSizes = knownSizes,
                            jumpThreshold = SCROLL_TO_TOP_JUMP_THRESHOLD,
                            jumpTarget = SCROLL_TO_TOP_JUMP_TARGET
                        )
                    }
                }
            }
        }
    }

    val switchToTab: (MainTab, Boolean) -> Unit = remember(viewModel, haptic, scrollTabToTop) {
        { targetTab: MainTab, withHaptic: Boolean ->
            if (targetTab != currentTabState) {
                showBottomBar = true
                if (withHaptic) {
                    try {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    } catch (_: Exception) {
                    }
                }
                viewModel.onTabSelected(targetTab)
            } else {
                scrollTabToTop(targetTab)
            }
        }
    }
    val onBottomTabClick: (MainTab) -> Unit = remember(switchToTab) { { tab: MainTab -> switchToTab(tab, false) } }

    // Khi đang ở tab khác Trang chủ (Sự kiện, Trực tiếp, Cài đặt), ấn Back sẽ quay về tab Trang chủ trước
    BackHandler(
        enabled = uiState.currentTab != MainTab.Home &&
            showBottomBar &&
            !showNotificationConfigPage &&
            !showAboutPage &&
            !showProductShowcasePage &&
            !isLiveCameraPageOpen
    ) {
        switchToTab(MainTab.Home, false)
    }

    // Khi đang ở Trang chủ, ấn Back lần 1 hiện thông báo xác nhận; ấn Back lần 2 trong 5 giây để thoát app
    val isEn = rememberIsEnglish()
    var exitConfirmPending by remember { mutableStateOf(false) }
    val isHomeExitBackEnabled = isHomeActive &&
        showBottomBar &&
        !isLiveCameraPageOpen &&
        !overlayHostState.hasOverlays

    LaunchedEffect(exitConfirmPending) {
        if (exitConfirmPending) {
            delay(EXIT_BACK_CONFIRM_WINDOW_MS)
            exitConfirmPending = false
        }
    }

    LaunchedEffect(isHomeExitBackEnabled) {
        if (!isHomeExitBackEnabled && exitConfirmPending) {
            exitConfirmPending = false
            MobileTopPopupManager.dismiss()
        }
    }

    BackHandler(enabled = isHomeExitBackEnabled && !exitConfirmPending) {
        exitConfirmPending = true
        MobileTopPopupManager.info(
            text = if (isEn) "Press back again to exit" else "Ấn Back thêm 1 lần nữa để thoát",
            durationMs = EXIT_BACK_CONFIRM_WINDOW_MS
        )
    }

    // Khi đang mở màn hình Cấu hình thông báo, Giới thiệu hoặc Có thể bạn quan tâm, ấn Back sẽ trượt đóng màn hình này
    BackHandler(enabled = showNotificationConfigPage) {
        showNotificationConfigPage = false
    }
    BackHandler(enabled = showAboutPage) {
        showAboutPage = false
    }
    BackHandler(enabled = showProductShowcasePage) {
        showProductShowcasePage = false
    }

    val colors = MaterialTheme.appColors
    val spacing = MaterialTheme.spacing
    // Các vùng cuộn ngang riêng trên Trang chủ (Carousel sự kiện gần đây & từng hàng bài AI) — lưu LayoutCoordinates
    // qua onPlaced (0 boundsInRoot() khi đang cuộn) và chỉ tính boundsInRoot() duy nhất 1 lần lúc chạm ngón tay xuống.
    val mainRootTopLeftHolder = remember { arrayOf(Offset.Zero) }
    val homeHorizontalExclusionCoords = remember { HashMap<String, LayoutCoordinates>() }
    val onHomeHorizontalSwipeZoneChanged: (String, LayoutCoordinates?) -> Unit = remember {
        { zoneKey, coords ->
            if (coords != null && coords.isAttached) {
                homeHorizontalExclusionCoords[zoneKey] = coords
            } else {
                homeHorizontalExclusionCoords.remove(zoneKey)
            }
        }
    }

    CompositionLocalProvider(LocalMobileOverlayHost provides overlayHostState) {
        Scaffold { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .onPlaced { coords ->
                        mainRootTopLeftHolder[0] = coords.positionInRoot()
                    }
                    .pointerInput(Unit) {
                        val edgeBufferPx = SwipeEdgeBuffer.toPx()
                        val bottomNavExclusionPx = SwipeBottomNavExclusion.toPx()
                        val lockThresholdPx = SwipeDirectionLockThreshold.toPx()
                        val minFlickDistPx = SwipeMinFlickDistance.toPx()

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            val widthPx = size.width.toFloat()
                            val heightPx = size.height.toFloat()
                            val startX = down.position.x
                            val startY = down.position.y
                            val rootOffset = mainRootTopLeftHolder[0]
                            val touchInRoot = Offset(startX + rootOffset.x, startY + rootOffset.y)
                            val isInHomeCarousel =
                                activeTab == MainTab.Home &&
                                    homeHorizontalExclusionCoords.values.any { coords ->
                                        coords.isAttached && coords.boundsInRoot().contains(touchInRoot)
                                    }

                            val isInBottomNavZone = isBottomBarScrollVisibleState &&
                                startY > heightPx - bottomNavExclusionPx

                            // Ignore touches near screen left/right edges for system back gesture,
                            // or in the bottom navigation bar zone, or in Home's horizontal events carousel,
                            // or when video is in fullscreen
                            if (!showBottomBarState ||
                                showNotificationConfigPageState ||
                                showAboutPageState ||
                                showProductShowcasePageState ||
                                isLiveCameraPageOpenState ||
                                overlayHostState.hasOverlays ||
                                isInHomeCarousel ||
                                startX < edgeBufferPx ||
                                startX > widthPx - edgeBufferPx ||
                                isInBottomNavZone
                            ) {
                                return@awaitEachGesture
                            }

                            val startTime = down.uptimeMillis
                            var endTime = startTime
                            var gestureDirection = 0 // 0 = undecided, 1 = horizontal, 2 = vertical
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
                                    if (isDraggingTab) {
                                        val startFrom = dragOffsetFraction
                                        isDraggingTab = false
                                        scope.launch {
                                            activeOffsetFraction.snapTo(startFrom)
                                            activeOffsetFraction.animateTo(0f, TabSwitchAnimSpec)
                                            if (!isDraggingTab) {
                                                outgoingTab = null
                                            }
                                        }
                                    }
                                    gestureDirection = 2
                                    break
                                }
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                endTime = change.uptimeMillis

                                if (change.changedToUpIgnoreConsumed()) {
                                    lastX = change.position.x
                                    lastY = change.position.y
                                    if (gestureDirection == 1) {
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

                                if (gestureDirection == 0) {
                                    if (abs(dx) >= lockThresholdPx || abs(dy) >= lockThresholdPx) {
                                        if (abs(dy) >= abs(dx) || abs(dx) < abs(dy) * SWIPE_HORIZONTAL_DOMINANCE) {
                                            gestureDirection = 2
                                        } else {
                                            gestureDirection = 1
                                            val currentVisibleTabs = visibleMainTabsState
                                            val currIdx = currentVisibleTabs.indexOf(activeTab)
                                            val inFlightOffset =
                                                if (!isDraggingTab && outgoingTab != null) activeOffsetFraction.value else 0f
                                            val canCatchInFlight =
                                                (inFlightOffset > 0.002f && outgoingTab == currentVisibleTabs.getOrNull(currIdx - 1)) ||
                                                    (inFlightOffset < -0.002f && outgoingTab == currentVisibleTabs.getOrNull(currIdx + 1))
                                            dragAnchorX = if (canCatchInFlight) lastX - inFlightOffset * widthPx else lastX
                                            if (canCatchInFlight) {
                                                dragOffsetFraction = inFlightOffset
                                                isDraggingTab = true
                                                scope.launch { activeOffsetFraction.stop() }
                                            }
                                            recentX = lastX
                                            recentTime = endTime
                                            prevRecentX = lastX
                                            prevRecentTime = endTime
                                        }
                                    }
                                }

                                if (gestureDirection == 2) {
                                    // Locked to vertical scrolling -> let child LazyColumn handle it
                                    break
                                } else if (gestureDirection == 1) {
                                    // Consume horizontal drag & di chuyển 2 màn hình tab song song 1:1 theo ngón tay (kiểu Facebook)
                                    change.consume()
                                    val currentVisibleTabs = visibleMainTabsState
                                    val currIdx = currentVisibleTabs.indexOf(activeTab)
                                    val effectiveDx = lastX - dragAnchorX
                                    val rawFraction = if (widthPx > 0f) effectiveDx / widthPx else 0f

                                    if (rawFraction < 0f) {
                                        val nextTab = currentVisibleTabs.getOrNull(currIdx + 1)
                                        if (nextTab != null) {
                                            if (nextTab !in mountedTabs) mountedTabs = mountedTabs + nextTab
                                            outgoingTab = nextTab
                                            partnerSide = 1
                                            dragOffsetFraction = rawFraction.coerceIn(-1f, 0f)
                                            isDraggingTab = true
                                        } else {
                                            outgoingTab = null
                                            dragOffsetFraction = 0f
                                            isDraggingTab = false
                                        }
                                    } else if (rawFraction > 0f) {
                                        val prevTab = currentVisibleTabs.getOrNull(currIdx - 1)
                                        if (prevTab != null) {
                                            if (prevTab !in mountedTabs) mountedTabs = mountedTabs + prevTab
                                            outgoingTab = prevTab
                                            partnerSide = -1
                                            dragOffsetFraction = rawFraction.coerceIn(0f, 1f)
                                            isDraggingTab = true
                                        } else {
                                            outgoingTab = null
                                            dragOffsetFraction = 0f
                                            isDraggingTab = false
                                        }
                                    } else {
                                        dragOffsetFraction = 0f
                                    }
                                }
                            }

                            if (gestureDirection == 1 && isDraggingTab) {
                                val neighborTab = outgoingTab
                                val side = partnerSide
                                val draggedProgress = (-dragOffsetFraction * side).coerceIn(0f, 1f)
                                val usePrevWindow = (endTime - recentTime) < 20L && prevRecentTime < recentTime
                                val refX = if (usePrevWindow) prevRecentX else recentX
                                val refTime = if (usePrevWindow) prevRecentTime else recentTime
                                val dt = (endTime - refTime).coerceAtLeast(1L).toFloat()
                                val velocityX = (lastX - refX).toDp().value / dt
                                val velocityTowardPartner = -velocityX * side
                                val totalAbsX = abs(lastX - startX)

                                val isFlickTowardPartner =
                                    velocityTowardPartner >= SWIPE_MIN_FLICK_VELOCITY_DP_PER_MS &&
                                        totalAbsX >= minFlickDistPx &&
                                        draggedProgress >= 0.03f
                                val isFlickBack = velocityTowardPartner <= -SWIPE_MIN_FLICK_VELOCITY_DP_PER_MS
                                val isDraggedPastThreshold = !isFlickBack && draggedProgress >= 0.26f

                                if (neighborTab != null && (isFlickTowardPartner || isDraggedPastThreshold)) {
                                    val newStartOffset = (dragOffsetFraction + side).coerceIn(-1f, 1f)
                                    val settleDurationMs = (140 + (abs(newStartOffset) * 115f).toInt()).coerceIn(140, 250)
                                    outgoingTab = activeTab
                                    activeTab = neighborTab
                                    partnerSide = -side
                                    dragOffsetFraction = newStartOffset
                                    scope.launch {
                                        activeOffsetFraction.snapTo(newStartOffset)
                                        isDraggingTab = false
                                        activeOffsetFraction.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(durationMillis = settleDurationMs, easing = TabSwitchEasing)
                                        )
                                        if (!isDraggingTab) {
                                            outgoingTab = null
                                        }
                                    }
                                    if (neighborTab != currentTabState) {
                                        switchToTab(neighborTab, true)
                                    }
                                } else {
                                    val startFrom = dragOffsetFraction
                                    val settleDurationMs = (130 + (abs(startFrom) * 120f).toInt()).coerceIn(130, 230)
                                    scope.launch {
                                        activeOffsetFraction.snapTo(startFrom)
                                        isDraggingTab = false
                                        activeOffsetFraction.animateTo(
                                            targetValue = 0f,
                                            animationSpec = tween(durationMillis = settleDurationMs, easing = TabSwitchEasing)
                                        )
                                        if (!isDraggingTab) {
                                            outgoingTab = null
                                        }
                                    }
                                }
                            }
                        }
                    }
            ) {
                val effectiveMountedTabs = remember(mountedTabs, uiState.currentTab) {
                    mountedTabs + uiState.currentTab
                }
                val eventViewModel: EventViewModel? = if (MainTab.Event in effectiveMountedTabs) {
                    viewModel(factory = EventViewModel.Factory)
                } else {
                    null
                }
                val dashboardViewModel: AiDashboardViewModel? = if (MainTab.Dashboard in effectiveMountedTabs) {
                    viewModel(factory = AiDashboardViewModel.Factory)
                } else {
                    null
                }
                val monitorViewModel: MonitorViewModel? = if (MainTab.Monitor in effectiveMountedTabs) {
                    viewModel(factory = MonitorViewModel.Factory)
                } else {
                    null
                }

                var pendingEventNav by remember { mutableStateOf<PendingEventsNav?>(null) }
                var pendingMonitorNav by remember { mutableStateOf<CameraQuickFilter?>(null) }
                var pendingMonitorCamera by remember { mutableStateOf<CameraModel?>(null) }

                LaunchedEffect(eventViewModel, pendingEventNav) {
                    val nav = pendingEventNav
                    if (eventViewModel != null && nav != null) {
                        pendingEventNav = null
                        eventViewModel.applyExternalNavigationFilter(
                            nav.timeFilter, nav.serviceId, nav.aiType, nav.cameraUuid, nav.customBounds
                        )
                        eventListState.scrollToItem(0)
                    }
                }

                LaunchedEffect(monitorViewModel, pendingMonitorNav) {
                    val nav = pendingMonitorNav
                    if (monitorViewModel != null && nav != null) {
                        pendingMonitorNav = null
                        monitorViewModel.applyExternalQuickFilter(nav)
                        monitorGridState.scrollToItem(0)
                    }
                }

                LaunchedEffect(monitorViewModel, pendingMonitorCamera) {
                    val cam = pendingMonitorCamera
                    if (monitorViewModel != null && cam != null) {
                        pendingMonitorCamera = null
                        monitorViewModel.setMonitorTabActive(true)
                        monitorViewModel.openLiveCamera(cam)
                    }
                }

                val currentEventViewModel by rememberUpdatedState(eventViewModel)
                val currentMonitorViewModel by rememberUpdatedState(monitorViewModel)
                val canAccessEventsState by rememberUpdatedState(uiState.canAccessEvents)
                val canAccessLiveStreamState by rememberUpdatedState(uiState.canAccessLiveStream)

                // Khi người dùng xem nhanh từ Trang chủ (vd. bấm vào 1 bài AI ở Phân bố AI) rồi rời khỏi tab Sự kiện / Trực tiếp,
                // đợi hiệu ứng trượt thoát hoàn tất (tab khuất hẳn khỏi màn hình) rồi tự động khôi phục bộ lọc gốc.
                // Đọc activeTab/outgoingTab bên trong snapshotFlow (không đọc trong composition) để đạt 0 recomposition ở Frame 1 khi vuốt ngang.
                LaunchedEffect(Unit) {
                    snapshotFlow {
                        currentTabState == MainTab.Event ||
                            activeTab == MainTab.Event ||
                            outgoingTab == MainTab.Event
                    }
                        .distinctUntilChanged()
                        .collect { isEventTabVisible ->
                            if (!isEventTabVisible) {
                                val evVm = currentEventViewModel
                                if (evVm != null && evVm.clearTemporaryExternalFilter()) {
                                    eventListState.scrollToItem(0)
                                }
                            }
                        }
                }

                LaunchedEffect(Unit) {
                    snapshotFlow {
                        currentTabState == MainTab.Monitor ||
                            activeTab == MainTab.Monitor ||
                            outgoingTab == MainTab.Monitor
                    }
                        .distinctUntilChanged()
                        .collect { isMonitorTabVisible ->
                            if (!isMonitorTabVisible) {
                                val monVm = currentMonitorViewModel
                                if (monVm != null && monVm.clearTemporaryExternalQuickFilter()) {
                                    monitorGridState.scrollToItem(0)
                                }
                            }
                        }
                }

                val onDashboardNavigateToEvents: (TimeFilter, Int?, String?, String?, CustomTimeBounds?) -> Unit = remember(switchToTab, scope) {
                    { timeFilter, serviceId, aiType, cameraUuid, customBounds ->
                        if (canAccessEventsState) {
                            if (MainTab.Event !in mountedTabs) {
                                mountedTabs = mountedTabs + MainTab.Event
                            }
                            val evVm = currentEventViewModel
                            if (evVm != null) {
                                evVm.applyExternalNavigationFilter(timeFilter, serviceId, aiType, cameraUuid, customBounds)
                                scope.launch { eventListState.scrollToItem(0) }
                            } else {
                                pendingEventNav = PendingEventsNav(timeFilter, serviceId, aiType, cameraUuid, customBounds)
                            }
                            switchToTab(MainTab.Event, true)
                        }
                    }
                }

                val onHomeNavigateToEvents: (TimeFilter, Int?, String?, CustomTimeBounds?) -> Unit = remember(onDashboardNavigateToEvents) {
                    { timeFilter, serviceId, aiType, customBounds ->
                        onDashboardNavigateToEvents(timeFilter, serviceId, aiType, null, customBounds)
                    }
                }

                val onHomeNavigateToMonitor: (CameraQuickFilter) -> Unit = remember(switchToTab, scope) {
                    { quickFilter ->
                        if (canAccessLiveStreamState) {
                            if (MainTab.Monitor !in mountedTabs) {
                                mountedTabs = mountedTabs + MainTab.Monitor
                            }
                            val monVm = currentMonitorViewModel
                            if (monVm != null) {
                                monVm.applyExternalQuickFilter(quickFilter)
                                scope.launch { monitorGridState.scrollToItem(0) }
                            } else {
                                pendingMonitorNav = quickFilter
                            }
                            switchToTab(MainTab.Monitor, true)
                        }
                    }
                }

                val onHomeOpenCamera: (CameraModel) -> Unit = remember(switchToTab) {
                    { camera ->
                        if (canAccessLiveStreamState) {
                            if (MainTab.Monitor !in mountedTabs) {
                                mountedTabs = mountedTabs + MainTab.Monitor
                            }
                            switchToTab(MainTab.Monitor, false)
                            val monVm = currentMonitorViewModel
                            if (monVm != null) {
                                monVm.setMonitorTabActive(true)
                                monVm.openLiveCamera(camera)
                            } else {
                                pendingMonitorCamera = camera
                            }
                        }
                    }
                }

                // Keep-Alive (<keep-alive>) Tab Container + Simultaneous Edge-to-Edge Slide Transition
                // Tất cả các tab được pre-measure sẵn 1 lần khi màn hình nghỉ; trong suốt lúc kéo tay và trượt:
                // - 0 recomposition
                // - 0 layout re-measurement
                // - Chỉ chạy khối placement nhẹ 120Hz (tab không hiển thị không được place => hoàn toàn không tốn GPU draw).
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                        .nestedScroll(bottomBarScrollState.nestedScrollConnection)
                        .zIndex(1f)
                ) {
                    OrderedMainTabs.forEach { tab ->
                        if (tab in effectiveMountedTabs) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .layout { measurable, constraints ->
                                        val placeable = measurable.measure(constraints)
                                        layout(placeable.width, placeable.height) {
                                            val currentActive = activeTab
                                            val currentOutgoing = outgoingTab
                                            if (tab == currentActive || tab == currentOutgoing) {
                                                val offsetFraction =
                                                    if (isDraggingTab) dragOffsetFraction else activeOffsetFraction.value
                                                val tabFraction = when (tab) {
                                                    currentActive -> if (currentOutgoing != null) offsetFraction else 0f
                                                    else -> offsetFraction + partnerSide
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
                                saveableStateHolder.SaveableStateProvider(key = tab.route) {
                                    when (tab) {
                                        MainTab.Home -> HomeScreen(
                                            viewModel = homeViewModel,
                                            listState = homeListState,
                                            isTabActive = isHomeActive,
                                            onEventClick = onHomeEventClick,
                                            onNavigateToEvents = onHomeNavigateToEvents,
                                            onNavigateToMonitor = onHomeNavigateToMonitor,
                                            onOpenCamera = onHomeOpenCamera,
                                            onHorizontalSwipeZoneChanged = onHomeHorizontalSwipeZoneChanged
                                        )

                                        MainTab.Event -> {
                                            if (eventViewModel != null) {
                                                LaunchedEffect(isEventActive) {
                                                    eventViewModel.setEventTabActive(isEventActive)
                                                    if (isEventActive) {
                                                        eventViewModel.syncViewModeFromPrefs()
                                                    }
                                                }
                                                EventScreen(
                                                    viewModel = eventViewModel,
                                                    listState = eventListState,
                                                    isTabActive = isEventActive,
                                                    onEventClick = onEventIdClick
                                                )
                                            }
                                        }

                                        MainTab.Dashboard -> {
                                            if (dashboardViewModel != null) {
                                                AiDashboardScreen(
                                                    viewModel = dashboardViewModel,
                                                    listState = dashboardListState,
                                                    isTabActive = isDashboardActive,
                                                    onEventClick = onEventIdClick,
                                                    onNavigateToEvents = onDashboardNavigateToEvents
                                                )
                                            }
                                        }

                                        MainTab.Monitor -> {
                                            if (monitorViewModel != null) {
                                                MonitorScreen(
                                                    viewModel = monitorViewModel,
                                                    gridState = monitorGridState,
                                                    isTabActive = isMonitorActive,
                                                    isLiveOverlayRevealing = isLiveCameraSheetRevealing,
                                                    onEventClick = onEventIdClick,
                                                    onFullscreenChange = onMonitorFullscreenChange
                                                )
                                            }
                                        }

                                        MainTab.Setting -> SettingScreen(
                                            viewModel = viewModel,
                                            listState = settingListState,
                                            onLogoutClick = onLogoutClick,
                                            onOpenNotificationConfig = onOpenNotificationConfig,
                                            onOpenAbout = onOpenAbout,
                                            onOpenProductShowcase = onOpenProductShowcase
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ScrollHideBottomBarContainer(
                    visible = showBottomBar && bottomBarScrollState.isVisible,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .zIndex(10f)
                ) {
                    MainBottomNavigation(
                        currentTab = uiState.currentTab,
                        onTabClick = onBottomTabClick,
                        onScrollToTop = scrollTabToTop,
                        visibleTabs = visibleMainTabs
                    )
                }

                // Full-screen Live Camera Sheet sliding up from bottom & supporting drag-down to dismiss at zIndex(30f)
                // (above MainBottomNavigation at zIndex(10f), matching EventDetailScreen)
                if (monitorViewModel != null) {
                    MonitorLiveCameraOverlay(
                        viewModel = monitorViewModel,
                        isTabActive = isMonitorActive,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(30f),
                        onFullscreenChange = onMonitorFullscreenChange,
                        onLiveScreenOpenChange = onLiveCameraPageOpenChange,
                        onSheetRevealingChange = onLiveCameraSheetRevealingChange,
                        onEventClick = onEventIdClick
                    )
                }

                // Full-screen Notification Configuration Page sliding in from right & sliding out to right (matching MobileNotificationConfigModal.vue)
                AnimatedVisibility(
                    visible = showNotificationConfigPage,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(30f),
                    enter = slideInHorizontally(
                        initialOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(durationMillis = PAGE_ENTER_DURATION_MS, easing = PageEnterEasing)
                    ),
                    exit = slideOutHorizontally(
                        targetOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(durationMillis = PAGE_EXIT_DURATION_MS, easing = PageExitEasing)
                    )
                ) {
                    MobileNotificationConfigScreen(
                        viewModel = viewModel,
                        onBackClick = onCloseNotificationConfig
                    )
                }

                // Full-screen About ("Giới thiệu") Page sliding in from right & sliding out to right
                AnimatedVisibility(
                    visible = showAboutPage,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(30f),
                    enter = slideInHorizontally(
                        initialOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(durationMillis = PAGE_ENTER_DURATION_MS, easing = PageEnterEasing)
                    ),
                    exit = slideOutHorizontally(
                        targetOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(durationMillis = PAGE_EXIT_DURATION_MS, easing = PageExitEasing)
                    )
                ) {
                    MobileAboutScreen(
                        onBackClick = onCloseAbout
                    )
                }

                // Full-screen AI Products Showcase ("Có thể bạn quan tâm") Page sliding in from right & sliding out to right
                AnimatedVisibility(
                    visible = showProductShowcasePage,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(30f),
                    enter = slideInHorizontally(
                        initialOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(durationMillis = PAGE_ENTER_DURATION_MS, easing = PageEnterEasing)
                    ),
                    exit = slideOutHorizontally(
                        targetOffsetX = { fullWidth -> fullWidth },
                        animationSpec = tween(durationMillis = PAGE_EXIT_DURATION_MS, easing = PageExitEasing)
                    )
                ) {
                    AiProductsShowcaseScreen(
                        products = uiState.aiProductCatalog,
                        onBackClick = onCloseProductShowcase
                    )
                }

                // Edge-to-Edge Root Overlay Host (above status bar & bottom navigation bar, in the same Activity window so system bars never turn black)
                if (overlayHostState.hasOverlays) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(50f)
                    ) {
                        overlayHostState.Content()
                    }
                }
            }
        }
    }
}


/** Yêu cầu điều hướng sang tab Sự kiện đang chờ EventViewModel được khởi tạo. */
private data class PendingEventsNav(
    val timeFilter: TimeFilter,
    val serviceId: Int?,
    val aiType: String?,
    val cameraUuid: String?,
    val customBounds: CustomTimeBounds?
)
