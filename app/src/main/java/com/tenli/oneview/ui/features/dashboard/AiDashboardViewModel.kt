package com.tenli.oneview.ui.features.dashboard

import android.app.Application
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tenli.oneview.BuildConfig
import com.tenli.oneview.TenliApp
import com.tenli.oneview.data.local.UserPermissionManager
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.data.repository.DashboardRepository
import com.tenli.oneview.model.network.AIServiceModel
import com.tenli.oneview.model.network.BsProfileGroupModel
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.EventProfileGroupCountModel
import com.tenli.oneview.model.network.Monitor
import com.tenli.oneview.model.network.UniformCountByLabelModel
import com.tenli.oneview.model.network.VehicleCountByPrefixModel
import com.tenli.oneview.model.network.VehicleQuickCountModel
import com.tenli.oneview.model.network.VmsCountOverviewModel
import com.tenli.oneview.model.network.VmsEventCountByCameraModel
import com.tenli.oneview.model.network.VmsEventStatisticalOverTimeModel
import com.tenli.oneview.ui.features.event.EventDescendingComparator
import com.tenli.oneview.ui.features.event.buildCameraNameMap
import com.tenli.oneview.ui.features.event.permittedDistinct
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.theme.BrandAccent
import com.tenli.oneview.ui.theme.ErrorRed
import com.tenli.oneview.ui.theme.InfoSkyDeep
import com.tenli.oneview.ui.theme.OrangeDeep
import com.tenli.oneview.ui.theme.PurpleAccent
import com.tenli.oneview.ui.theme.SuccessGreen
import com.tenli.oneview.ui.theme.WarningOrange
import com.tenli.oneview.ui.utils.AiModuleOption
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.util.safeApiCall
import com.tenli.oneview.util.toUserFriendlyMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

enum class DashboardKpiIcon {
    TOTAL,
    MORNING_PEAK,
    AFTERNOON_PEAK,
    ACTIVE_CAMERAS,
    CAR,
    TRUCK,
    MOTORBIKE,
    USERS,
    STRANGER,
    PERSON_IN,
    PERSON_OUT,
    BALANCE,
    ALERT
}

@Immutable
data class DashboardKpiCardModel(
    val id: String,
    val labelVi: String,
    val labelEn: String,
    val valueVi: String,
    val valueEn: String = valueVi,
    val accentColor: Color,
    val icon: DashboardKpiIcon
)

enum class DashboardTrendMode {
    SINGLE_AREA_LINE,
    DUAL_IN_OUT_BAR
}

@Immutable
data class AiDashboardUiState(
    val isLoading: Boolean = true,
    val isKpiLoading: Boolean = true,
    val isTrendLoading: Boolean = true,
    val isSecondaryChartLoading: Boolean = false,
    val isCameraChartLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val availableModules: List<AiModuleOption> = emptyList(),
    val selectedModule: AiModuleOption? = null,
    val selectedTimeFilter: TimeFilter = TimeFilter.TODAY,
    val customDateStartMs: Long = TimeFilter.customDateStartMs,
    val customDateEndMs: Long = TimeFilter.customDateEndMs,
    val customRangeFromMs: Long = TimeFilter.customRangeFromMs,
    val customRangeToMs: Long = TimeFilter.customRangeToMs,
    val selectedServiceId: Int? = null,
    val aiServices: List<AIServiceModel> = emptyList(),
    val cameraNameMap: Map<String, String> = emptyMap(),
    val moduleEventCountsToday: Map<String, Long> = emptyMap(),
    val kpiCards: List<DashboardKpiCardModel> = emptyList(),
    val trendMode: DashboardTrendMode = DashboardTrendMode.SINGLE_AREA_LINE,
    val trendLabels: List<String> = emptyList(),
    val isHourlyTrend: Boolean = true,
    val primaryTrendValues: List<Int> = emptyList(),
    val secondaryTrendValues: List<Int> = emptyList(),
    val primaryTrendColor: Color = BrandAccent,
    val secondaryTrendColor: Color = OrangeDeep,
    val trendTitleVi: String = "",
    val trendTitleEn: String = "",
    val secondaryChartTitleVi: String = "",
    val secondaryChartTitleEn: String = "",
    val secondaryChartBars: List<DashboardBarEntry> = emptyList(),
    val cameraChartTitleVi: String = "",
    val cameraChartTitleEn: String = "",
    val cameraChartIsDual: Boolean = false,
    val cameraChartBars: List<DashboardBarEntry> = emptyList(),
    val recentEvents: List<EventData> = emptyList()
)

