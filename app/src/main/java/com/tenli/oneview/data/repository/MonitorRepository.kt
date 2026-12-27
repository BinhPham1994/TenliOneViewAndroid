package com.tenli.oneview.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.os.Looper
import androidx.core.content.edit
import com.tenli.oneview.data.local.CachedMonitorData
import com.tenli.oneview.data.local.EventCacheManager
import com.tenli.oneview.data.local.GlobalData
import com.tenli.oneview.data.local.MonitorCacheManager
import com.tenli.oneview.data.network.ApiProvider
import com.tenli.oneview.data.network.api.EventApi
import com.tenli.oneview.data.network.api.VmsApi
import com.tenli.oneview.model.network.AIServiceModel
import com.tenli.oneview.model.network.CameraGroupModel
import com.tenli.oneview.model.network.CameraImageLinkModel
import com.tenli.oneview.model.network.CameraInGroupModel
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.LiveStreamModel
import com.tenli.oneview.model.network.VMSServiceModel
import com.tenli.oneview.model.network.VideoModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import retrofit2.Response

/**
 * Repository quản lý dữ liệu Giám sát Camera (Cây VMS/Group/Camera, Snapshot, LiveStream, Xem lại & Sự kiện của Camera):
 * Đóng gói truy cập RAM/Disk Cache ([MonitorCacheManager], [EventCacheManager]) và các API ([VmsApi], [EventApi]).
 */
