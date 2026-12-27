package com.tenli.oneview.data.repository

import android.content.Context
import androidx.core.content.edit
import com.tenli.oneview.data.local.CachedHomeData
import com.tenli.oneview.data.local.EventCacheManager
import com.tenli.oneview.data.local.GlobalData
import com.tenli.oneview.data.local.HomeCacheManager
import com.tenli.oneview.data.local.MonitorCacheManager
import com.tenli.oneview.data.network.ApiProvider
import com.tenli.oneview.data.network.api.AiApi
import com.tenli.oneview.data.network.api.BsApi
import com.tenli.oneview.data.network.api.EventApi
import com.tenli.oneview.data.network.api.VmsApi
import com.tenli.oneview.model.network.AIServiceModel
import com.tenli.oneview.model.network.BsProfileGroupModel
import com.tenli.oneview.model.network.BsProfileModel
import com.tenli.oneview.model.network.CameraImageLinkModel
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.EventProfileGroupCountModel
import com.tenli.oneview.model.network.Monitor
import com.tenli.oneview.model.network.UniformCountByLabelModel
import com.tenli.oneview.model.network.VehicleCountByPrefixModel
import com.tenli.oneview.model.network.VehicleQuickCountModel
import com.tenli.oneview.model.network.VmsCountOverviewModel
import com.tenli.oneview.model.network.VmsEventCountByCameraModel
import com.tenli.oneview.model.network.VmsEventCountByTypeModel
import com.tenli.oneview.model.network.VmsEventStatisticalOverTimeModel
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.util.safeApiCall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.Response

/**
 * Repository quản lý dữ liệu Trang chủ (Dashboard):
 * Điều phối giữa RAM/Disk Cache ([HomeCacheManager], [EventCacheManager]) và các API dịch vụ ([BsApi], [VmsApi], [EventApi], [AiApi]).
 */