class AiDashboardViewModel(
    application: Application,
    private val dashboardRepository: DashboardRepository
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(AiDashboardUiState())
    val uiState: StateFlow<AiDashboardUiState> = _uiState.asStateFlow()

    private val requestSeq = AtomicLong(0L)
    private var loadJob: Job? = null
    private var monitorsJob: Job? = null
    private var hasInitialized = false

    @Volatile
    private var cachedCameras: List<CameraModel> = emptyList()

    @Volatile
    private var cachedServices: List<AIServiceModel> = emptyList()

    @Volatile
    private var cachedMonitorsByService: Map<Int, List<Monitor>> = emptyMap()

    @Volatile
    private var monitorsLastAttemptMs: Long = 0L

    @Volatile
    private var cachedProfileGroups: List<BsProfileGroupModel> = emptyList()

    @Volatile
    private var profileGroupsAttempted: Boolean = false

    @Volatile
    private var lastLoadedKey: String? = null

    private data class CachedDashboardEntry(
        val payload: ComputedDashboardPayload,
        val fetchedAtMs: Long
    )

    private val payloadCache = ConcurrentHashMap<String, CachedDashboardEntry>()

    init {
        UserPermissionManager.syncFromUserSession()
        syncAvailableModulesAndDefault()
        observePermissionChanges()
    }

    private fun observePermissionChanges() {
        viewModelScope.launch {
            UserPermissionManager.permissionState.collect {
                val previousKey = _uiState.value.selectedModule?.key
                payloadCache.clear()
                lastLoadedKey = null
                syncAvailableModulesAndDefault()
                val newKey = _uiState.value.selectedModule?.key
                if (hasInitialized && newKey != null && newKey != previousKey) {
                    loadDashboard(forceRefresh = true)
                }
            }
        }
    }

    private fun buildFilterKey(state: AiDashboardUiState, module: AiModuleOption): String {
        val timeToken = TimeFilter.cacheKeyToken(
            filter = state.selectedTimeFilter,
            customDateStartMs = state.customDateStartMs,
            customDateEndMs = state.customDateEndMs,
            customRangeFromMs = state.customRangeFromMs,
            customRangeToMs = state.customRangeToMs
        )
        return "${module.key}|${state.selectedServiceId ?: "all"}|$timeToken"
    }

    private fun putCache(key: String, payload: ComputedDashboardPayload) {
        if (payloadCache.size >= MAX_CACHE_ENTRIES && !payloadCache.containsKey(key)) {
            val oldestKey = payloadCache.entries.minByOrNull { it.value.fetchedAtMs }?.key
            if (oldestKey != null) payloadCache.remove(oldestKey)
        }
        payloadCache[key] = CachedDashboardEntry(
            payload = payload,
            fetchedAtMs = System.currentTimeMillis()
        )
    }

    private data class ModulePlaceholderTitles(
        val trendTitleVi: String,
        val trendTitleEn: String,
        val secondaryTitleVi: String = "",
        val secondaryTitleEn: String = "",
        val cameraTitleVi: String = "Phân bổ sự kiện theo camera",
        val cameraTitleEn: String = "Events by Camera"
    )

    private fun placeholderTitlesFor(module: AiModuleOption): ModulePlaceholderTitles = when (module.key) {
        "FaceID" -> ModulePlaceholderTitles(
            trendTitleVi = "Xu hướng nhận diện theo thời gian",
            trendTitleEn = "Recognition Trend",
            secondaryTitleVi = "Phân bổ theo nhóm đối tượng",
            secondaryTitleEn = "Visitor Group Breakdown",
            cameraTitleVi = "Nhận diện theo camera",
            cameraTitleEn = "Detections by Camera"
        )

        "LPR" -> ModulePlaceholderTitles(
            trendTitleVi = "Lưu lượng xe theo thời gian",
            trendTitleEn = "Vehicle Traffic Over Time",
            secondaryTitleVi = "Thống kê biển số theo tỉnh thành",
            secondaryTitleEn = "Plates by Province",
            cameraTitleVi = "Thống kê biển số theo camera",
            cameraTitleEn = "Plates by Camera"
        )

        "PersonInOut" -> ModulePlaceholderTitles(
            trendTitleVi = "Phân bổ lượt vào ra theo thời gian",
            trendTitleEn = "In / Out Trend Over Time",
            cameraTitleVi = "Phân bổ lượt vào ra theo camera",
            cameraTitleEn = "In / Out by Camera"
        )

        "Uniform" -> ModulePlaceholderTitles(
            trendTitleVi = "Xu hướng theo thời gian",
            trendTitleEn = "Trend Over Time",
            secondaryTitleVi = "Phân bổ theo nhãn trang phục",
            secondaryTitleEn = "Uniform Label Distribution"
        )

        else -> ModulePlaceholderTitles(
            trendTitleVi = "Xu hướng theo thời gian",
            trendTitleEn = "Trend Over Time"
        )
    }

    private fun applyPayloadToState(
        state: AiDashboardUiState,
        payload: ComputedDashboardPayload,
        isLoading: Boolean = false,
        isRefreshing: Boolean = false
    ): AiDashboardUiState = state.copy(
        isLoading = isLoading,
        isKpiLoading = isLoading,
        isTrendLoading = isLoading,
        isSecondaryChartLoading = isLoading && payload.secondaryChartTitleVi.isNotEmpty(),
        isCameraChartLoading = isLoading,
        isRefreshing = isRefreshing,
        error = null,
        aiServices = cachedServices.ifEmpty { state.aiServices },
        cameraNameMap = payload.cameraNameMap.ifEmpty { state.cameraNameMap },
        kpiCards = payload.kpiCards,
        trendMode = payload.trendMode,
        trendLabels = payload.trendLabels,
        isHourlyTrend = payload.isHourlyTrend,
        primaryTrendValues = payload.primaryTrendValues,
        secondaryTrendValues = payload.secondaryTrendValues,
        primaryTrendColor = payload.primaryTrendColor,
        secondaryTrendColor = payload.secondaryTrendColor,
        trendTitleVi = payload.trendTitleVi,
        trendTitleEn = payload.trendTitleEn,
        secondaryChartTitleVi = payload.secondaryChartTitleVi,
        secondaryChartTitleEn = payload.secondaryChartTitleEn,
        secondaryChartBars = payload.secondaryChartBars,
        cameraChartTitleVi = payload.cameraChartTitleVi,
        cameraChartTitleEn = payload.cameraChartTitleEn,
        cameraChartIsDual = payload.cameraChartIsDual,
        cameraChartBars = payload.cameraChartBars,
        recentEvents = payload.recentEvents
    )

    private fun clearModuleDataForLoading(
        state: AiDashboardUiState,
        module: AiModuleOption
    ): AiDashboardUiState {
        val titles = placeholderTitlesFor(module)
        return state.copy(
            isLoading = true,
            isKpiLoading = true,
            isTrendLoading = true,
            isSecondaryChartLoading = titles.secondaryTitleVi.isNotEmpty(),
            isCameraChartLoading = true,
            isRefreshing = false,
            error = null,
            kpiCards = emptyList(),
            trendMode = if (module.key == "PersonInOut") DashboardTrendMode.DUAL_IN_OUT_BAR else DashboardTrendMode.SINGLE_AREA_LINE,
            trendLabels = emptyList(),
            primaryTrendValues = emptyList(),
            secondaryTrendValues = emptyList(),
            primaryTrendColor = AiTypeHelper.getAiColor(module.sensorType),
            trendTitleVi = titles.trendTitleVi,
            trendTitleEn = titles.trendTitleEn,
            secondaryChartTitleVi = titles.secondaryTitleVi,
            secondaryChartTitleEn = titles.secondaryTitleEn,
            secondaryChartBars = emptyList(),
            cameraChartTitleVi = titles.cameraTitleVi,
            cameraChartTitleEn = titles.cameraTitleEn,
            cameraChartIsDual = module.key == "PersonInOut",
            cameraChartBars = emptyList(),
            recentEvents = emptyList()
        )
    }

    private fun updateSection(seq: Long, block: (AiDashboardUiState) -> AiDashboardUiState) {
        if (seq != requestSeq.get()) return
        _uiState.update { state ->
            val next = block(state)
            next.copy(
                isLoading = next.isKpiLoading ||
                    next.isTrendLoading ||
                    next.isSecondaryChartLoading ||
                    next.isCameraChartLoading
            )
        }
    }

    private fun snapshotPayloadFromState(state: AiDashboardUiState): ComputedDashboardPayload =
        ComputedDashboardPayload(
            cameraNameMap = state.cameraNameMap,
            kpiCards = state.kpiCards,
            trendMode = state.trendMode,
            trendLabels = state.trendLabels,
            isHourlyTrend = state.isHourlyTrend,
            primaryTrendValues = state.primaryTrendValues,
            secondaryTrendValues = state.secondaryTrendValues,
            primaryTrendColor = state.primaryTrendColor,
            secondaryTrendColor = state.secondaryTrendColor,
            trendTitleVi = state.trendTitleVi,
            trendTitleEn = state.trendTitleEn,
            secondaryChartTitleVi = state.secondaryChartTitleVi,
            secondaryChartTitleEn = state.secondaryChartTitleEn,
            secondaryChartBars = state.secondaryChartBars,
            cameraChartTitleVi = state.cameraChartTitleVi,
            cameraChartTitleEn = state.cameraChartTitleEn,
            cameraChartIsDual = state.cameraChartIsDual,
            cameraChartBars = state.cameraChartBars,
            recentEvents = state.recentEvents
        )

    private fun switchFilterAndLoad(transform: (AiDashboardUiState) -> AiDashboardUiState) {
        val nextState = transform(_uiState.value)
        val module = nextState.selectedModule
        if (module == null) {
            _uiState.value = nextState.copy(isLoading = false, isRefreshing = false, error = null)
            return
        }

        val filterKey = buildFilterKey(nextState, module)
        val cached = payloadCache[filterKey]
        if (cached != null) {
            // Hiển thị ngay lập tức dữ liệu cache (0ms) cho bài AI / bộ lọc đã từng tải
            val freshPayload = updateActiveMonitorsInPayload(cached.payload, module, nextState.selectedServiceId)
            _uiState.value = applyPayloadToState(nextState, freshPayload, isLoading = false, isRefreshing = false)
            lastLoadedKey = filterKey
            val ageMs = System.currentTimeMillis() - cached.fetchedAtMs
            if (ageMs < CACHE_TTL_MS) {
                loadJob?.cancel()
                requestSeq.incrementAndGet()
                return
            }
            // Cache hơi cũ -> vẫn giữ UI mượt không chớp skeleton, âm thầm làm mới nền
            loadDashboard(forceRefresh = true, isPullRefresh = false, silentRefresh = true)
        } else {
            // Chưa có cache -> chuyển ngay sang skeleton của bài AI mới (không giữ lại dữ liệu bài cũ gây cảm giác treo)
            _uiState.value = clearModuleDataForLoading(nextState, module)
            loadDashboard(forceRefresh = true, isPullRefresh = false, silentRefresh = false)
        }
    }

    private fun syncAvailableModulesAndDefault() {
        val active = AiTypeHelper.activeModules
        val cachedHome = dashboardRepository.getHomeDataInMemory(TimeFilter.TODAY, null)
        val countsByModule = LinkedHashMap<String, Long>()
        cachedHome?.eventsByType?.forEach { item ->
            val cnt = item.count.toLong()
            if (cnt > 0L && AiTypeHelper.isAiTypeEnabled(item.type)) {
                val mod = AiTypeHelper.findModuleByEventType(item.type)
                if (mod != null) {
                    countsByModule[mod.key] = (countsByModule[mod.key] ?: 0L) + cnt
                }
            }
        }

        val currentSelected = _uiState.value.selectedModule
        val validCurrent = currentSelected?.let { cur ->
            active.firstOrNull { it.key == cur.key }
        }
        val defaultModule = validCurrent ?: run {
            val busiest = countsByModule.entries
                .sortedByDescending { it.value }
                .firstNotNullOfOrNull { entry -> active.firstOrNull { it.key == entry.key } }
            busiest ?: active.firstOrNull()
        }

        val memCameras = dashboardRepository.getCamerasInMemory()
        val memServices = dashboardRepository.getAiServicesInMemory()
        if (memCameras.isNotEmpty() && cachedCameras.isEmpty()) cachedCameras = memCameras
        if (memServices.isNotEmpty() && cachedServices.isEmpty()) cachedServices = memServices
        val memGroups = dashboardRepository.getProfileGroupsInMemory()
        if (memGroups.isNotEmpty() && cachedProfileGroups.isEmpty()) {
            cachedProfileGroups = memGroups
            profileGroupsAttempted = true
        }

        _uiState.update { state ->
            state.copy(
                availableModules = active,
                selectedModule = defaultModule,
                aiServices = cachedServices.ifEmpty { state.aiServices },
                cameraNameMap = if (cachedCameras.isNotEmpty()) buildCameraNameMap(cachedCameras) else state.cameraNameMap,
                moduleEventCountsToday = countsByModule.ifEmpty { state.moduleEventCountsToday }
            )
        }
    }

    fun onTabBecameActive() {
        syncAvailableModulesAndDefault()
        if (!hasInitialized) {
            hasInitialized = true
            loadDashboard(forceRefresh = false)
        } else if (lastLoadedKey == null || _uiState.value.kpiCards.isEmpty()) {
            loadDashboard(forceRefresh = false)
        }
    }

    fun selectModule(module: AiModuleOption) {
        val current = _uiState.value
        if (current.selectedModule?.key == module.key) return
        switchFilterAndLoad { state ->
            state.copy(selectedModule = module, error = null)
        }
    }

    fun applyFilters(
        serviceId: Int?,
        timeFilter: TimeFilter,
        moduleSensorType: String?
    ) {
        val active = AiTypeHelper.activeModules
        val resolvedModule = moduleSensorType?.let { st ->
            active.firstOrNull { it.sensorType.equals(st, ignoreCase = true) || it.key.equals(st, ignoreCase = true) }
        } ?: _uiState.value.selectedModule ?: active.firstOrNull()

        switchFilterAndLoad { state ->
            state.copy(
                selectedServiceId = serviceId,
                selectedTimeFilter = timeFilter,
                customDateStartMs = TimeFilter.customDateStartMs,
                customDateEndMs = TimeFilter.customDateEndMs,
                customRangeFromMs = TimeFilter.customRangeFromMs,
                customRangeToMs = TimeFilter.customRangeToMs,
                selectedModule = resolvedModule,
                error = null
            )
        }
    }

    fun setTimeFilter(timeFilter: TimeFilter) {
        switchFilterAndLoad { state ->
            state.copy(
                selectedTimeFilter = timeFilter,
                customDateStartMs = TimeFilter.customDateStartMs,
                customDateEndMs = TimeFilter.customDateEndMs,
                customRangeFromMs = TimeFilter.customRangeFromMs,
                customRangeToMs = TimeFilter.customRangeToMs,
                error = null
            )
        }
    }

    fun resetFilters() {
        switchFilterAndLoad { state ->
            state.copy(
                selectedServiceId = null,
                selectedTimeFilter = TimeFilter.TODAY,
                error = null
            )
        }
    }

    fun refresh() {
        loadDashboard(forceRefresh = true, isPullRefresh = true, silentRefresh = false)
    }

    fun cacheClickedEvent(event: EventData) {
        dashboardRepository.cacheClickedEvent(
            event = event,
            cameras = cachedCameras,
            aiServices = cachedServices
        )
    }

    fun loadDashboard(
        forceRefresh: Boolean = false,
        isPullRefresh: Boolean = false,
        silentRefresh: Boolean = false
    ) {
        val snapshot = _uiState.value
        val module = snapshot.selectedModule
        if (module == null) {
            _uiState.update { it.copy(isLoading = false, isRefreshing = false) }
            return
        }

        val filterKey = buildFilterKey(snapshot, module)
        if (!forceRefresh && filterKey == lastLoadedKey && snapshot.trendLabels.isNotEmpty()) {
            return
        }

        // Đồng bộ nhanh danh sách camera/service có sẵn trong RAM (0ms) trước khi gọi mạng
        if (cachedCameras.isEmpty()) {
            val memCams = dashboardRepository.getCamerasInMemory()
            if (memCams.isNotEmpty()) cachedCameras = memCams
        }
        if (cachedServices.isEmpty()) {
            val memSvcs = dashboardRepository.getAiServicesInMemory()
            if (memSvcs.isNotEmpty()) cachedServices = memSvcs
        }
        if (cachedProfileGroups.isEmpty()) {
            val memGroups = dashboardRepository.getProfileGroupsInMemory()
            if (memGroups.isNotEmpty()) {
                cachedProfileGroups = memGroups
                profileGroupsAttempted = true
            }
        }

        val seq = requestSeq.incrementAndGet()
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val titles = placeholderTitlesFor(module)
            if (!silentRefresh) {
                _uiState.update { state ->
                    if (isPullRefresh) {
                        state.copy(isRefreshing = true, error = null)
                    } else {
                        state.copy(
                            isLoading = true,
                            isKpiLoading = true,
                            isTrendLoading = true,
                            isSecondaryChartLoading = titles.secondaryTitleVi.isNotEmpty(),
                            isCameraChartLoading = true,
                            isRefreshing = false,
                            error = null,
                            trendTitleVi = state.trendTitleVi.ifEmpty { titles.trendTitleVi },
                            trendTitleEn = state.trendTitleEn.ifEmpty { titles.trendTitleEn },
                            secondaryChartTitleVi = titles.secondaryTitleVi,
                            secondaryChartTitleEn = titles.secondaryTitleEn,
                            cameraChartTitleVi = state.cameraChartTitleVi.ifEmpty { titles.cameraTitleVi },
                            cameraChartTitleEn = state.cameraChartTitleEn.ifEmpty { titles.cameraTitleEn }
                        )
                    }
                }
            }

            try {
                val (rawFromMs, rawToMs) = TimeFilter.getDateRange(
                    filter = snapshot.selectedTimeFilter,
                    customDateStartMs = snapshot.customDateStartMs,
                    customDateEndMs = snapshot.customDateEndMs,
                    customRangeFromMs = snapshot.customRangeFromMs,
                    customRangeToMs = snapshot.customRangeToMs
                )
                val fromMs = rawFromMs
                val toMs = AiDashboardDataUtils.roundDownTo10Seconds(rawToMs)
                val overviewFromMs = AiDashboardDataUtils.roundDownTo10Seconds(rawFromMs)
                val serviceIdParam = snapshot.selectedServiceId?.toString()
                val overviewServiceId = snapshot.selectedServiceId?.toString() ?: "-1"
                val buckets = AiDashboardDataUtils.buildChartBuckets(rawFromMs, rawToMs)

                coroutineScope {
                    // Chạy thăm dò monitor ở nền (không bao giờ chặn hiển thị biểu đồ / KPI)
                    refreshMonitorsInBackgroundIfNeeded(forceRefresh = isPullRefresh)

                    // Chỉ tải camera / AI services song song nếu chưa có trong RAM hoặc người dùng kéo làm mới
                    val camerasDeferred: Deferred<List<CameraModel>>? =
                        if (isPullRefresh || cachedCameras.isEmpty()) {
                            async(Dispatchers.IO) {
                                safeApiCall { dashboardRepository.getCameraList() }.getOrNull()?.body().orEmpty()
                            }
                        } else null

                    if (isPullRefresh || cachedServices.isEmpty()) {
                        launch(Dispatchers.IO) {
                            val list = safeApiCall { dashboardRepository.getAIServiceList() }.getOrNull()?.body().orEmpty()
                            if (list.isNotEmpty()) {
                                cachedServices = list
                                dashboardRepository.cacheInMemory(aiServices = list, fromNetwork = true)
                                updateSection(seq) { it.copy(aiServices = list) }
                                if (cachedMonitorsByService.isEmpty()) {
                                    refreshMonitorsInBackgroundIfNeeded(forceRefresh = true)
                                }
                            }
                        }
                    }

                    // Sự kiện gần đây chạy hoàn toàn độc lập, cập nhật ngay khi có dữ liệu
                    val recentEventTypes = resolveRecentEventTypes(module)
                    launch(Dispatchers.IO) {
                        val rawEvents = fetchRecentModuleEventsRaw(
                            eventTypes = recentEventTypes,
                            fromMs = fromMs,
                            toMs = toMs,
                            serviceId = snapshot.selectedServiceId
                        )
                        val cams = resolveCameras(camerasDeferred)
                        val recentEvents = rawEvents
                            .permittedDistinct(cams)
                            .sortedWith(EventDescendingComparator)
                            .take(RECENT_EVENTS_DISPLAY_LIMIT)
                        updateSection(seq) { state ->
                            state.copy(
                                cameraNameMap = if (cams.isNotEmpty()) buildCameraNameMap(cams) else state.cameraNameMap,
                                recentEvents = recentEvents
                            )
                        }
                    }

                    // Stream độc lập từng phần (KPI / Xu hướng / Biểu đồ phụ / Biểu đồ camera):
                    // phần nào có phản hồi trước sẽ hiển thị ngay lập tức, không bao giờ phải chờ API chậm nhất.
                    withContext(Dispatchers.IO) {
                        when (module.key) {
                            "FaceID" -> streamFaceDashboard(
                                seq = seq,
                                module = module,
                                fromMs = fromMs,
                                toMs = toMs,
                                overviewFromMs = overviewFromMs,
                                serviceId = snapshot.selectedServiceId,
                                serviceIdParam = serviceIdParam,
                                overviewServiceId = overviewServiceId,
                                buckets = buckets,
                                camerasDeferred = camerasDeferred,
                                forceRefreshMeta = isPullRefresh
                            )

                            "LPR" -> streamLprDashboard(
                                seq = seq,
                                module = module,
                                fromMs = fromMs,
                                toMs = toMs,
                                overviewFromMs = overviewFromMs,
                                serviceId = snapshot.selectedServiceId,
                                serviceIdParam = serviceIdParam,
                                overviewServiceId = overviewServiceId,
                                buckets = buckets,
                                camerasDeferred = camerasDeferred
                            )

                            "PersonInOut" -> streamPersonInOutDashboard(
                                seq = seq,
                                module = module,
                                fromMs = fromMs,
                                toMs = toMs,
                                overviewFromMs = overviewFromMs,
                                serviceId = snapshot.selectedServiceId,
                                serviceIdParam = serviceIdParam,
                                overviewServiceId = overviewServiceId,
                                buckets = buckets,
                                camerasDeferred = camerasDeferred
                            )

                            "Uniform" -> streamUniformDashboard(
                                seq = seq,
                                module = module,
                                fromMs = fromMs,
                                toMs = toMs,
                                overviewFromMs = overviewFromMs,
                                serviceId = snapshot.selectedServiceId,
                                serviceIdParam = serviceIdParam,
                                overviewServiceId = overviewServiceId,
                                buckets = buckets,
                                camerasDeferred = camerasDeferred
                            )

                            "VehicleRecognition" -> streamVehicleDashboard(
                                seq = seq,
                                module = module,
                                fromMs = fromMs,
                                toMs = toMs,
                                overviewFromMs = overviewFromMs,
                                serviceId = snapshot.selectedServiceId,
                                serviceIdParam = serviceIdParam,
                                overviewServiceId = overviewServiceId,
                                buckets = buckets,
                                camerasDeferred = camerasDeferred
                            )

                            else -> streamStandardModuleDashboard(
                                seq = seq,
                                module = module,
                                fromMs = fromMs,
                                toMs = toMs,
                                overviewFromMs = overviewFromMs,
                                serviceId = snapshot.selectedServiceId,
                                serviceIdParam = serviceIdParam,
                                overviewServiceId = overviewServiceId,
                                buckets = buckets,
                                camerasDeferred = camerasDeferred
                            )
                        }
                    }
                }

                if (seq != requestSeq.get()) return@launch
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isKpiLoading = false,
                        isTrendLoading = false,
                        isSecondaryChartLoading = false,
                        isCameraChartLoading = false,
                        isRefreshing = false,
                        error = null
                    )
                }
                lastLoadedKey = filterKey
                putCache(filterKey, snapshotPayloadFromState(_uiState.value))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (seq != requestSeq.get()) return@launch
                if (BuildConfig.DEBUG) Log.e(TAG, "loadDashboard failed", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isKpiLoading = false,
                        isTrendLoading = false,
                        isSecondaryChartLoading = false,
                        isCameraChartLoading = false,
                        isRefreshing = false,
                        error = if (silentRefresh) it.error else e.toUserFriendlyMessage()
                    )
                }
            }
        }
    }

    private suspend fun resolveCameras(camerasDeferred: Deferred<List<CameraModel>>?): List<CameraModel> {
        if (camerasDeferred != null) {
            val fetched = camerasDeferred.await()
            if (fetched.isNotEmpty()) {
                cachedCameras = fetched
                dashboardRepository.cacheInMemory(cameras = fetched, fromNetwork = true)
            }
        }
        return cachedCameras
    }

    private fun isPrivateOrLoopbackHost(host: String): Boolean {
        val h = host.trim().lowercase()
        if (h.isEmpty()) return false
        if (h == "localhost" ||
            h == "host.docker.internal" ||
            h.endsWith(".local") ||
            h.endsWith(".internal") ||
            h.startsWith("127.") ||
            h.startsWith("10.") ||
            h.startsWith("192.168.")
        ) {
            return true
        }
        if (h.startsWith("172.")) {
            val second = h.removePrefix("172.").substringBefore('.').toIntOrNull()
            if (second != null && second in 16..31) return true
        }
        return false
    }

    private fun resolveReachableExternalMonitorUrl(srv: AIServiceModel): String? {
        val pub = srv.publicHost.trim().trimEnd('/')
        if (pub.isEmpty()) return null
        if (pub.startsWith("/")) return "$pub/api/Monitor"
        val parsedExt = pub.toHttpUrlOrNull() ?: return null
        val mainDomainHost = UserSession.domain.trim().toHttpUrlOrNull()?.host.orEmpty()
        if (isPrivateOrLoopbackHost(parsedExt.host) && !isPrivateOrLoopbackHost(mainDomainHost)) {
            return null
        }
        return "$pub/api/Monitor"
    }

    private fun refreshMonitorsInBackgroundIfNeeded(forceRefresh: Boolean) {
        val now = System.currentTimeMillis()
        if (!forceRefresh && monitorsLastAttemptMs > 0L && (now - monitorsLastAttemptMs) < MONITORS_REFRESH_COOLDOWN_MS) {
            return
        }
        if (!forceRefresh && monitorsJob?.isActive == true) {
            return
        }
        monitorsLastAttemptMs = now
        monitorsJob?.cancel()
        monitorsJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val services = cachedServices.ifEmpty {
                    dashboardRepository.getAiServicesInMemory().also {
                        if (it.isNotEmpty()) cachedServices = it
                    }
                }
                val monitorsMap = LinkedHashMap<Int, List<Monitor>>()
                if (services.isNotEmpty()) {
                    coroutineScope {
                        val jobs = services.map { svc ->
                            async {
                                val list = withTimeoutOrNull(MONITOR_PROBE_TIMEOUT_MS) {
                                    if (svc.id == 0) {
                                        safeApiCall { dashboardRepository.getMonitorList() }.getOrNull()?.body().orEmpty()
                                    } else {
                                        val extUrl = resolveReachableExternalMonitorUrl(svc)
                                        if (extUrl != null) {
                                            val auth = svc.apiKey.trim().takeIf { it.isNotEmpty() }?.let { "Bearer $it" } ?: ""
                                            safeApiCall { dashboardRepository.getMonitorListExt(extUrl, auth) }
                                                .getOrNull()?.body().orEmpty()
                                        } else {
                                            emptyList()
                                        }
                                    }
                                }.orEmpty()
                                svc.id to list
                            }
                        }
                        jobs.awaitAll().forEach { (sid, list) ->
                            if (list.isNotEmpty()) monitorsMap[sid] = list
                        }
                    }
                }
                if (monitorsMap.isEmpty()) {
                    val fallback = withTimeoutOrNull(MONITOR_PROBE_TIMEOUT_MS) {
                        safeApiCall { dashboardRepository.getMonitorList() }.getOrNull()?.body().orEmpty()
                    }.orEmpty()
                    if (fallback.isNotEmpty()) monitorsMap[0] = fallback
                }
                if (monitorsMap.isNotEmpty()) {
                    cachedMonitorsByService = monitorsMap
                    // Cập nhật lại thẻ "Camera đang chạy" cho bài AI đang hiển thị mà không cần tải lại biểu đồ
                    val cur = _uiState.value
                    val mod = cur.selectedModule ?: return@launch
                    if (cur.kpiCards.isNotEmpty()) {
                        val allowedUuidsLower = UserPermissionManager.buildAllowedCameraUuids(cachedCameras)
                        val count = countActiveMonitors(mod, cur.selectedServiceId, allowedUuidsLower)
                        val updatedCards = cur.kpiCards.map { card ->
                            if (card.icon == DashboardKpiIcon.ACTIVE_CAMERAS) {
                                card.copy(valueVi = count.toString(), valueEn = count.toString())
                            } else {
                                card
                            }
                        }
                        _uiState.update { state ->
                            if (state.selectedModule?.key == mod.key && state.kpiCards.isNotEmpty()) {
                                state.copy(kpiCards = updatedCards)
                            } else {
                                state
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Background monitor refresh failed", e)
            }
        }
    }

    private fun updateActiveMonitorsInPayload(
        payload: ComputedDashboardPayload,
        module: AiModuleOption,
        serviceId: Int?
    ): ComputedDashboardPayload {
        if (cachedMonitorsByService.isEmpty()) return payload
        val allowedUuidsLower = UserPermissionManager.buildAllowedCameraUuids(cachedCameras)
        val count = countActiveMonitors(module, serviceId, allowedUuidsLower)
        val countStr = count.toString()
        val updatedCards = payload.kpiCards.map { card ->
            if (card.icon == DashboardKpiIcon.ACTIVE_CAMERAS && card.valueVi != countStr) {
                card.copy(valueVi = countStr, valueEn = countStr)
            } else {
                card
            }
        }
        return payload.copy(kpiCards = updatedCards)
    }

    private fun resolveRecentEventTypes(module: AiModuleOption): List<String> = when (module.key) {
        "FaceID" -> buildList {
            add("logic-face")
            if (AiTypeHelper.isAiTypeEnabled("sensor-face-unknown-camera")) add("sensor-face-unknown-camera")
        }

        "LPR" -> listOf("sensor-license-plate")
        "PersonInOut" -> listOf("sensor-person-in", "sensor-person-out")
        else -> AiTypeHelper.getAiEventTypes(module.sensorType)
            .filter { it.isNotBlank() && !AiTypeHelper.isNonEventTaskType(it) }
            .ifEmpty { listOf(module.sensorType) }
    }

    private fun countActiveMonitors(
        module: AiModuleOption,
        serviceId: Int?,
        allowedUuidsLower: Set<String>?
    ): Int {
        val uniqueCamKeys = HashSet<String>()
        val targetTypesLower = (listOf(module.sensorType) + module.eventTypes)
            .map { it.trim().lowercase() }
            .toSet()

        for ((sid, monitors) in cachedMonitorsByService) {
            if (serviceId != null && sid != 0 && sid != serviceId) continue
            for (mon in monitors) {
                if (!mon.enabled) continue
                val monTypeLower = mon.type.trim().lowercase()
                val matched = monTypeLower in targetTypesLower ||
                    AiTypeHelper.findModuleByEventType(mon.type)?.key == module.key
                if (!matched) continue
                val key = "${sid}_${mon.cameraId}"
                if (allowedUuidsLower != null) {
                    val cam = cachedCameras.firstOrNull { it.id == mon.cameraId }
                    val uuid = cam?.extra?.uuid?.trim()?.lowercase()
                    if (uuid == null || uuid !in allowedUuidsLower) continue
                    uniqueCamKeys.add(uuid)
                } else {
                    uniqueCamKeys.add(key)
                }
            }
        }
        return uniqueCamKeys.size
    }

    private suspend fun fetchRecentModuleEventsRaw(
        eventTypes: List<String>,
        fromMs: Long,
        toMs: Long,
        serviceId: Int?
    ): List<EventData> = coroutineScope {
        val fromSec = fromMs / 1000L
        val toSec = (toMs / 1000L).coerceAtLeast(fromSec)
        val effectiveTypes = eventTypes.distinct().ifEmpty { listOf("") }
        effectiveTypes.map { et ->
            async {
                safeApiCall {
                    dashboardRepository.getEventDataList(
                        count = RECENT_EVENTS_FETCH_LIMIT,
                        lastId = null,
                        from = fromSec,
                        to = toSec,
                        serviceId = serviceId,
                        type = et.takeIf { it.isNotBlank() }
                    )
                }.getOrNull()?.body().orEmpty()
            }
        }.awaitAll().flatten()
    }

    private data class ComputedDashboardPayload(
        val cameraNameMap: Map<String, String>,
        val kpiCards: List<DashboardKpiCardModel>,
        val trendMode: DashboardTrendMode,
        val trendLabels: List<String>,
        val isHourlyTrend: Boolean,
        val primaryTrendValues: List<Int>,
        val secondaryTrendValues: List<Int> = emptyList(),
        val primaryTrendColor: Color,
        val secondaryTrendColor: Color = OrangeDeep,
        val trendTitleVi: String,
        val trendTitleEn: String,
        val secondaryChartTitleVi: String = "",
        val secondaryChartTitleEn: String = "",
        val secondaryChartBars: List<DashboardBarEntry> = emptyList(),
        val cameraChartTitleVi: String,
        val cameraChartTitleEn: String,
        val cameraChartIsDual: Boolean = false,
        val cameraChartBars: List<DashboardBarEntry>,
        val recentEvents: List<EventData> = emptyList()
    )

    private fun buildStandardKpis(
        totalCount: Long,
        peakVi: DashboardPeakHours,
        peakEn: DashboardPeakHours,
        activeMonitors: Int,
        moduleColor: Color
    ): List<DashboardKpiCardModel> = listOf(
        DashboardKpiCardModel(
            id = "total",
            labelVi = "Tổng sự kiện",
            labelEn = "Total Events",
            valueVi = AiDashboardDataUtils.formatGroupedNumber(totalCount, false),
            valueEn = AiDashboardDataUtils.formatGroupedNumber(totalCount, true),
            accentColor = moduleColor,
            icon = DashboardKpiIcon.TOTAL
        ),
        DashboardKpiCardModel(
            id = "morning_peak",
            labelVi = "Cao điểm sáng",
            labelEn = "Morning Peak",
            valueVi = peakVi.morningPeak,
            valueEn = peakEn.morningPeak,
            accentColor = WarningOrange,
            icon = DashboardKpiIcon.MORNING_PEAK
        ),
        DashboardKpiCardModel(
            id = "afternoon_peak",
            labelVi = "Cao điểm chiều",
            labelEn = "Afternoon Peak",
            valueVi = peakVi.afternoonPeak,
            valueEn = peakEn.afternoonPeak,
            accentColor = BrandAccent,
            icon = DashboardKpiIcon.AFTERNOON_PEAK
        ),
        DashboardKpiCardModel(
            id = "active_monitors",
            labelVi = "Camera đang chạy",
            labelEn = "Active Cameras",
            valueVi = activeMonitors.toString(),
            accentColor = SuccessGreen,
            icon = DashboardKpiIcon.ACTIVE_CAMERAS
        )
    )

    private suspend fun streamStandardModuleDashboard(
        seq: Long,
        module: AiModuleOption,
        fromMs: Long,
        toMs: Long,
        overviewFromMs: Long,
        serviceId: Int?,
        serviceIdParam: String?,
        overviewServiceId: String,
        buckets: DashboardChartBuckets,
        camerasDeferred: Deferred<List<CameraModel>>?,
        emitKpi: Boolean = true
    ) = coroutineScope {
        val queryEventTypes = AiTypeHelper.getAiEventTypes(module.sensorType)
            .filter { it.isNotBlank() && !AiTypeHelper.isNonEventTaskType(it) }
            .ifEmpty { listOf(module.sensorType) }

        val moduleColor = AiTypeHelper.getAiColor(module.sensorType)
        val isCameraRestricted = UserPermissionManager.isCustomCameraPermission()

        val statsDeferred = queryEventTypes.map { et ->
            async {
                safeApiCall {
                    dashboardRepository.getVmsEventSummaryByTime(fromMs, toMs, et, null, serviceIdParam)
                }.getOrNull()?.body().orEmpty()
            }
        }
        val camDeferred = queryEventTypes.map { et ->
            async {
                safeApiCall {
                    dashboardRepository.getVmsEventCountByCamera(fromMs, toMs, et, null, serviceIdParam)
                }.getOrNull()?.body().orEmpty()
            }
        }
        val overviewDeferred = queryEventTypes.map { et ->
            async {
                et to safeApiCall {
                    dashboardRepository.getVmsCountOverview(overviewServiceId, overviewFromMs, toMs, et, null)
                }.getOrNull()?.body().orEmpty()
            }
        }

        val trendValuesDeferred = async {
            AiDashboardDataUtils.aggregateTrendSeries(statsDeferred.awaitAll().flatten(), buckets)
        }

        // Nhánh 1: Biểu đồ xu hướng hiển thị ngay khi `summary-by-time` trả về
        launch {
            val trendValues = trendValuesDeferred.await()
            updateSection(seq) { state ->
                state.copy(
                    isTrendLoading = false,
                    trendMode = DashboardTrendMode.SINGLE_AREA_LINE,
                    trendLabels = buckets.labels,
                    isHourlyTrend = buckets.isHourly,
                    primaryTrendValues = trendValues,
                    secondaryTrendValues = emptyList(),
                    primaryTrendColor = moduleColor,
                    trendTitleVi = "Xu hướng theo thời gian",
                    trendTitleEn = "Trend Over Time"
                )
            }
        }

        // Nhánh 2: KPI hiển thị ngay khi `summary-by-time` + `count-overview` trả về (không chờ `count-by-camera`)
        val initialKpiTotalDeferred = if (emitKpi && !isCameraRestricted) {
            async {
                val trendValues = trendValuesDeferred.await()
                val allOverviews = overviewDeferred.awaitAll()
                val overviewSum = allOverviews.sumOf { (et, list) ->
                    AiDashboardDataUtils.extractOverviewEventCount(list, serviceId, et) ?: 0L
                }
                val trendSum = trendValues.sumOf { it.toLong() }
                val totalCount = maxOf(overviewSum, trendSum)
                val peakVi = AiDashboardDataUtils.computePeakHours(trendValues, buckets.isHourly, isEn = false)
                val peakEn = AiDashboardDataUtils.computePeakHours(trendValues, buckets.isHourly, isEn = true)
                val activeMonitors = countActiveMonitors(module, serviceId, null)
                val kpis = buildStandardKpis(totalCount, peakVi, peakEn, activeMonitors, moduleColor)
                updateSection(seq) { state ->
                    state.copy(
                        isKpiLoading = false,
                        kpiCards = kpis
                    )
                }
                totalCount
            }
        } else null

        // Nhánh 3: Biểu đồ phân bổ camera hiển thị độc lập ngay khi `count-by-camera` trả về
        launch {
            val allCams = camDeferred.awaitAll().flatten()
            val cameras = resolveCameras(camerasDeferred)
            val allowedUuidsLower = UserPermissionManager.buildAllowedCameraUuids(cameras)
            val camNameMap = buildCameraNameMap(cameras)
            val cameraBars = AiDashboardDataUtils.buildCameraBars(
                rawCounts = allCams,
                cameraNameMap = camNameMap,
                allowedCameraUuidsLower = allowedUuidsLower,
                barColor = moduleColor,
                unknownLabel = "Camera"
            )

            updateSection(seq) { state ->
                state.copy(
                    isCameraChartLoading = false,
                    cameraNameMap = camNameMap.ifEmpty { state.cameraNameMap },
                    cameraChartTitleVi = "Phân bổ sự kiện theo camera",
                    cameraChartTitleEn = "Events by Camera",
                    cameraChartIsDual = false,
                    cameraChartBars = cameraBars
                )
            }

            if (emitKpi) {
                if (allowedUuidsLower != null) {
                    val trendValues = trendValuesDeferred.await()
                    val permittedTotal = allCams.sumOf { item ->
                        val u = item.cameraUUID.trim().lowercase()
                        if (u in allowedUuidsLower) item.count.toLong().coerceAtLeast(0L) else 0L
                    }
                    val peakVi = AiDashboardDataUtils.computePeakHours(trendValues, buckets.isHourly, isEn = false)
                    val peakEn = AiDashboardDataUtils.computePeakHours(trendValues, buckets.isHourly, isEn = true)
                    val activeMonitors = countActiveMonitors(module, serviceId, allowedUuidsLower)
                    val kpis = buildStandardKpis(permittedTotal, peakVi, peakEn, activeMonitors, moduleColor)
                    updateSection(seq) { state ->
                        state.copy(isKpiLoading = false, kpiCards = kpis)
                    }
                } else {
                    val prevTotal = initialKpiTotalDeferred?.await() ?: 0L
                    val camSum = allCams.sumOf { it.count.toLong().coerceAtLeast(0L) }
                    if (camSum > prevTotal) {
                        val viVal = AiDashboardDataUtils.formatGroupedNumber(camSum, false)
                        val enVal = AiDashboardDataUtils.formatGroupedNumber(camSum, true)
                        updateSection(seq) { state ->
                            state.copy(
                                kpiCards = state.kpiCards.map { card ->
                                    if (card.id == "total") card.copy(valueVi = viVal, valueEn = enVal) else card
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun streamFaceDashboard(
        seq: Long,
        module: AiModuleOption,
        fromMs: Long,
        toMs: Long,
        overviewFromMs: Long,
        serviceId: Int?,
        serviceIdParam: String?,
        overviewServiceId: String,
        buckets: DashboardChartBuckets,
        camerasDeferred: Deferred<List<CameraModel>>?,
        forceRefreshMeta: Boolean
    ) = coroutineScope {
        val includeStranger = AiTypeHelper.isAiTypeEnabled("sensor-face-unknown-camera")
        val faceColor = AiTypeHelper.getAiColor(module.sensorType)
        val isCameraRestricted = UserPermissionManager.isCustomCameraPermission()

        val knownStatsJob = async {
            safeApiCall { dashboardRepository.getVmsEventSummaryByTime(fromMs, toMs, "logic-face", null, serviceIdParam) }.getOrNull()?.body().orEmpty()
        }
        val strangerStatsJob = if (includeStranger) async {
            safeApiCall { dashboardRepository.getVmsEventSummaryByTime(fromMs, toMs, "sensor-face-unknown-camera", null, serviceIdParam) }.getOrNull()?.body().orEmpty()
        } else null
        val knownCamJob = async {
            safeApiCall { dashboardRepository.getVmsEventCountByCamera(fromMs, toMs, "logic-face", null, serviceIdParam) }.getOrNull()?.body().orEmpty()
        }
        val strangerCamJob = if (includeStranger) async {
            safeApiCall { dashboardRepository.getVmsEventCountByCamera(fromMs, toMs, "sensor-face-unknown-camera", null, serviceIdParam) }.getOrNull()?.body().orEmpty()
        } else null
        val knownOverviewJob = async {
            safeApiCall { dashboardRepository.getVmsCountOverview(overviewServiceId, overviewFromMs, toMs, "logic-face", null) }.getOrNull()?.body().orEmpty()
        }
        val strangerOverviewJob = if (includeStranger) async {
            safeApiCall { dashboardRepository.getVmsCountOverview(overviewServiceId, overviewFromMs, toMs, "sensor-face-unknown-camera", null) }.getOrNull()?.body().orEmpty()
        } else null
        val groupCountJob = async {
            safeApiCall { dashboardRepository.getEventProfileGroupCount("logic-face", true, fromMs, toMs, serviceIdParam) }.getOrNull()?.body().orEmpty()
        }
        val profileGroupsJob = if (forceRefreshMeta || (!profileGroupsAttempted && cachedProfileGroups.isEmpty())) {
            profileGroupsAttempted = true
            async {
                safeApiCall { dashboardRepository.getProfileGroupList() }.getOrNull()?.body().orEmpty()
            }
        } else null

        // Nhánh 1: Biểu đồ xu hướng
        launch {
            val mergedTrend = AiDashboardDataUtils.aggregateTrendSeries(
                knownStatsJob.await() + strangerStatsJob?.await().orEmpty(),
                buckets
            )
            updateSection(seq) { state ->
                state.copy(
                    isTrendLoading = false,
                    trendMode = DashboardTrendMode.SINGLE_AREA_LINE,
                    trendLabels = buckets.labels,
                    isHourlyTrend = buckets.isHourly,
                    primaryTrendValues = mergedTrend,
                    secondaryTrendValues = emptyList(),
                    primaryTrendColor = faceColor,
                    trendTitleVi = "Xu hướng nhận diện theo thời gian",
                    trendTitleEn = "Recognition Trend"
                )
            }
        }

        // Nhánh 2: Đếm known/stranger cho KPI (không chờ camera khi không bị giới hạn quyền camera)
        val faceCountsDeferred = async {
            if (isCameraRestricted) {
                val cameras = resolveCameras(camerasDeferred)
                val allowedUuidsLower = UserPermissionManager.buildAllowedCameraUuids(cameras)
                val knownCams = knownCamJob.await()
                val strangerCams = strangerCamJob?.await().orEmpty()
                val knownCount = if (allowedUuidsLower != null) {
                    knownCams.sumOf { if (it.cameraUUID.trim().lowercase() in allowedUuidsLower) it.count.toLong().coerceAtLeast(0L) else 0L }
                } else {
                    knownCams.sumOf { it.count.toLong().coerceAtLeast(0L) }
                }
                val strangerCount = if (allowedUuidsLower != null) {
                    strangerCams.sumOf { if (it.cameraUUID.trim().lowercase() in allowedUuidsLower) it.count.toLong().coerceAtLeast(0L) else 0L }
                } else {
                    strangerCams.sumOf { it.count.toLong().coerceAtLeast(0L) }
                }
                Triple(knownCount, strangerCount, countActiveMonitors(module, serviceId, allowedUuidsLower))
            } else {
                val knownOverview = knownOverviewJob.await()
                val strangerOverview = strangerOverviewJob?.await().orEmpty()
                val knownCount = AiDashboardDataUtils.extractOverviewEventCount(knownOverview, serviceId, "logic-face")
                    ?: knownCamJob.await().sumOf { it.count.toLong().coerceAtLeast(0L) }
                val strangerCount = AiDashboardDataUtils.extractOverviewEventCount(strangerOverview, serviceId, "sensor-face-unknown-camera")
                    ?: strangerCamJob?.await().orEmpty().sumOf { it.count.toLong().coerceAtLeast(0L) }
                Triple(knownCount, strangerCount, countActiveMonitors(module, serviceId, null))
            }
        }

        launch {
            val (knownCount, strangerCount, activeMonitors) = faceCountsDeferred.await()
            val totalCount = knownCount + strangerCount
            val kpis = listOf(
                DashboardKpiCardModel(
                    id = "face_total",
                    labelVi = "Tổng lượt nhận diện",
                    labelEn = "Total Recognitions",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(totalCount, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(totalCount, true),
                    accentColor = faceColor,
                    icon = DashboardKpiIcon.TOTAL
                ),
                DashboardKpiCardModel(
                    id = "face_known",
                    labelVi = "Đã định danh",
                    labelEn = "Identified",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(knownCount, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(knownCount, true),
                    accentColor = SuccessGreen,
                    icon = DashboardKpiIcon.USERS
                ),
                DashboardKpiCardModel(
                    id = "face_stranger",
                    labelVi = "Người lạ",
                    labelEn = "Strangers",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(strangerCount, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(strangerCount, true),
                    accentColor = ErrorRed,
                    icon = DashboardKpiIcon.STRANGER
                ),
                DashboardKpiCardModel(
                    id = "face_cameras",
                    labelVi = "Camera đang chạy",
                    labelEn = "Active Cameras",
                    valueVi = activeMonitors.toString(),
                    accentColor = InfoSkyDeep,
                    icon = DashboardKpiIcon.ACTIVE_CAMERAS
                )
            )
            updateSection(seq) { state ->
                state.copy(isKpiLoading = false, kpiCards = kpis)
            }
        }

        // Nhánh 3: Biểu đồ nhóm đối tượng
        launch {
            val groupCounts = groupCountJob.await()
            profileGroupsJob?.await()?.let { list ->
                if (list.isNotEmpty()) cachedProfileGroups = list
            }
            val (_, strangerCount, _) = faceCountsDeferred.await()
            val groupBars = AiDashboardDataUtils.buildFaceGroupBars(
                groupCounts = groupCounts,
                profileGroups = cachedProfileGroups,
                strangerCount = strangerCount,
                isEn = false
            )
            updateSection(seq) { state ->
                state.copy(
                    isSecondaryChartLoading = false,
                    secondaryChartTitleVi = "Phân bổ theo nhóm đối tượng",
                    secondaryChartTitleEn = "Visitor Group Breakdown",
                    secondaryChartBars = groupBars
                )
            }
        }

        // Nhánh 4: Biểu đồ camera
        launch {
            val allCams = knownCamJob.await() + strangerCamJob?.await().orEmpty()
            val cameras = resolveCameras(camerasDeferred)
            val allowedUuidsLower = UserPermissionManager.buildAllowedCameraUuids(cameras)
            val camNameMap = buildCameraNameMap(cameras)
            val cameraBars = AiDashboardDataUtils.buildCameraBars(
                rawCounts = allCams,
                cameraNameMap = camNameMap,
                allowedCameraUuidsLower = allowedUuidsLower,
                barColor = faceColor,
                unknownLabel = "Camera"
            )
            updateSection(seq) { state ->
                state.copy(
                    isCameraChartLoading = false,
                    cameraNameMap = camNameMap.ifEmpty { state.cameraNameMap },
                    cameraChartTitleVi = "Nhận diện theo camera",
                    cameraChartTitleEn = "Detections by Camera",
                    cameraChartIsDual = false,
                    cameraChartBars = cameraBars
                )
            }
        }
    }

    private suspend fun streamLprDashboard(
        seq: Long,
        module: AiModuleOption,
        fromMs: Long,
        toMs: Long,
        overviewFromMs: Long,
        serviceId: Int?,
        serviceIdParam: String?,
        overviewServiceId: String,
        buckets: DashboardChartBuckets,
        camerasDeferred: Deferred<List<CameraModel>>?
    ) = coroutineScope {
        val lprColor = AiTypeHelper.getAiColor(module.sensorType)

        // Dùng `vms-event/summary-by-time` (~30ms) thay vì `vehical/summary-by-time` (có thể chậm >11s trên server),
        // chỉ fallback sang `vehical/summary-by-time` ở nền nếu API nhanh trả về rỗng nhưng thực tế vẫn có xe.
        val vmsTrendJob = async {
            safeApiCall {
                dashboardRepository.getVmsEventSummaryByTime(fromMs, toMs, "sensor-license-plate", null, serviceIdParam)
            }.getOrNull()?.body().orEmpty()
        }
        val quickCountJob = async {
            safeApiCall { dashboardRepository.getVehicleCountByLabel(fromMs, toMs, serviceIdParam, "sensor-license-plate") }.getOrNull()?.body().orEmpty()
        }
        val prefixJob = async {
            safeApiCall { dashboardRepository.getVehicleCountByPrefix(fromMs, toMs, serviceIdParam) }.getOrNull()?.body().orEmpty()
        }
        val camJob = async {
            safeApiCall { dashboardRepository.getVmsEventCountByCamera(fromMs, toMs, "sensor-license-plate", null, serviceIdParam) }.getOrNull()?.body().orEmpty()
        }
        val overviewJob = async {
            safeApiCall { dashboardRepository.getVmsCountOverview(overviewServiceId, overviewFromMs, toMs, "sensor-license-plate", null) }.getOrNull()?.body().orEmpty()
        }

        val totalVehiclesDeferred = async {
            val quickCounts = quickCountJob.await()
            val overview = overviewJob.await()
            val breakdown = AiDashboardDataUtils.buildVehicleBreakdown(quickCounts)
            val total = if (breakdown.total > 0L) {
                breakdown.total
            } else {
                AiDashboardDataUtils.extractOverviewEventCount(overview, serviceId, "sensor-license-plate") ?: 0L
            }
            breakdown to total
        }

        // Nhánh 1: KPI 4 thẻ (~60-75ms)
        launch {
            val (vehicleBreakdown, totalVehicles) = totalVehiclesDeferred.await()
            val kpis = listOf(
                DashboardKpiCardModel(
                    id = "lpr_total",
                    labelVi = "Tổng số xe",
                    labelEn = "Total Vehicles",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(totalVehicles, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(totalVehicles, true),
                    accentColor = BrandAccent,
                    icon = DashboardKpiIcon.TOTAL
                ),
                DashboardKpiCardModel(
                    id = "lpr_cars",
                    labelVi = "Ô tô",
                    labelEn = "Cars",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(vehicleBreakdown.cars, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(vehicleBreakdown.cars, true),
                    accentColor = PurpleAccent,
                    icon = DashboardKpiIcon.CAR
                ),
                DashboardKpiCardModel(
                    id = "lpr_trucks",
                    labelVi = "Xe tải",
                    labelEn = "Trucks",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(vehicleBreakdown.trucks, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(vehicleBreakdown.trucks, true),
                    accentColor = WarningOrange,
                    icon = DashboardKpiIcon.TRUCK
                ),
                DashboardKpiCardModel(
                    id = "lpr_motorbikes",
                    labelVi = "Xe máy",
                    labelEn = "Motorbikes",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(vehicleBreakdown.motorbikes, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(vehicleBreakdown.motorbikes, true),
                    accentColor = InfoSkyDeep,
                    icon = DashboardKpiIcon.MOTORBIKE
                )
            )
            updateSection(seq) { state ->
                state.copy(isKpiLoading = false, kpiCards = kpis)
            }
        }

        // Nhánh 2: Biểu đồ lưu lượng xe theo thời gian (~31ms, chỉ fallback nếu có xe nhưng `vms-event` rỗng)
        launch {
            var stats = vmsTrendJob.await()
            if (stats.isEmpty()) {
                val (_, knownTotal) = totalVehiclesDeferred.await()
                if (knownTotal > 0L) {
                    stats = safeApiCall {
                        dashboardRepository.getVehicleSummaryByTime(fromMs, toMs, serviceIdParam)
                    }.getOrNull()?.body().orEmpty()
                }
            }
            val trendValues = AiDashboardDataUtils.aggregateTrendSeries(stats, buckets)
            updateSection(seq) { state ->
                state.copy(
                    isTrendLoading = false,
                    trendMode = DashboardTrendMode.SINGLE_AREA_LINE,
                    trendLabels = buckets.labels,
                    isHourlyTrend = buckets.isHourly,
                    primaryTrendValues = trendValues,
                    secondaryTrendValues = emptyList(),
                    primaryTrendColor = lprColor,
                    trendTitleVi = "Lưu lượng xe theo thời gian",
                    trendTitleEn = "Vehicle Traffic Over Time"
                )
            }
            // Nếu tổng KPI ban đầu bằng 0 nhưng chuỗi xu hướng có dữ liệu, bổ sung tổng số xe
            val trendSum = trendValues.sumOf { it.toLong() }
            if (trendSum > 0L) {
                val (_, knownTotal) = totalVehiclesDeferred.await()
                if (knownTotal <= 0L) {
                    val viVal = AiDashboardDataUtils.formatGroupedNumber(trendSum, false)
                    val enVal = AiDashboardDataUtils.formatGroupedNumber(trendSum, true)
                    updateSection(seq) { state ->
                        state.copy(
                            kpiCards = state.kpiCards.map { card ->
                                if (card.id == "lpr_total") card.copy(valueVi = viVal, valueEn = enVal) else card
                            }
                        )
                    }
                }
            }
        }

        // Nhánh 3: Biểu đồ biển số theo tỉnh thành (~75ms)
        launch {
            val prefixes = prefixJob.await()
            val provinceBars = AiDashboardDataUtils.buildProvinceBars(
                items = prefixes,
                barColor = lprColor,
                unknownLabel = "Không rõ"
            )
            updateSection(seq) { state ->
                state.copy(
                    isSecondaryChartLoading = false,
                    secondaryChartTitleVi = "Thống kê biển số theo tỉnh thành",
                    secondaryChartTitleEn = "Plates by Province",
                    secondaryChartBars = provinceBars
                )
            }
        }

        // Nhánh 4: Biểu đồ biển số theo camera (~74ms)
        launch {
            val cams = camJob.await()
            val cameras = resolveCameras(camerasDeferred)
            val allowedUuidsLower = UserPermissionManager.buildAllowedCameraUuids(cameras)
            val camNameMap = buildCameraNameMap(cameras)
            val cameraBars = AiDashboardDataUtils.buildCameraBars(
                rawCounts = cams,
                cameraNameMap = camNameMap,
                allowedCameraUuidsLower = allowedUuidsLower,
                barColor = lprColor,
                unknownLabel = "Camera"
            )
            updateSection(seq) { state ->
                state.copy(
                    isCameraChartLoading = false,
                    cameraNameMap = camNameMap.ifEmpty { state.cameraNameMap },
                    cameraChartTitleVi = "Thống kê biển số theo camera",
                    cameraChartTitleEn = "Plates by Camera",
                    cameraChartIsDual = false,
                    cameraChartBars = cameraBars
                )
            }
        }
    }

    private fun buildPersonInOutKpis(
        totalIn: Long,
        totalOut: Long,
        activeMonitors: Int,
        inColor: Color,
        outColor: Color,
        moduleColor: Color
    ): List<DashboardKpiCardModel> {
        val netOccupancy = (totalIn - totalOut).coerceAtLeast(0L)
        return listOf(
            DashboardKpiCardModel(
                id = "pio_in",
                labelVi = "Tổng lượt vào",
                labelEn = "Total In",
                valueVi = AiDashboardDataUtils.formatGroupedNumber(totalIn, false),
                valueEn = AiDashboardDataUtils.formatGroupedNumber(totalIn, true),
                accentColor = inColor,
                icon = DashboardKpiIcon.PERSON_IN
            ),
            DashboardKpiCardModel(
                id = "pio_out",
                labelVi = "Tổng lượt ra",
                labelEn = "Total Out",
                valueVi = AiDashboardDataUtils.formatGroupedNumber(totalOut, false),
                valueEn = AiDashboardDataUtils.formatGroupedNumber(totalOut, true),
                accentColor = outColor,
                icon = DashboardKpiIcon.PERSON_OUT
            ),
            DashboardKpiCardModel(
                id = "pio_net",
                labelVi = "Chênh lệch vào/ra",
                labelEn = "Net Occupancy",
                valueVi = AiDashboardDataUtils.formatGroupedNumber(netOccupancy, false),
                valueEn = AiDashboardDataUtils.formatGroupedNumber(netOccupancy, true),
                accentColor = moduleColor,
                icon = DashboardKpiIcon.BALANCE
            ),
            DashboardKpiCardModel(
                id = "pio_cams",
                labelVi = "Camera đang chạy",
                labelEn = "Active Cameras",
                valueVi = activeMonitors.toString(),
                accentColor = BrandAccent,
                icon = DashboardKpiIcon.ACTIVE_CAMERAS
            )
        )
    }

    private suspend fun streamPersonInOutDashboard(
        seq: Long,
        module: AiModuleOption,
        fromMs: Long,
        toMs: Long,
        overviewFromMs: Long,
        serviceId: Int?,
        serviceIdParam: String?,
        overviewServiceId: String,
        buckets: DashboardChartBuckets,
        camerasDeferred: Deferred<List<CameraModel>>?
    ) = coroutineScope {
        val inColor = AiTypeHelper.getAiColor("sensor-person-in")
        val outColor = AiTypeHelper.getAiColor("sensor-person-out")
        val moduleColor = AiTypeHelper.getAiColor(module.sensorType)
        val isCameraRestricted = UserPermissionManager.isCustomCameraPermission()

        val inStatsJob = async {
            safeApiCall { dashboardRepository.getVmsEventSummaryByTime(fromMs, toMs, "sensor-person-in", null, serviceIdParam) }.getOrNull()?.body().orEmpty()
        }
        val outStatsJob = async {
            safeApiCall { dashboardRepository.getVmsEventSummaryByTime(fromMs, toMs, "sensor-person-out", null, serviceIdParam) }.getOrNull()?.body().orEmpty()
        }
        val inCamJob = async {
            safeApiCall { dashboardRepository.getVmsEventCountByCamera(fromMs, toMs, "sensor-person-in", null, serviceIdParam) }.getOrNull()?.body().orEmpty()
        }
        val outCamJob = async {
            safeApiCall { dashboardRepository.getVmsEventCountByCamera(fromMs, toMs, "sensor-person-out", null, serviceIdParam) }.getOrNull()?.body().orEmpty()
        }
        val inOverviewJob = async {
            safeApiCall { dashboardRepository.getVmsCountOverview(overviewServiceId, overviewFromMs, toMs, "sensor-person-in", null) }.getOrNull()?.body().orEmpty()
        }
        val outOverviewJob = async {
            safeApiCall { dashboardRepository.getVmsCountOverview(overviewServiceId, overviewFromMs, toMs, "sensor-person-out", null) }.getOrNull()?.body().orEmpty()
        }

        val trendsDeferred = async {
            val inTrend = AiDashboardDataUtils.aggregateTrendSeries(inStatsJob.await(), buckets)
            val outTrend = AiDashboardDataUtils.aggregateTrendSeries(outStatsJob.await(), buckets)
            inTrend to outTrend
        }

        // Nhánh 1: Biểu đồ cột đôi vào/ra
        launch {
            val (inTrend, outTrend) = trendsDeferred.await()
            updateSection(seq) { state ->
                state.copy(
                    isTrendLoading = false,
                    trendMode = DashboardTrendMode.DUAL_IN_OUT_BAR,
                    trendLabels = buckets.labels,
                    isHourlyTrend = buckets.isHourly,
                    primaryTrendValues = inTrend,
                    secondaryTrendValues = outTrend,
                    primaryTrendColor = inColor,
                    secondaryTrendColor = outColor,
                    trendTitleVi = "Phân bổ lượt vào ra theo thời gian",
                    trendTitleEn = "In / Out Trend Over Time"
                )
            }
        }

        // Nhánh 2: KPI vào/ra (nếu không bị giới hạn camera -> hiển thị ngay không chờ `count-by-camera`)
        if (!isCameraRestricted) {
            launch {
                val (inTrend, outTrend) = trendsDeferred.await()
                val inOverview = inOverviewJob.await()
                val outOverview = outOverviewJob.await()
                val totalIn = maxOf(
                    AiDashboardDataUtils.extractOverviewEventCount(inOverview, serviceId, "sensor-person-in") ?: 0L,
                    inTrend.sumOf { it.toLong() }
                )
                val totalOut = maxOf(
                    AiDashboardDataUtils.extractOverviewEventCount(outOverview, serviceId, "sensor-person-out") ?: 0L,
                    outTrend.sumOf { it.toLong() }
                )
                val activeMonitors = countActiveMonitors(module, serviceId, null)
                val kpis = buildPersonInOutKpis(totalIn, totalOut, activeMonitors, inColor, outColor, moduleColor)
                updateSection(seq) { state ->
                    state.copy(isKpiLoading = false, kpiCards = kpis)
                }
            }
        }

        // Nhánh 3: Biểu đồ camera vào/ra
        launch {
            val inCams = inCamJob.await()
            val outCams = outCamJob.await()
            val cameras = resolveCameras(camerasDeferred)
            val allowedUuidsLower = UserPermissionManager.buildAllowedCameraUuids(cameras)
            val camNameMap = buildCameraNameMap(cameras)
            val dualCameraBars = AiDashboardDataUtils.buildDualCameraBars(
                inCounts = inCams,
                outCounts = outCams,
                cameraNameMap = camNameMap,
                allowedCameraUuidsLower = allowedUuidsLower,
                inColor = inColor,
                outColor = outColor,
                unknownLabel = "Camera"
            )
            updateSection(seq) { state ->
                state.copy(
                    isCameraChartLoading = false,
                    cameraNameMap = camNameMap.ifEmpty { state.cameraNameMap },
                    cameraChartTitleVi = "Phân bổ lượt vào ra theo camera",
                    cameraChartTitleEn = "In / Out by Camera",
                    cameraChartIsDual = true,
                    cameraChartBars = dualCameraBars
                )
            }

            if (allowedUuidsLower != null) {
                val totalIn = inCams.sumOf { if (it.cameraUUID.trim().lowercase() in allowedUuidsLower) it.count.toLong().coerceAtLeast(0L) else 0L }
                val totalOut = outCams.sumOf { if (it.cameraUUID.trim().lowercase() in allowedUuidsLower) it.count.toLong().coerceAtLeast(0L) else 0L }
                val activeMonitors = countActiveMonitors(module, serviceId, allowedUuidsLower)
                val kpis = buildPersonInOutKpis(totalIn, totalOut, activeMonitors, inColor, outColor, moduleColor)
                updateSection(seq) { state ->
                    state.copy(isKpiLoading = false, kpiCards = kpis)
                }
            }
        }
    }

    private suspend fun streamUniformDashboard(
        seq: Long,
        module: AiModuleOption,
        fromMs: Long,
        toMs: Long,
        overviewFromMs: Long,
        serviceId: Int?,
        serviceIdParam: String?,
        overviewServiceId: String,
        buckets: DashboardChartBuckets,
        camerasDeferred: Deferred<List<CameraModel>>?
    ) = coroutineScope {
        launch {
            streamStandardModuleDashboard(
                seq = seq,
                module = module,
                fromMs = fromMs,
                toMs = toMs,
                overviewFromMs = overviewFromMs,
                serviceId = serviceId,
                serviceIdParam = serviceIdParam,
                overviewServiceId = overviewServiceId,
                buckets = buckets,
                camerasDeferred = camerasDeferred
            )
        }
        launch {
            val labelCounts = safeApiCall {
                dashboardRepository.getUniformCountByLabel(fromMs, toMs, serviceIdParam)
            }.getOrNull()?.body().orEmpty()
            val labelBars = AiDashboardDataUtils.buildUniformLabelBars(labelCounts, isEn = false)
            updateSection(seq) { state ->
                state.copy(
                    isSecondaryChartLoading = false,
                    secondaryChartTitleVi = "Phân bổ theo nhãn trang phục",
                    secondaryChartTitleEn = "Uniform Label Distribution",
                    secondaryChartBars = labelBars
                )
            }
        }
    }

    private suspend fun streamVehicleDashboard(
        seq: Long,
        module: AiModuleOption,
        fromMs: Long,
        toMs: Long,
        overviewFromMs: Long,
        serviceId: Int?,
        serviceIdParam: String?,
        overviewServiceId: String,
        buckets: DashboardChartBuckets,
        camerasDeferred: Deferred<List<CameraModel>>?
    ) = coroutineScope {
        val quickCountJob = async {
            safeApiCall {
                dashboardRepository.getVehicleCountByLabel(fromMs, toMs, serviceIdParam, "sensor-vehicle-camera")
            }.getOrNull()?.body().orEmpty()
        }
        val baseJob = launch {
            streamStandardModuleDashboard(
                seq = seq,
                module = module,
                fromMs = fromMs,
                toMs = toMs,
                overviewFromMs = overviewFromMs,
                serviceId = serviceId,
                serviceIdParam = serviceIdParam,
                overviewServiceId = overviewServiceId,
                buckets = buckets,
                camerasDeferred = camerasDeferred,
                emitKpi = true
            )
        }
        launch {
            val quickCounts = quickCountJob.await()
            if (quickCounts.isEmpty()) return@launch
            baseJob.join()
            val breakdown = AiDashboardDataUtils.buildVehicleBreakdown(quickCounts)
            val fallbackTotal = _uiState.value.primaryTrendValues.sumOf { it.toLong() }
            val total = if (breakdown.total > 0L) breakdown.total else fallbackTotal
            val kpis = listOf(
                DashboardKpiCardModel(
                    id = "veh_total",
                    labelVi = "Tổng phương tiện",
                    labelEn = "Total Vehicles",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(total, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(total, true),
                    accentColor = AiTypeHelper.getAiColor(module.sensorType),
                    icon = DashboardKpiIcon.TOTAL
                ),
                DashboardKpiCardModel(
                    id = "veh_cars",
                    labelVi = "Ô tô",
                    labelEn = "Cars",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(breakdown.cars, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(breakdown.cars, true),
                    accentColor = PurpleAccent,
                    icon = DashboardKpiIcon.CAR
                ),
                DashboardKpiCardModel(
                    id = "veh_trucks",
                    labelVi = "Xe tải",
                    labelEn = "Trucks",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(breakdown.trucks, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(breakdown.trucks, true),
                    accentColor = WarningOrange,
                    icon = DashboardKpiIcon.TRUCK
                ),
                DashboardKpiCardModel(
                    id = "veh_motorbikes",
                    labelVi = "Xe máy",
                    labelEn = "Motorbikes",
                    valueVi = AiDashboardDataUtils.formatGroupedNumber(breakdown.motorbikes, false),
                    valueEn = AiDashboardDataUtils.formatGroupedNumber(breakdown.motorbikes, true),
                    accentColor = InfoSkyDeep,
                    icon = DashboardKpiIcon.MOTORBIKE
                )
            )
            updateSection(seq) { state ->
                state.copy(isKpiLoading = false, kpiCards = kpis)
            }
        }
    }

    companion object {
        private const val TAG = "AiDashboardViewModel"
        private const val RECENT_EVENTS_FETCH_LIMIT = 15
        private const val RECENT_EVENTS_DISPLAY_LIMIT = 6
        private const val CACHE_TTL_MS = 45_000L
        private const val MAX_CACHE_ENTRIES = 24
        private const val MONITOR_PROBE_TIMEOUT_MS = 2_500L
        private const val MONITORS_REFRESH_COOLDOWN_MS = 180_000L

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = (this[APPLICATION_KEY] as TenliApp)
                AiDashboardViewModel(
                    application = application,
                    dashboardRepository = application.container.dashboardRepository
                )
            }
        }
    }
}