class MonitorRepository(
    private val context: Context,
    private val vmsApiProvider: () -> VmsApi = { ApiProvider.vmsApi },
    private val eventApiProvider: () -> EventApi = { ApiProvider.eventApi }
) {
    private val appContext: Context = context.applicationContext
    private val vmsApi: VmsApi get() = vmsApiProvider()
    private val eventApi: EventApi get() = eventApiProvider()

    val snapshotUpdates: SharedFlow<Pair<Int, String>>
        get() = MonitorCacheManager.snapshotUpdates

    val favoriteCameraIdsFlow: StateFlow<Set<Int>>
        get() = MonitorCacheManager.favoriteCameraIdsFlow

    val failedPlaybackThumbUrls: MutableSet<String>
        get() = MonitorCacheManager.failedPlaybackThumbUrls

    fun getExpandedNodesPref(): Set<String> =
        GlobalData.preferences.getStringSet(PREF_EXPANDED_NODES, emptySet()) ?: emptySet()

    fun saveExpandedNodesPref(nodes: Set<String>) {
        GlobalData.preferences.edit { putStringSet(PREF_EXPANDED_NODES, nodes) }
    }

    fun saveGridSizePref(size: Int) {
        GlobalData.preferences.edit { putInt(PREF_GRID_SIZE, size) }
    }

    fun saveSelectedCameraIdsPref(idsCsv: String, firstCameraId: Int?) {
        GlobalData.preferences.edit {
            putString(PREF_GRID_CAMERA_IDS, idsCsv)
            if (firstCameraId != null) {
                putInt(PREF_CAMERA_ID, firstCameraId)
            } else {
                remove(PREF_CAMERA_ID)
            }
        }
    }

    fun getFavoriteCameraIds(): Set<Int> =
        MonitorCacheManager.readFavoriteCameraIds()

    fun saveFavoriteCameraIds(ids: Set<Int>) {
        MonitorCacheManager.writeFavoriteCameraIds(ids)
    }

    fun getMonitorDataInMemory(): CachedMonitorData? =
        MonitorCacheManager.getMonitorDataInMemory()

    suspend fun getMonitorData(): CachedMonitorData? =
        MonitorCacheManager.getMonitorData(appContext)

    suspend fun saveMonitorData(data: CachedMonitorData) {
        MonitorCacheManager.saveMonitorData(appContext, data)
    }

    fun isSnapshotsLoadedInMemory(): Boolean =
        MonitorCacheManager.isSnapshotsLoadedInMemory()

    fun getCachedCameraImageLinkInMemory(cameraId: Int): String? =
        MonitorCacheManager.getCachedCameraImageLinkInMemory(cameraId)

    fun getCachedCameraImageLink(cameraId: Int): String? {
        if (!MonitorCacheManager.isSnapshotsLoadedInMemory() && Looper.myLooper() == Looper.getMainLooper()) {
            MonitorCacheManager.preloadSnapshotsAsync(appContext)
            return MonitorCacheManager.getCachedCameraImageLinkInMemory(cameraId)
        }
        return MonitorCacheManager.getCachedCameraImageLink(appContext, cameraId)
    }

    suspend fun getCachedCameraImageLinkAsync(cameraId: Int): String? =
        withContext(Dispatchers.IO) {
            MonitorCacheManager.getCachedCameraImageLink(appContext, cameraId)
        }

    fun isSnapshotCacheFresh(cameraId: Int): Boolean {
        if (!MonitorCacheManager.isSnapshotsLoadedInMemory() && Looper.myLooper() == Looper.getMainLooper()) {
            MonitorCacheManager.preloadSnapshotsAsync(appContext)
            return MonitorCacheManager.isSnapshotCacheFreshInMemory(cameraId)
        }
        return MonitorCacheManager.isSnapshotCacheFresh(appContext, cameraId)
    }

    fun markSnapshotCheckedInSession(cameraId: Int) {
        MonitorCacheManager.markSnapshotCheckedInSession(cameraId)
    }

    fun setCachedCameraImageLink(cameraId: Int, link: String) {
        if (!MonitorCacheManager.isSnapshotsLoadedInMemory() && Looper.myLooper() == Looper.getMainLooper()) {
            MonitorCacheManager.setCachedCameraImageLinkAsync(appContext, cameraId, link)
            return
        }
        MonitorCacheManager.setCachedCameraImageLink(appContext, cameraId, link)
    }

    fun removeCachedCameraImageLink(cameraId: Int) {
        MonitorCacheManager.removeCachedCameraImageLink(appContext, cameraId)
    }

    fun saveCapturedCameraFrame(cameraId: Int, bitmap: Bitmap) {
        MonitorCacheManager.saveCapturedCameraFrame(appContext, cameraId, bitmap)
    }

    fun getCamerasInMemory(): List<CameraModel> =
        EventCacheManager.getCamerasInMemory()

    fun getCameraFitOriginalRatioInMemory(cameraId: Int): Boolean? =
        MonitorCacheManager.getCameraFitOriginalRatioInMemory(cameraId)

    suspend fun getCameraFitOriginalRatio(cameraId: Int): Boolean =
        MonitorCacheManager.getCameraFitOriginalRatio(appContext, cameraId)

    fun setCameraFitOriginalRatio(cameraId: Int, isOriginalRatio: Boolean) {
        MonitorCacheManager.setCameraFitOriginalRatio(appContext, cameraId, isOriginalRatio)
    }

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

    fun cacheClickedCameraEvent(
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

    suspend fun getVMSServiceList(): Response<List<VMSServiceModel>> =
        vmsApi.getVMSServiceList()

    suspend fun getCameraGroupList(): Response<List<CameraGroupModel>> =
        vmsApi.getCameraGroupList()

    suspend fun getCameraList(): Response<List<CameraModel>> =
        vmsApi.getCameraList()

    suspend fun getCameraInGroupList(): Response<List<CameraInGroupModel>> =
        vmsApi.getCameraInGroupList()

    suspend fun getAIServiceList(): Response<List<AIServiceModel>> =
        eventApi.getAIServiceList()

    suspend fun getCameraImageLink(cameraId: Int): Response<CameraImageLinkModel> =
        vmsApi.getCameraImageLink(cameraId = cameraId)

    suspend fun createLiveStream(request: LiveStreamModel): Response<LiveStreamModel> =
        vmsApi.createLiveStream(request)

    suspend fun getVideoList(
        camera: Int,
        count: Int,
        from: String? = null,
        to: String? = null,
        channel: String = "main"
    ): Response<List<VideoModel>> =
        vmsApi.getVideoList(
            camera = camera,
            count = count,
            from = from,
            to = to,
            channel = channel
        )

    suspend fun getEventDataList(
        lastId: Int? = null,
        count: Int? = null,
        from: Long? = null,
        to: Long? = null,
        serviceId: Int? = null,
        cameraUUID: String? = null,
        type: String? = null
    ): Response<List<EventData>> =
        eventApi.getDataList(
            lastId = lastId,
            count = count,
            from = from,
            to = to,
            serviceId = serviceId,
            cameraUUID = cameraUUID,
            type = type
        )

    companion object {
        private const val PREF_EXPANDED_NODES = "saved_expanded_nodes"
        private const val PREF_GRID_SIZE = "saved_monitor_grid_size"
        private const val PREF_GRID_CAMERA_IDS = "saved_monitor_grid_camera_ids"
        private const val PREF_CAMERA_ID = "saved_monitor_camera_id"
    }
}