class DashboardRepository(
    private val context: Context,
    private val vmsApiProvider: () -> VmsApi = { ApiProvider.vmsApi },
    private val eventApiProvider: () -> EventApi = { ApiProvider.eventApi },
    private val bsApiProvider: () -> BsApi = { ApiProvider.bsApi },
    private val aiApiProvider: () -> AiApi = { ApiProvider.fastAiApi }
) {
    private val appContext: Context = context.applicationContext
    private val vmsApi: VmsApi get() = vmsApiProvider()
    private val eventApi: EventApi get() = eventApiProvider()
    private val bsApi: BsApi get() = bsApiProvider()
    private val aiApi: AiApi get() = aiApiProvider()

    fun getSelectedDashboardModuleKey(): String? =
        GlobalData.preferences.getString(PREF_DASHBOARD_SELECTED_MODULE_KEY, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }

    fun setSelectedDashboardModuleKey(moduleKey: String) {
        GlobalData.preferences.edit {
            putString(PREF_DASHBOARD_SELECTED_MODULE_KEY, moduleKey)
        }
    }

    fun isListViewMode(): Boolean =
        GlobalData.preferences.getString(PREF_VIEW_MODE, "list") != "grid"

    fun setListViewMode(isList: Boolean) {
        GlobalData.preferences.edit {
            putString(PREF_VIEW_MODE, if (isList) "list" else "grid")
        }
    }

    fun getHomeDataInMemory(
        filter: TimeFilter,
        serviceId: Int?,
        customDateStartMs: Long = TimeFilter.customDateStartMs,
        customDateEndMs: Long = TimeFilter.customDateEndMs,
        customRangeFromMs: Long = TimeFilter.customRangeFromMs,
        customRangeToMs: Long = TimeFilter.customRangeToMs
    ): CachedHomeData? =
        HomeCacheManager.getHomeDataInMemory(
            filter = filter,
            serviceId = serviceId,
            customDateStartMs = customDateStartMs,
            customDateEndMs = customDateEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )

    suspend fun getHomeData(
        filter: TimeFilter,
        serviceId: Int?,
        customDateStartMs: Long = TimeFilter.customDateStartMs,
        customDateEndMs: Long = TimeFilter.customDateEndMs,
        customRangeFromMs: Long = TimeFilter.customRangeFromMs,
        customRangeToMs: Long = TimeFilter.customRangeToMs
    ): CachedHomeData? =
        HomeCacheManager.getHomeData(
            context = appContext,
            filter = filter,
            serviceId = serviceId,
            customDateStartMs = customDateStartMs,
            customDateEndMs = customDateEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )

    suspend fun saveHomeData(
        filter: TimeFilter,
        serviceId: Int?,
        data: CachedHomeData,
        customDateStartMs: Long = TimeFilter.customDateStartMs,
        customDateEndMs: Long = TimeFilter.customDateEndMs,
        customRangeFromMs: Long = TimeFilter.customRangeFromMs,
        customRangeToMs: Long = TimeFilter.customRangeToMs
    ) {
        HomeCacheManager.saveHomeData(
            context = appContext,
            filter = filter,
            serviceId = serviceId,
            data = data,
            customDateStartMs = customDateStartMs,
            customDateEndMs = customDateEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )
    }

    fun getCamerasInMemory(): List<CameraModel> =
        EventCacheManager.getCamerasInMemory()

    fun getAiServicesInMemory(): List<AIServiceModel> =
        EventCacheManager.getAiServicesInMemory()

    fun cacheInMemory(
        events: List<EventData> = emptyList(),
        cameras: List<CameraModel> = emptyList(),
        aiServices: List<AIServiceModel> = emptyList(),
        fromNetwork: Boolean = false
    ) {
        EventCacheManager.cacheInMemory(
            events = events,
            cameras = cameras,
            aiServices = aiServices,
            fromNetwork = fromNetwork
        )
    }

    fun cacheClickedEvent(
        event: EventData,
        cameras: List<CameraModel>,
        aiServices: List<AIServiceModel>
    ) {
        EventCacheManager.cacheClickedEvent(
            event = event,
            cameras = cameras,
            aiServices = aiServices
        )
    }

    suspend fun prewarmProfilesIfNeeded() {
        val expectedGen = com.tenli.oneview.data.local.UserSession.sessionGeneration
        val needProfiles = AiTypeHelper.isAiTypeEnabled("logic-face") ||
            AiTypeHelper.isAiTypeEnabled("sensor-uniform-camera")
        if (!needProfiles) return
        if (EventCacheManager.getProfilesInMemory().isNotEmpty()) return
        prewarmProfilesMutex.withLock {
            if (EventCacheManager.getProfilesInMemory().isNotEmpty()) return
            coroutineScope {
                val profilesDeferred = async { safeApiCall { bsApi.getProfileList() }.getOrNull()?.body().orEmpty() }
                val groupsDeferred = async { safeApiCall { bsApi.getProfileGroupList() }.getOrNull()?.body().orEmpty() }
                val profiles = profilesDeferred.await()
                val groups = groupsDeferred.await()
                if ((profiles.isNotEmpty() || groups.isNotEmpty()) &&
                    com.tenli.oneview.data.local.UserSession.sessionGeneration == expectedGen
                ) {
                    EventCacheManager.saveProfilesCache(appContext, profiles, groups)
                }
            }
        }
    }

    suspend fun getVmsCountOverview(
        serviceId: String,
        fromTime: Long,
        toTime: Long,
        eventType: String? = null,
        dataEventType: String? = null
    ): Response<List<VmsCountOverviewModel>> =
        bsApi.getVmsCountOverview(
            serviceId = serviceId,
            fromTime = fromTime,
            toTime = toTime,
            eventType = eventType,
            dataEventType = dataEventType
        )

    suspend fun getVmsEventCountByType(
        fromTime: Long,
        toTime: Long,
        serviceId: String?
    ): Response<List<VmsEventCountByTypeModel>> =
        bsApi.getVmsEventCountByType(fromTime = fromTime, toTime = toTime, serviceId = serviceId)

    suspend fun getVmsEventSummaryByTime(
        fromTime: Long,
        toTime: Long,
        eventType: String? = null,
        dataEventType: String? = null,
        serviceId: String? = null
    ): Response<List<VmsEventStatisticalOverTimeModel>> =
        bsApi.getVmsEventSummaryByTime(
            fromTime = fromTime,
            toTime = toTime,
            eventType = eventType,
            dataEventType = dataEventType,
            serviceId = serviceId
        )

    suspend fun getVmsEventCountByCamera(
        fromTime: Long,
        toTime: Long,
        eventType: String? = null,
        dataEventType: String? = null,
        serviceId: String? = null
    ): Response<List<VmsEventCountByCameraModel>> =
        bsApi.getVmsEventCountByCamera(
            fromTime = fromTime,
            toTime = toTime,
            eventType = eventType,
            dataEventType = dataEventType,
            serviceId = serviceId
        )

    suspend fun getVehicleSummaryByTime(
        fromTime: Long,
        toTime: Long,
        serviceId: String? = null
    ): Response<List<VmsEventStatisticalOverTimeModel>> =
        bsApi.getVehicleSummaryByTime(
            fromTime = fromTime,
            toTime = toTime,
            serviceId = serviceId
        )

    suspend fun getVehicleCountByLabel(
        fromTime: Long,
        toTime: Long,
        serviceId: String? = null,
        eventType: String? = null
    ): Response<List<VehicleQuickCountModel>> =
        bsApi.getVehicleCountByLabel(
            fromTime = fromTime,
            toTime = toTime,
            serviceId = serviceId,
            eventType = eventType
        )

    suspend fun getVehicleCountByPrefix(
        fromTime: Long,
        toTime: Long,
        serviceId: String? = null
    ): Response<List<VehicleCountByPrefixModel>> =
        bsApi.getVehicleCountByPrefix(
            fromTime = fromTime,
            toTime = toTime,
            serviceId = serviceId
        )

    suspend fun getUniformCountByLabel(
        fromTime: Long,
        toTime: Long,
        serviceId: String? = null
    ): Response<List<UniformCountByLabelModel>> =
        bsApi.getUniformCountByLabel(
            fromTime = fromTime,
            toTime = toTime,
            serviceId = serviceId
        )

    suspend fun getEventProfileGroupCount(
        eventType: String = "logic-face",
        recursive: Boolean = true,
        fromTime: Long,
        toTime: Long,
        serviceId: String? = null
    ): Response<List<EventProfileGroupCountModel>> =
        bsApi.getEventProfileGroupCount(
            eventType = eventType,
            recursive = recursive,
            fromTime = fromTime,
            toTime = toTime,
            serviceId = serviceId
        )

    suspend fun getProfileGroupList(): Response<List<BsProfileGroupModel>> =
        bsApi.getProfileGroupList()

    suspend fun getProfileListAll(): List<BsProfileModel> {
        val expectedGen = com.tenli.oneview.data.local.UserSession.sessionGeneration
        val accumulated = ArrayList<BsProfileModel>()
        val seenKeys = HashSet<String>()
        var offset = 0
        var pageCount = 0

        while (pageCount < MAX_PROFILE_PAGES) {
            pageCount++
            val batch = safeApiCall {
                bsApi.getProfileList(mode = "detail", limit = PROFILE_FETCH_LIMIT, offset = offset)
            }.getOrNull()?.body() ?: break

            var addedInBatch = 0
            for (item in batch) {
                val key = item.uuid?.takeIf { it.isNotBlank() } ?: item.id?.toString()
                if (key != null && !seenKeys.add(key)) continue
                accumulated.add(item)
                addedInBatch++
            }

            if (batch.size < PROFILE_FETCH_LIMIT || batch.size > PROFILE_FETCH_LIMIT || addedInBatch == 0) {
                break
            }
            offset += PROFILE_FETCH_LIMIT
        }

        if (accumulated.isEmpty()) {
            val fallback = safeApiCall { bsApi.getProfileList() }.getOrNull()?.body().orEmpty()
            if (fallback.isNotEmpty()) {
                if (com.tenli.oneview.data.local.UserSession.sessionGeneration == expectedGen) {
                    EventCacheManager.cacheProfilesInMemory(fallback, emptyList())
                }
                return fallback
            }
        } else if (com.tenli.oneview.data.local.UserSession.sessionGeneration == expectedGen) {
            EventCacheManager.cacheProfilesInMemory(accumulated, emptyList())
        }
        return accumulated
    }

    fun getProfilesInMemory(): List<BsProfileModel> =
        EventCacheManager.getProfilesInMemory()

    fun getProfileGroupsInMemory(): List<BsProfileGroupModel> =
        EventCacheManager.getProfileGroupsInMemory()

    fun cacheProfilesInMemory(
        profiles: List<BsProfileModel> = emptyList(),
        groups: List<BsProfileGroupModel> = emptyList()
    ) {
        EventCacheManager.cacheProfilesInMemory(profiles, groups)
    }

    suspend fun getCameraList(): Response<List<CameraModel>> =
        vmsApi.getCameraList()

    suspend fun getAIServiceList(): Response<List<AIServiceModel>> =
        eventApi.getAIServiceList()

    suspend fun getEventDataList(
        count: Int,
        lastId: Int?,
        from: Long,
        to: Long,
        serviceId: Int?,
        type: String? = null
    ): Response<List<EventData>> =
        eventApi.getDataList(
            count = count,
            lastId = lastId,
            from = from,
            to = to,
            serviceId = serviceId,
            type = type
        )

    suspend fun getMonitorList(): Response<List<Monitor>> =
        aiApi.getMonitorList()

    suspend fun getMonitorListExt(url: String, authHeader: String): Response<List<Monitor>> =
        aiApi.getMonitorListExt(url = url, authHeader = authHeader)

    fun getFavoriteCameraIds(): Set<Int> =
        MonitorCacheManager.readFavoriteCameraIds()

    val favoriteCameraIdsFlow: StateFlow<Set<Int>>
        get() = MonitorCacheManager.favoriteCameraIdsFlow

    val snapshotUpdatesFlow: SharedFlow<Pair<Int, String>>
        get() = MonitorCacheManager.snapshotUpdates

    fun getCachedCameraImageLinkInMemory(cameraId: Int): String? =
        MonitorCacheManager.getCachedCameraImageLinkInMemory(cameraId)

    suspend fun getCachedCameraImageLink(cameraId: Int): String? =
        withContext(Dispatchers.IO) {
            MonitorCacheManager.getCachedCameraImageLink(appContext, cameraId)
        }

    fun setCachedCameraImageLink(cameraId: Int, link: String) {
        MonitorCacheManager.setCachedCameraImageLink(appContext, cameraId, link)
    }

    suspend fun getCameraImageLink(cameraId: Int): Response<CameraImageLinkModel> =
        vmsApi.getCameraImageLink(cameraId)

    companion object {
        const val PREF_DASHBOARD_SELECTED_MODULE_KEY = "dashboard_selected_ai_module_key"
        private const val PREF_VIEW_MODE = "mobile_event_view_mode"
        private const val PROFILE_FETCH_LIMIT = 1000
        private const val MAX_PROFILE_PAGES = 100
        private val prewarmProfilesMutex = Mutex()
    }
}
