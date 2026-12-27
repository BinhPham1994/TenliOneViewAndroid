package com.tenli.oneview.ui.features.event.detail

import android.app.Application
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.tenli.oneview.TenliApp
import com.tenli.oneview.data.local.UserPermissionManager
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.data.repository.EventRepository
import com.tenli.oneview.model.network.AIServiceModel
import com.tenli.oneview.model.network.BsProfileGroupModel
import com.tenli.oneview.model.network.BsProfileModel
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.DataSearchPlateModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.LiveStreamModel
import com.tenli.oneview.model.network.ParamPlateModel
import com.tenli.oneview.ui.component.MobileTopPopupManager
import com.tenli.oneview.ui.features.event.buildCameraNameMap
import com.tenli.oneview.ui.features.event.cameraUuidOrNull
import com.tenli.oneview.ui.features.event.directProfileUuid
import com.tenli.oneview.ui.features.event.eventTimeToSeconds
import com.tenli.oneview.ui.features.event.resolveCameraForEvent
import com.tenli.oneview.ui.features.event.uniqueKey
import com.tenli.oneview.ui.utils.LocaleManager
import com.tenli.oneview.ui.utils.MediaActionHelper
import com.tenli.oneview.util.BackendHttpException
import com.tenli.oneview.util.safeApiCall
import com.tenli.oneview.util.toUserFriendlyMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class EventDetailUiState(
    val event: EventData? = null,
    val camera: CameraModel? = null,
    val cameraList: List<CameraModel> = emptyList(),
    val cameraNameMap: Map<String, String> = emptyMap(),
    val relatedEvents: List<EventData> = emptyList(),
    val isJourneyLoading: Boolean = false,
    val selectedJourneyPeriod: JourneyPeriod = JourneyPeriod.TODAY,
    val customDateStartMs: Long = defaultStartOfDayMs(),
    val customDateEndMs: Long = defaultEndOfDayMs(),
    val customRangeFromMs: Long = System.currentTimeMillis() - 24L * 3600L * 1000L,
    val customRangeToMs: Long = System.currentTimeMillis(),
    val showRelatedPlates: Boolean = false,
    val relatedPlatesLoading: Boolean = false,
    val licensePlateEvents: List<EventData> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val liveStreamUrl: String? = null,
    val liveStreamLoading: Boolean = false,
    val liveStreamError: String? = null,
    val liveStreamChannel: Int = 1,
    val liveCameraSnapshotUrl: String? = null,
    val aiServices: List<AIServiceModel> = emptyList(),
    val profileList: List<BsProfileModel> = emptyList(),
    val profileGroupList: List<BsProfileGroupModel> = emptyList(),
    val isDownloadingMedia: Boolean = false,
    val isSharingMedia: Boolean = false,
    val isReporting: Boolean = false
)

/** Sự kiện một lần (one-shot) từ ViewModel gửi lên UI. */
sealed interface EventDetailUiEvent {
    /** Báo cáo sự kiện sai thành công -> UI hiển thị thông báo và đóng màn hình. */
    data object ReportedFalse : EventDetailUiEvent
}

class EventDetailViewModel(
    application: Application,
    private val eventId: Int,
    private val eventRepository: EventRepository
) : AndroidViewModel(application) {

    private val _uiState: MutableStateFlow<EventDetailUiState> = run {
        val canAccess = UserPermissionManager.canAccessEvents()
        val initialCameras = eventRepository.getCamerasInMemory()
        val rawInitialEvent = if (canAccess) eventRepository.getEventInMemory(eventId) else null
        val initialEvent = rawInitialEvent?.takeIf { ev ->
            if (UserPermissionManager.isCustomCameraPermission() && initialCameras.isEmpty()) {
                // Defer display until camera list is loaded to verify custom camera permission
                false
            } else {
                UserPermissionManager.isEventPermitted(ev, initialCameras)
            }
        }
        val initialCamera = initialEvent?.let { resolveCameraForEvent(it, initialCameras) }
        val initialSnap = initialCamera?.id?.let { camId ->
            eventRepository.getCachedCameraImageLinkInMemory(camId)
        }

        MutableStateFlow(
            EventDetailUiState(
                event = initialEvent,
                camera = initialCamera,
                cameraList = initialCameras,
                cameraNameMap = eventRepository.getCameraNameMapInMemory()
                    .ifEmpty { buildCameraNameMap(initialCameras) },
                liveCameraSnapshotUrl = initialSnap?.let { raw ->
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty() || trimmed == "NO_IMAGE") null
                    else if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("file://") || trimmed.startsWith("data:")) trimmed
                    else {
                        val base = UserSession.domain.trim().trimEnd('/').removeSuffix("/api/v1")
                        if (trimmed.startsWith("/")) "$base$trimmed" else "$base/$trimmed"
                    }
                },
                aiServices = eventRepository.getAiServicesInMemory(),
                profileList = eventRepository.getProfilesInMemory(),
                profileGroupList = eventRepository.getProfileGroupsInMemory(),
                isLoading = initialEvent == null
            )
        )
    }
    val uiState: StateFlow<EventDetailUiState> = _uiState.asStateFlow()

    private var relatedEventsJob: Job? = null
    private var licensePlateJob: Job? = null
    private var liveStreamJob: Job? = null
    private var reportJob: Job? = null
    private var liveRetryCount: Int = 0
    private var liveFallbackTried: Boolean = false
    private var pendingLiveStreamOnCameraResolved: Boolean = false
    private var hasAttemptedCameraFetch: Boolean = false
    private var hasAttemptedProfileFetch: Boolean = false
    private var loadedRelatedKey: String? = null
    /** Mốc (eventId + khoảng thời gian) của truy vấn Sự kiện liên quan đang chạy gần nhất. */
    private var relatedAnchorKey: String? = null

    private val _uiEvents = Channel<EventDetailUiEvent>(Channel.BUFFERED)
    val uiEvents: Flow<EventDetailUiEvent> = _uiEvents.receiveAsFlow()

    private val isEnglishLocale: Boolean
        get() = LocaleManager.getLocale(getApplication()).startsWith("en")

    init {
        loadEventDetails()
    }

    /** Khuôn mặt / Đồng phục cần đối chiếu danh sách profile (tên, nhóm, profileUUID). */
    private fun eventNeedsProfiles(event: EventData): Boolean =
        isFaceRelatedEvent(event) || isUniformEventType(event.type.lowercase())

    private fun loadEventDetails() {
        viewModelScope.launch {
            try {
                if (!UserPermissionManager.canAccessEvents()) {
                    _uiState.update {
                        it.copy(
                            event = null,
                            isLoading = false,
                            error = if (isEnglishLocale) "No permission to view this event" else "Không có quyền xem sự kiện này"
                        )
                    }
                    return@launch
                }

                var foundEvent = _uiState.value.event
                var cameraList = _uiState.value.cameraList

                if (foundEvent == null) {
                    _uiState.update { it.copy(isLoading = true, error = null) }

                    val cacheResult = eventRepository.findEventById(eventId)
                    if (cacheResult != null) {
                        foundEvent = cacheResult.first
                        if (cacheResult.second.isNotEmpty()) {
                            cameraList = cacheResult.second
                        }
                    }

                    if (foundEvent == null) {
                        val response = com.tenli.oneview.util.safeApiCall {
                            eventRepository.getDataList(lastId = eventId + 1, count = 1)
                        }.getOrNull()
                        if (response != null && response.isSuccessful) {
                            val first = response.body()?.firstOrNull()
                            if (first != null && first.id == eventId) {
                                foundEvent = first
                            }
                        }
                    }

                    if (foundEvent == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                error = if (isEnglishLocale) "Event not found" else "Không tìm thấy sự kiện"
                            )
                        }
                        return@launch
                    }

                    // Nếu tài khoản có phân quyền camera custom và chưa có danh sách camera trong RAM,
                    // tải danh sách camera trước để xác thực quyền xem sự kiện mở qua deep-link.
                    if (UserPermissionManager.isCustomCameraPermission() && cameraList.isEmpty()) {
                        cameraList = try {
                            eventRepository.getCameraList().body() ?: emptyList()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            emptyList()
                        }
                        hasAttemptedCameraFetch = true
                    }

                    if (!UserPermissionManager.isEventPermitted(foundEvent, cameraList)) {
                        _uiState.update {
                            it.copy(
                                event = null,
                                isLoading = false,
                                error = if (isEnglishLocale) "No permission to view this event" else "Không có quyền xem sự kiện này"
                            )
                        }
                        return@launch
                    }

                    // Hiển thị ngay lập tức thông tin sự kiện vừa tìm thấy, không đợi các API phụ trợ
                    val resolvedCam = resolveCameraForEvent(foundEvent, cameraList)
                    _uiState.update {
                        it.copy(
                            event = foundEvent,
                            camera = resolvedCam,
                            cameraList = cameraList,
                            cameraNameMap = buildCameraNameMap(cameraList).ifEmpty { it.cameraNameMap },
                            isLoading = false
                        )
                    }
                } else {
                    // Khi sự kiện đã có sẵn trong RAM, nhường 100% CPU/GPU cho hiệu ứng trượt mở màn hình
                    // trước khi khởi chạy các API phụ trợ.
                    delay(200L)
                }

                // Tải ngầm các metadata phụ trợ CHƯA có sẵn trong bộ nhớ (không bật isLoading toàn màn hình).
                // Danh sách profile / nhóm chỉ cần cho sự kiện Khuôn mặt / Đồng phục.
                val needProfiles = eventNeedsProfiles(foundEvent)
                val current = _uiState.value
                val fetchCameras = cameraList.isEmpty() && !hasAttemptedCameraFetch
                val fetchAiServices = current.aiServices.isEmpty()
                val fetchProfiles = needProfiles && current.profileList.isEmpty()
                val fetchGroups = needProfiles && current.profileGroupList.isEmpty()

                if (fetchCameras || fetchAiServices || fetchProfiles || fetchGroups) {
                    coroutineScope {
                        val camDeferred = async {
                            if (fetchCameras) {
                                try {
                                    eventRepository.getCameraList().body() ?: emptyList()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    emptyList()
                                }
                            } else cameraList
                        }
                        val aiSvcDeferred = async {
                            if (fetchAiServices) {
                                try {
                                    eventRepository.getAIServiceList().body() ?: emptyList()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    emptyList()
                                }
                            } else current.aiServices
                        }
                        val profilesDeferred = async {
                            if (fetchProfiles) {
                                try {
                                    eventRepository.getProfileList().body() ?: emptyList()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    emptyList()
                                }
                            } else current.profileList
                        }
                        val groupsDeferred = async {
                            if (fetchGroups) {
                                try {
                                    eventRepository.getProfileGroupList().body() ?: emptyList()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    emptyList()
                                }
                            } else current.profileGroupList
                        }

                        val finalCameras = camDeferred.await()
                        if (fetchCameras) {
                            hasAttemptedCameraFetch = true
                        }
                        val finalAiServices = aiSvcDeferred.await()
                        val finalProfiles = profilesDeferred.await()
                        val finalGroups = groupsDeferred.await()
                        if (fetchProfiles) {
                            hasAttemptedProfileFetch = true
                        }

                        eventRepository.cacheInMemory(
                            events = listOf(foundEvent),
                            cameras = finalCameras,
                            aiServices = finalAiServices
                        )
                        // Chỉ ghi cache profile xuống đĩa khi vừa tải mới (tránh serialize JSON lớn mỗi lần mở chi tiết)
                        if ((fetchProfiles && finalProfiles.isNotEmpty()) || (fetchGroups && finalGroups.isNotEmpty())) {
                            eventRepository.saveProfilesCache(
                                profiles = finalProfiles,
                                groups = finalGroups
                            )
                        }

                        val currentEv = _uiState.value.event ?: foundEvent
                        val camera = resolveCameraForEvent(currentEv, finalCameras)
                        val resolvedSnap = camera?.id?.let { camId ->
                            eventRepository.getCachedCameraImageLinkInMemory(camId)
                        }?.let(::resolveFullMediaUrl)?.takeIf { it.isNotEmpty() }

                        _uiState.update {
                            it.copy(
                                camera = camera ?: it.camera,
                                cameraList = finalCameras,
                                cameraNameMap = eventRepository.getCameraNameMapInMemory()
                                    .ifEmpty { buildCameraNameMap(finalCameras) }
                                    .ifEmpty { it.cameraNameMap },
                                liveCameraSnapshotUrl = resolvedSnap ?: it.liveCameraSnapshotUrl,
                                aiServices = finalAiServices,
                                profileList = finalProfiles,
                                profileGroupList = finalGroups,
                                isLoading = false
                            )
                        }
                        if (pendingLiveStreamOnCameraResolved) {
                            pendingLiveStreamOnCameraResolved = false
                            if (camera != null) {
                                loadLiveStream(forceReload = true)
                            } else {
                                val isEn = isEnglishLocale
                                _uiState.update {
                                    it.copy(
                                        liveStreamLoading = false,
                                        liveStreamError = if (isEn) "Camera unavailable" else "Camera không khả dụng"
                                    )
                                }
                            }
                        }
                    }
                } else {
                    hasAttemptedCameraFetch = true
                    eventRepository.cacheInMemory(
                        events = listOf(foundEvent),
                        cameras = cameraList,
                        aiServices = current.aiServices
                    )
                    if (pendingLiveStreamOnCameraResolved) {
                        pendingLiveStreamOnCameraResolved = false
                        val resolvedCam = _uiState.value.camera ?: resolveCameraForEvent(foundEvent, cameraList)
                        if (resolvedCam != null) {
                            loadLiveStream(forceReload = true)
                        } else {
                            val isEn = isEnglishLocale
                            _uiState.update {
                                it.copy(
                                    liveStreamLoading = false,
                                    liveStreamError = if (isEn) "Camera unavailable" else "Camera không khả dụng"
                                )
                            }
                        }
                    }
                    if (_uiState.value.isLoading) {
                        _uiState.update { it.copy(isLoading = false) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error loading event", e)
                hasAttemptedCameraFetch = true
                val hadPendingLive = pendingLiveStreamOnCameraResolved
                pendingLiveStreamOnCameraResolved = false
                val isEn = isEnglishLocale
                _uiState.update { state ->
                    val nextLiveLoading = if (hadPendingLive) false else state.liveStreamLoading
                    val nextLiveError = if (hadPendingLive && state.liveStreamError == null) {
                        if (isEn) "Camera unavailable" else "Camera không khả dụng"
                    } else {
                        state.liveStreamError
                    }
                    if (state.event != null) {
                        state.copy(
                            isLoading = false,
                            liveStreamLoading = nextLiveLoading,
                            liveStreamError = nextLiveError
                        )
                    } else {
                        state.copy(
                            isLoading = false,
                            error = e.toUserFriendlyMessage(isEn),
                            liveStreamLoading = nextLiveLoading,
                            liveStreamError = nextLiveError
                        )
                    }
                }
            }
        }
    }

    /** Đổi sự kiện đang xem (ảnh/video/thông tin), hủy luồng live và các truy vấn phụ của sự kiện trước. */
    private fun showEvent(event: EventData, cancelRelatedJob: Boolean = true) {
        liveStreamJob?.cancel()
        licensePlateJob?.cancel()
        if (cancelRelatedJob) {
            relatedEventsJob?.cancel()
            relatedEventsJob = null
            relatedAnchorKey = null
            loadedRelatedKey = null
        }
        liveRetryCount = 0
        liveFallbackTried = false
        pendingLiveStreamOnCameraResolved = false
        _uiState.update {
            // Không kế thừa camera của sự kiện trước nếu camera của sự kiện mới không có trong danh sách
            val resolvedCam = resolveCameraForEvent(event, it.cameraList)
            val resolvedSnap = resolvedCam?.id?.let { camId ->
                eventRepository.getCachedCameraImageLinkInMemory(camId)
            }?.let(::resolveFullMediaUrl)?.takeIf { it.isNotEmpty() }
            val nextChannel = if (resolvedCam != null && resolvedCam.sub.isNotBlank()) 1 else 0
            it.copy(
                event = event,
                camera = resolvedCam,
                liveStreamUrl = null,
                liveStreamLoading = false,
                liveStreamError = null,
                liveStreamChannel = nextChannel,
                liveCameraSnapshotUrl = resolvedSnap,
                showRelatedPlates = false,
                relatedPlatesLoading = false,
                licensePlateEvents = emptyList(),
                // Job tải danh sách liên quan bị hủy -> không để spinner treo
                isJourneyLoading = if (cancelRelatedJob) false else it.isJourneyLoading
            )
        }
    }

    fun selectEvent(event: EventData) {
        showEvent(event, cancelRelatedJob = true)
    }

    /**
     * Chọn 1 sự kiện trong danh sách Sự kiện liên quan (khớp `useRelatedEvents.ts` trên OneView):
     * cập nhật khung xem trên cùng ngay lập tức và KHÔNG tải lại danh sách khi sự kiện đã nằm trong lịch sử.
     */
    fun selectRelatedEvent(event: EventData) {
        val alreadyInHistory = _uiState.value.relatedEvents.any { it.id == event.id }
        showEvent(event, cancelRelatedJob = !alreadyInHistory)
    }

    /** Đảm bảo danh sách Sự kiện liên quan đã được tải khi người dùng mở bottom sheet. */
    fun ensureRelatedEventsLoaded() {
        val state = _uiState.value
        val targetEvent = state.event ?: return
        val cacheCode = state.selectedJourneyPeriod.cacheCode(
            customDateStartMs = state.customDateStartMs,
            customRangeFromMs = state.customRangeFromMs,
            customRangeToMs = state.customRangeToMs
        )
        val targetKey = "${targetEvent.id}_$cacheCode"
        val currentLoaded = loadedRelatedKey
        if (currentLoaded == targetKey) return
        if (currentLoaded != null &&
            currentLoaded.endsWith("_$cacheCode") &&
            state.relatedEvents.any { it.id == targetEvent.id }
        ) {
            return
        }
        loadRelatedEvents()
    }

    fun setJourneyPeriod(period: JourneyPeriod) {
        val state = _uiState.value
        val isCustom = period == JourneyPeriod.CUSTOM_DATE || period == JourneyPeriod.CUSTOM_RANGE
        if (!isCustom && state.selectedJourneyPeriod == period && loadedRelatedKey != null) return
        _uiState.update { it.copy(selectedJourneyPeriod = period) }
        loadRelatedEvents()
    }

    fun setJourneyCustomDate(dayMillis: Long) {
        val startMs = defaultStartOfDayMs(dayMillis)
        val endMs = defaultEndOfDayMs(dayMillis)
        _uiState.update {
            it.copy(
                selectedJourneyPeriod = JourneyPeriod.CUSTOM_DATE,
                customDateStartMs = startMs,
                customDateEndMs = endMs
            )
        }
        loadRelatedEvents()
    }

    fun setJourneyCustomRange(fromMillis: Long, toMillis: Long) {
        val (normFrom, normTo) = normalizeCustomRangeMs(fromMillis, toMillis)
        _uiState.update {
            it.copy(
                selectedJourneyPeriod = JourneyPeriod.CUSTOM_RANGE,
                customRangeFromMs = normFrom,
                customRangeToMs = normTo
            )
        }
        loadRelatedEvents()
    }

    private suspend fun ensureProfilesForRelatedIfNeeded(targetEvent: EventData): List<BsProfileModel> {
        val currentProfiles = _uiState.value.profileList
        if (!eventNeedsProfiles(targetEvent) || targetEvent.directProfileUuid().isNotEmpty()) {
            return currentProfiles
        }
        if (currentProfiles.isNotEmpty() || hasAttemptedProfileFetch) {
            return currentProfiles
        }
        hasAttemptedProfileFetch = true
        val fetchedProfiles = try {
            eventRepository.getProfileList().body() ?: emptyList()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        if (fetchedProfiles.isNotEmpty()) {
            val currentGroups = _uiState.value.profileGroupList
            eventRepository.saveProfilesCache(profiles = fetchedProfiles, groups = currentGroups)
            _uiState.update { it.copy(profileList = fetchedProfiles) }
        }
        return fetchedProfiles
    }

    /**
     * Gọi API lấy danh sách Sự kiện liên quan theo đúng nhánh nghiệp vụ của `useRelatedEvents.ts` trên OneView:
     * 1. Biển số (LPR) -> `POST Data/api/DataSearch` (`fast=no`, `count=100`, `confidence=0.5`)
     * 2. Đồng phục (Uniform) -> `GET ts/api/v1/e/uniform/get-data`
     * 3. Khuôn mặt (Face) -> `GET Data/api/FaceData/{profileUUID}` (hoặc `GET Data/api/Data` nếu là người lạ)
     * 4. Các bài AI khác -> `GET Data/api/Data` theo `serviceId`, `type`, `cameraUUID`
     */
    private suspend fun executeRelatedEventsQuery(
        query: RelatedEventsQuery,
        fromSec: Long,
        toSec: Long
    ): Result<List<EventData>> {
        val result = when (query) {
            is RelatedEventsQuery.Empty -> return Result.success(emptyList())

            is RelatedEventsQuery.PlateSearch -> {
                val searchItems = listOf(
                    DataSearchPlateModel(
                        type = "plate",
                        confidence = 0.5,
                        param = ParamPlateModel(value = query.plate)
                    )
                )
                safeApiCall {
                    eventRepository.searchAIData(
                        from = fromSec,
                        to = toSec,
                        serviceId = query.serviceId,
                        count = 100,
                        fast = "no",
                        searchItems = searchItems
                    )
                }
            }

            is RelatedEventsQuery.Uniform -> {
                val params = mutableMapOf(
                    "isConfirmed" to "1",
                    "order" to "desc",
                    "count" to "50",
                    "eventType" to "sensor-uniform-camera",
                    "from" to fromSec.toString(),
                    "to" to toSec.toString()
                )
                if (!query.profileUuid.isNullOrBlank()) {
                    params["profileUUID"] = query.profileUuid
                    params["onlyProfileUnknown"] = "0"
                } else {
                    params["onlyProfileUnknown"] = "1"
                }
                safeApiCall { eventRepository.getUniformData(params) }
            }

            is RelatedEventsQuery.FaceByProfile -> {
                val faceResult = safeApiCall {
                    eventRepository.getFaceDataByProfileUUID(
                        profileUUID = query.profileUuid,
                        count = null,
                        from = fromSec,
                        to = toSec,
                        serviceId = null
                    )
                }
                val err = faceResult.exceptionOrNull()
                if (err is BackendHttpException && err.code == 404) {
                    return Result.success(emptyList())
                }
                faceResult
            }

            is RelatedEventsQuery.FaceStranger -> safeApiCall {
                eventRepository.getDataList(
                    count = 50,
                    serviceId = query.serviceId,
                    type = query.eventType,
                    from = fromSec,
                    to = toSec,
                    cameraUUID = query.cameraUuid
                )
            }

            is RelatedEventsQuery.Generic -> safeApiCall {
                eventRepository.getDataList(
                    count = 50,
                    serviceId = query.serviceId,
                    type = query.eventType,
                    from = fromSec,
                    to = toSec,
                    cameraUUID = query.cameraUuid
                )
            }
        }
        return result.map { it.body() ?: emptyList() }
    }

    fun loadRelatedEvents() {
        val state = _uiState.value
        val targetEvent = state.event ?: return
        val period = state.selectedJourneyPeriod
        val cacheCode = period.cacheCode(
            customDateStartMs = state.customDateStartMs,
            customRangeFromMs = state.customRangeFromMs,
            customRangeToMs = state.customRangeToMs
        )
        val anchorKey = "${targetEvent.id}_$cacheCode"
        val cachedRelated = eventRepository.getRelatedEventsInMemory(targetEvent.id, cacheCode)

        relatedEventsJob?.cancel()
        relatedAnchorKey = anchorKey
        relatedEventsJob = viewModelScope.launch {
            if (cachedRelated != null) {
                _uiState.update { it.copy(relatedEvents = cachedRelated, isJourneyLoading = false) }
            } else {
                _uiState.update { it.copy(isJourneyLoading = true) }
            }
            try {
                val profiles = ensureProfilesForRelatedIfNeeded(targetEvent)
                val (fromSec, toSec) = computeJourneyTimeRangeSec(
                    period = period,
                    customDateStartMs = state.customDateStartMs,
                    customDateEndMs = state.customDateEndMs,
                    customRangeFromMs = state.customRangeFromMs,
                    customRangeToMs = state.customRangeToMs
                )
                val query = resolveRelatedEventsQuery(targetEvent, profiles)
                val fetchedResult = executeRelatedEventsQuery(query, fromSec, toSec)
                val fetched = fetchedResult.getOrElse { err ->
                    val msg = err.toUserFriendlyMessage(isEnglishLocale)
                    if (msg.isNotBlank()) {
                        MobileTopPopupManager.error(msg)
                    }
                    _uiState.update { it.copy(isJourneyLoading = false) }
                    return@launch
                }

                val sorted = withContext(Dispatchers.Default) {
                    val camerasForPerm = _uiState.value.cameraList.ifEmpty { eventRepository.getCamerasInMemory() }
                    postProcessRelatedEvents(
                        rawEvents = fetched,
                        targetEvent = targetEvent,
                        query = query,
                        isPermitted = { item -> UserPermissionManager.isEventPermitted(item, camerasForPerm) }
                    )
                }

                eventRepository.cacheRelatedEventsInMemory(targetEvent.id, cacheCode, sorted)
                // Chỉ commit khi đây vẫn là truy vấn mới nhất (cùng mốc sự kiện + khoảng thời gian).
                // Chọn 1 sự kiện đã có trong lịch sử vẫn giữ mốc cũ nên kết quả mới vẫn được áp dụng.
                if (relatedAnchorKey == anchorKey) {
                    loadedRelatedKey = anchorKey
                    _uiState.update { it.copy(relatedEvents = sorted, isJourneyLoading = false) }
                } else {
                    _uiState.update { it.copy(isJourneyLoading = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error fetching related events", e)
                val msg = e.toUserFriendlyMessage(isEnglishLocale)
                if (msg.isNotBlank()) {
                    MobileTopPopupManager.error(msg)
                }
                _uiState.update { it.copy(isJourneyLoading = false) }
            }
        }
    }

    fun toggleRelatedLicensePlates() {
        if (_uiState.value.showRelatedPlates) {
            closeRelatedLicensePlates()
        } else {
            val currentEv = _uiState.value.event ?: return
            _uiState.update { it.copy(showRelatedPlates = true, relatedPlatesLoading = true, licensePlateEvents = emptyList()) }
            fetchLicensePlateEvents(currentEv.time, currentEv.cameraUuidOrNull)
        }
    }

    fun closeRelatedLicensePlates() {
        licensePlateJob?.cancel()
        _uiState.update {
            it.copy(
                showRelatedPlates = false,
                relatedPlatesLoading = false,
                licensePlateEvents = emptyList()
            )
        }
    }

    private fun fetchLicensePlateEvents(eventTime: Double, cameraUUID: String?) {
        val targetEventId = _uiState.value.event?.id
        licensePlateJob?.cancel()
        licensePlateJob = viewModelScope.launch {
            try {
                val timeSec = eventTimeToSeconds(eventTime)
                val response = eventRepository.getDataList(
                    count = 20,
                    from = timeSec - PLATE_WINDOW_SEC,
                    to = timeSec + PLATE_WINDOW_SEC,
                    cameraUUID = cameraUUID,
                    type = "sensor-license-plate"
                )
                if (response.isSuccessful) {
                    val camerasForPerm = _uiState.value.cameraList.ifEmpty { eventRepository.getCamerasInMemory() }
                    val events = UserPermissionManager.filterEventsByPermissions(
                        response.body() ?: emptyList(),
                        camerasForPerm
                    ).distinctBy { it.uniqueKey() }
                    _uiState.update { cur ->
                        if (cur.event?.id == targetEventId && cur.showRelatedPlates) {
                            cur.copy(licensePlateEvents = events, relatedPlatesLoading = false)
                        } else {
                            cur.copy(relatedPlatesLoading = false)
                        }
                    }
                } else {
                    _uiState.update { it.copy(relatedPlatesLoading = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error fetching license plate events", e)
                _uiState.update { it.copy(relatedPlatesLoading = false) }
            }
        }
    }

    private fun resolveFullMediaUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed == "NO_IMAGE") return ""
        if (trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            trimmed.startsWith("file://") ||
            trimmed.startsWith("data:")
        ) {
            return trimmed
        }
        val base = UserSession.domain
            .trim()
            .trimEnd('/')
            .removeSuffix("/api/v1")
        return if (trimmed.startsWith("/")) "$base$trimmed" else "$base/$trimmed"
    }

    private fun resolveWebSocketUrl(rawLink: String): String {
        val trimmed = rawLink.trim()
        if (trimmed.isEmpty()) return ""
        val base = UserSession.domain
            .trim()
            .trimEnd('/')
            .removeSuffix("/api/v1")
        var resolved = when {
            trimmed.startsWith("/") -> "$base$trimmed"
            !trimmed.startsWith("ws://") &&
                !trimmed.startsWith("wss://") &&
                !trimmed.startsWith("http://") &&
                !trimmed.startsWith("https://") -> "$base/$trimmed"
            else -> trimmed
        }
        if (resolved.startsWith("http://")) resolved = resolved.replaceFirst("http://", "ws://")
        if (resolved.startsWith("https://")) resolved = resolved.replaceFirst("https://", "wss://")
        return resolved
    }

    fun loadLiveStream(forceReload: Boolean = false) {
        val state = _uiState.value
        val event = state.event ?: return
        val isEn = isEnglishLocale
        val camera = state.camera ?: resolveCameraForEvent(event, state.cameraList)

        if (camera == null) {
            if (state.cameraList.isEmpty() && !hasAttemptedCameraFetch) {
                pendingLiveStreamOnCameraResolved = true
                _uiState.update { it.copy(liveStreamLoading = true, liveStreamError = null) }
            } else {
                pendingLiveStreamOnCameraResolved = false
                _uiState.update {
                    it.copy(
                        liveStreamLoading = false,
                        liveStreamError = if (isEn) "Camera unavailable" else "Camera không khả dụng"
                    )
                }
            }
            return
        }

        if (!UserPermissionManager.canAccessLiveStream() || !UserPermissionManager.isCameraPermitted(camera)) {
            _uiState.update {
                it.copy(
                    liveStreamLoading = false,
                    liveStreamError = if (isEn) "No live view permission" else "Không có quyền xem trực tiếp"
                )
            }
            return
        }

        if (!forceReload && (state.liveStreamUrl != null || state.liveStreamLoading)) {
            return
        }

        val initialChannel = if (forceReload) {
            if (state.liveStreamChannel == 1 && camera.sub.isBlank()) 0 else state.liveStreamChannel
        } else if (camera.sub.isNotBlank()) {
            1
        } else {
            0
        }
        if (forceReload) {
            liveRetryCount = 0
            liveFallbackTried = false
        }
        startLiveStreamPolling(camera, initialChannel, isFallback = false)
    }

    fun switchLiveChannel(channel: Int) {
        val state = _uiState.value
        val event = state.event ?: return
        val camera = state.camera ?: resolveCameraForEvent(event, state.cameraList) ?: return
        if (channel == 1 && camera.sub.isBlank()) return
        if (state.liveStreamChannel == channel && (state.liveStreamUrl != null || state.liveStreamLoading)) return
        liveRetryCount = 0
        liveFallbackTried = true
        startLiveStreamPolling(camera, channel, isFallback = true)
    }

    private fun startLiveStreamPolling(camera: CameraModel, channel: Int, isFallback: Boolean) {
        liveStreamJob?.cancel()
        liveFallbackTried = isFallback
        val memSnap = eventRepository.getCachedCameraImageLinkInMemory(camera.id)
            ?.let(::resolveFullMediaUrl)
            ?.takeIf { it.isNotEmpty() }
        _uiState.update {
            it.copy(
                liveStreamUrl = null,
                liveStreamLoading = true,
                liveStreamError = null,
                liveStreamChannel = channel,
                liveCameraSnapshotUrl = memSnap ?: it.liveCameraSnapshotUrl
            )
        }

        liveStreamJob = viewModelScope.launch {
            if (_uiState.value.liveCameraSnapshotUrl.isNullOrEmpty()) {
                val diskSnap = withContext(Dispatchers.IO) {
                    eventRepository.getCachedCameraImageLink(camera.id)
                        ?.let(::resolveFullMediaUrl)
                        ?.takeIf { it.isNotEmpty() }
                }
                if (diskSnap != null) {
                    _uiState.update {
                        if (it.liveCameraSnapshotUrl.isNullOrEmpty()) it.copy(liveCameraSnapshotUrl = diskSnap) else it
                    }
                }
            }

            for (attempt in 1..LIVE_POLL_MAX_ATTEMPTS) {
                val activeCamId = _uiState.value.camera?.id ?: camera.id
                if (activeCamId != camera.id) return@launch

                try {
                    val response = eventRepository.createLiveStream(
                        LiveStreamModel(
                            cameraId = camera.id,
                            channel = channel,
                            link = "",
                            videoCodec = "",
                            audioCodec = "",
                            videoCodecTag = ""
                        )
                    )
                    if (response.isSuccessful) {
                        val body = response.body()
                        val rawLink = body?.link?.trim().orEmpty()
                        val videoCodec = body?.videoCodec?.trim().orEmpty()
                        if (rawLink.isNotEmpty() && videoCodec.isNotEmpty()) {
                            val wsUrl = resolveWebSocketUrl(rawLink)
                            _uiState.update {
                                it.copy(
                                    liveStreamUrl = wsUrl,
                                    liveStreamLoading = false,
                                    liveStreamError = null,
                                    liveStreamChannel = channel
                                )
                            }
                            return@launch
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Chờ lượt poll tiếp theo
                }

                if (attempt < LIVE_POLL_MAX_ATTEMPTS) {
                    delay(LIVE_POLL_INTERVAL_MS)
                }
            }

            if (!isFallback && camera.sub.isNotBlank()) {
                val fallbackChannel = if (channel == 1) 0 else 1
                startLiveStreamPolling(camera, fallbackChannel, isFallback = true)
            } else {
                val isEn = isEnglishLocale
                _uiState.update {
                    it.copy(
                        liveStreamUrl = null,
                        liveStreamLoading = false,
                        liveStreamError = if (isEn) "No signal" else "Không có tín hiệu"
                    )
                }
            }
        }
    }

    fun onLiveStreamFirstFrame() {
        liveRetryCount = 0
        val camId = _uiState.value.camera?.id ?: return
        val latestSnap = eventRepository.getCachedCameraImageLinkInMemory(camId)
            ?.let(::resolveFullMediaUrl)
            ?.takeIf { it.isNotEmpty() }
        if (latestSnap != null) {
            _uiState.update { it.copy(liveCameraSnapshotUrl = latestSnap) }
        }
    }

    fun retryLiveStream() {
        val state = _uiState.value
        val event = state.event ?: return
        val camera = state.camera ?: resolveCameraForEvent(event, state.cameraList) ?: return
        val isEn = isEnglishLocale

        if (liveRetryCount >= 2 && !liveFallbackTried && camera.sub.isNotBlank()) {
            val nextChannel = if (state.liveStreamChannel == 1) 0 else 1
            liveRetryCount = 0
            startLiveStreamPolling(camera, nextChannel, isFallback = true)
            return
        }

        if (liveRetryCount >= 5) {
            _uiState.update {
                it.copy(
                    liveStreamUrl = null,
                    liveStreamLoading = false,
                    liveStreamError = if (isEn) "Camera connection error" else "Lỗi kết nối camera"
                )
            }
            return
        }

        val nextRetry = liveRetryCount + 1
        liveRetryCount = nextRetry
        liveStreamJob?.cancel()
        _uiState.update { it.copy(liveStreamUrl = null, liveStreamLoading = true, liveStreamError = null) }
        liveStreamJob = viewModelScope.launch {
            delay((1000L shl (nextRetry - 1)).coerceAtMost(8000L))
            startLiveStreamPolling(camera, state.liveStreamChannel, isFallback = liveFallbackTried)
        }
    }

    fun stopLiveStream() {
        liveStreamJob?.cancel()
        liveStreamJob = null
        pendingLiveStreamOnCameraResolved = false
        liveRetryCount = 0
        liveFallbackTried = false
        val camId = _uiState.value.camera?.id
        val latestSnap = if (camId != null && camId > 0) {
            eventRepository.getCachedCameraImageLinkInMemory(camId)
                ?.let(::resolveFullMediaUrl)
                ?.takeIf { it.isNotEmpty() }
        } else {
            null
        }
        _uiState.update {
            it.copy(
                liveStreamUrl = null,
                liveStreamLoading = false,
                liveStreamError = null,
                liveCameraSnapshotUrl = latestSnap ?: it.liveCameraSnapshotUrl
            )
        }
    }

    fun reportEventAsFalse(eventId: Int) {
        if (reportJob?.isActive == true) return
        val isEn = isEnglishLocale
        _uiState.update { it.copy(isReporting = true) }
        reportJob = viewModelScope.launch {
            try {
                val response = eventRepository.reportEventAsFalse(eventId)
                if (response.isSuccessful) {
                    MobileTopPopupManager.success(
                        if (isEn) "Reported false event successfully" else "Đã báo cáo sự kiện sai"
                    )
                    _uiEvents.trySend(EventDetailUiEvent.ReportedFalse)
                } else {
                    MobileTopPopupManager.error(
                        if (isEn) "Error reporting event: ${response.code()}" else "Lỗi khi báo cáo: ${response.code()}"
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error reporting event", e)
                MobileTopPopupManager.error(
                    if (isEn) "Connection error while reporting" else "Lỗi kết nối khi báo cáo"
                )
            } finally {
                _uiState.update { it.copy(isReporting = false) }
            }
        }
    }

    /** Tải ảnh (kèm khung AI) hoặc video sự kiện về thư viện; chạy trong viewModelScope nên không bị hủy khi cuộn. */
    internal fun downloadEventMedia(
        eventId: Int,
        selectedTab: EventMediaTab,
        display: EventDetailDisplay,
        isEn: Boolean
    ) {
        if (_uiState.value.isDownloadingMedia) return
        val prefersVideo = selectedTab == EventMediaTab.EVENT_VIDEO && !display.videoUrl.isNullOrBlank()
        val primaryImgUrl = display.imageUrl ?: display.cropUrls.firstOrNull()
        val onlyVideoAvailable = primaryImgUrl.isNullOrBlank() && !display.videoUrl.isNullOrBlank()
        val appContext = getApplication<Application>().applicationContext

        val action: (suspend () -> Unit)? = when {
            prefersVideo || onlyVideoAvailable -> {
                val vUrl = display.videoUrl.orEmpty()
                suspend {
                    MediaActionHelper.downloadEventVideoToGallery(
                        context = appContext,
                        videoUrl = vUrl,
                        eventId = eventId,
                        isEn = isEn
                    )
                }
            }
            !primaryImgUrl.isNullOrBlank() -> {
                val boxesToDraw = if (primaryImgUrl == display.imageUrl) display.boxes else emptyList()
                suspend {
                    MediaActionHelper.downloadEventImageToGallery(
                        context = appContext,
                        imageUrl = primaryImgUrl,
                        boxes = boxesToDraw,
                        eventId = eventId,
                        isEn = isEn
                    )
                }
            }
            else -> null
        }
        if (action == null) {
            MobileTopPopupManager.warning(
                if (isEn) "No media available to save" else "Không có hình ảnh hoặc video để tải về"
            )
            return
        }
        _uiState.update { it.copy(isDownloadingMedia = true) }
        viewModelScope.launch {
            try {
                action()
            } finally {
                _uiState.update { it.copy(isDownloadingMedia = false) }
            }
        }
    }

    /** Chia sẻ sự kiện kèm ảnh đã vẽ khung AI (fallback văn bản nếu không có ảnh). */
    internal fun shareEventMedia(
        eventId: Int,
        display: EventDetailDisplay,
        isEn: Boolean
    ) {
        if (_uiState.value.isSharingMedia) return
        val appContext = getApplication<Application>().applicationContext
        val primaryImgUrl = display.imageUrl ?: display.cropUrls.firstOrNull()
        val boxesToDraw = if (primaryImgUrl == display.imageUrl) display.boxes else emptyList()
        val title = display.aiTaskTitle
        val subjectText = if (isEn) "[AI Event] $title" else "[Sự kiện AI] $title"
        val timeText = listOf(display.formattedTime, display.formattedDate)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val shareText = buildString {
            appendLine(subjectText)
            if (display.plateNumber.isNotEmpty()) {
                appendLine(if (isEn) "License plate: ${display.plateNumber}" else "Biển số xe: ${display.plateNumber}")
            }
            if (display.isQrOrder && display.qrCodeText.isNotEmpty()) {
                appendLine(if (isEn) "Order / QR Code: ${display.qrCodeText}" else "Mã đơn hàng (QR): ${display.qrCodeText}")
            }
            if (display.isContainer && display.containerCodeText.isNotEmpty()) {
                appendLine(if (isEn) "Container Code: ${display.containerCodeText}" else "Mã Container: ${display.containerCodeText}")
            }
            if (display.isContainer && display.containerIsoCode.isNotEmpty()) {
                appendLine(if (isEn) "ISO Code: ${display.containerIsoCode}" else "Mã ISO: ${display.containerIsoCode}")
            }
            display.face?.let { face ->
                if (face.profileName.isNotBlank() && face.profileName != "---") {
                    appendLine(if (isEn) "Identity: ${face.profileName}" else "Định danh: ${face.profileName}")
                }
            }
            display.fireAlertLabel?.let { fireLabel ->
                appendLine(if (isEn) "Alert type: $fireLabel" else "Loại cảnh báo: $fireLabel")
            }
            appendLine(if (isEn) "Location: ${display.locationText}" else "Vị trí: ${display.locationText}")
            append(if (isEn) "Time: $timeText" else "Thời gian: $timeText")
        }

        _uiState.update { it.copy(isSharingMedia = true) }
        viewModelScope.launch {
            try {
                MediaActionHelper.shareEventWithMedia(
                    context = appContext,
                    imageUrl = primaryImgUrl,
                    boxes = boxesToDraw,
                    eventId = eventId,
                    subjectText = subjectText,
                    shareText = shareText,
                    chooserTitle = if (isEn) "Share event" else "Chia sẻ sự kiện"
                )
            } finally {
                _uiState.update { it.copy(isSharingMedia = false) }
            }
        }
    }

    companion object {
        private const val TAG = "EventDetailVM"
        /** Cửa sổ ±15 giây quanh thời điểm sự kiện để tìm biển số liên quan */
        private const val PLATE_WINDOW_SEC = 15L
        private const val LIVE_POLL_MAX_ATTEMPTS = 10
        private const val LIVE_POLL_INTERVAL_MS = 2000L

        fun provideFactory(eventId: Int, fallbackApplication: Application? = null): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = (this[APPLICATION_KEY] ?: fallbackApplication) as Application
                val eventRepository = (application as? TenliApp)?.container?.eventRepository
                    ?: EventRepository(application)
                EventDetailViewModel(application, eventId, eventRepository)
            }
        }
    }
}
