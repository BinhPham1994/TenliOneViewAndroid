package com.tenli.oneview.ui.features.monitor

import android.app.Application
import android.graphics.Bitmap
import android.util.LruCache
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import coil.size.Precision
import com.tenli.oneview.TenliApp
import com.tenli.oneview.data.local.CachedMonitorData
import com.tenli.oneview.data.local.MonitorCacheManager
import com.tenli.oneview.data.local.UserPermissionManager
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.data.network.websocket.WebSocketManager
import com.tenli.oneview.data.repository.MonitorRepository
import com.tenli.oneview.model.network.AIServiceModel
import com.tenli.oneview.model.network.CameraGroupModel
import com.tenli.oneview.model.network.CameraInGroupModel
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.LiveStreamModel
import com.tenli.oneview.model.network.VMSServiceModel
import com.tenli.oneview.model.network.VideoModel
import com.tenli.oneview.ui.component.MobileTopPopupManager
import com.tenli.oneview.ui.features.event.EventDescendingComparator
import com.tenli.oneview.ui.features.event.eventTimeToSeconds
import com.tenli.oneview.ui.features.event.formatVideoQueryTime
import com.tenli.oneview.ui.features.event.isWithinTimeRangeSeconds
import com.tenli.oneview.ui.features.event.parseVideoQueryTime
import com.tenli.oneview.ui.features.event.resolveAllPermittedApiEventTypes
import com.tenli.oneview.ui.features.event.resolveApiEventTypes
import com.tenli.oneview.ui.features.event.uniqueKey
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.features.main.CameraDetailTab
import com.tenli.oneview.ui.utils.AiTypeHelper
import com.tenli.oneview.ui.utils.MediaActionHelper
import com.tenli.oneview.ui.utils.PlaybackVideoClipper
import com.tenli.oneview.util.EventBus
import com.tenli.oneview.util.NetworkMonitor
import com.tenli.oneview.util.safeApiCall
import com.tenli.oneview.util.toUserFriendlyMessage
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed class CameraTreeNode {
    abstract val key: String
    data class VMSNode(val vms: VMSServiceModel, val children: MutableList<CameraTreeNode>, override val key: String) : CameraTreeNode()
    data class GroupNode(val group: CameraGroupModel, val children: MutableList<CameraTreeNode>, override val key: String) : CameraTreeNode()
    data class CameraLeaf(val camera: CameraModel, override val key: String) : CameraTreeNode()
}

@Immutable
data class GroupSheetRow(
    val key: String,
    val title: String,
    val depth: Int,
    val hasSubGroups: Boolean,
    val isExpanded: Boolean,
    val count: Int,
    val isVmsNode: Boolean = false
)

@Immutable
data class CameraCardItem(
    val key: String,
    val camera: CameraModel
)

@Immutable
data class SelectedCamera(
    val camera: CameraModel,
    val streamUrl: String,
    val retryCount: Int = 0,
    val fallbackImageUrl: String = "",
    val channel: Int = 1,
    val hasFallbackTried: Boolean = false,
    val snapshotRetried: Boolean = false
)

@Immutable
data class PlaybackDayGroup(
    val dateKey: String, // "yyyy-MM-dd"
    val videos: List<VideoModel>,
    val hasMore: Boolean = false,
    val isLoadingMore: Boolean = false,
    val labelVi: String = "",
    val labelEn: String = ""
)

/** Một đoạn video ghi hình đã tính sẵn mốc bắt đầu / kết thúc (ms) phục vụ tra cứu nhị phân trên Timeline. */
@Immutable
data class PlaybackClipInterval(
    val video: VideoModel,
    val startMs: Long,
    val endMs: Long,
    val channel: String = PlaybackTimelineEngine.CHANNEL_MAIN
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(1000L)
}

/** Một dải ghi hình liên tục trên trục thời gian 24h (gộp các clip liền kề để vẽ Canvas 120Hz). */
@Immutable
data class PlaybackTimelineSegment(
    val startMs: Long,
    val endMs: Long
)

/** Một khung giờ (0..23) có bản ghi trong ngày để nhảy nhanh trên giao diện Timeline. */
@Immutable
data class PlaybackHourBucket(
    val hour: Int,
    val startMs: Long,
    val clipCount: Int,
    val firstClip: PlaybackClipInterval,
    val latestClip: PlaybackClipInterval
)

enum class CameraQuickFilter {
    ALL,
    FAVORITES,
    OFFLINE
}

enum class PlaybackRecordingCancelReason {
    USER,
    CONTEXT_SWITCH,
    BACKWARD_SEEK
}

@Immutable
data class MonitorUiState(
    val isLoading: Boolean = false,
    val gridSize: Int = 1, // 1 (1x1) or 4 (2x2)
    val activeSlotIndex: Int = 0,
    val blinkStates: List<Boolean> = List(MonitorViewModel.SLOT_COUNT) { false },
    val searchQuery: String = "",
    val quickFilter: CameraQuickFilter = CameraQuickFilter.ALL,
    val favoriteCameraIds: Set<Int> = emptySet(),
    val offlineCameraIds: Set<Int> = emptySet(),
    val favoriteCamerasCount: Int = 0,
    val offlineCamerasCount: Int = 0,
    val selectedCameras: List<SelectedCamera?> = List(MonitorViewModel.SLOT_COUNT) { null },
    val expandedNodes: Set<String> = emptySet(),
    val selectedFilterNodeKey: String = MonitorViewModel.FILTER_ALL,
    val showGroupFilterSheet: Boolean = false,
    val currentCameraPage: Int = 1,
    val cameraSnapshots: Map<Int, String?> = emptyMap(),
    val error: String? = null,

    // ---- Dữ liệu suy ra từ cây camera – tính sẵn trong ViewModel, UI chỉ việc đọc ----
    val hasAvailableCameras: Boolean = false,
    val totalAllCamerasCount: Int = 0,
    val totalFilteredCamerasCount: Int = 0,
    val groupTreeRows: List<GroupSheetRow> = emptyList(),
    val pagedCameraItems: List<CameraCardItem> = emptyList(),
    val totalCameraPages: Int = 1,
    val selectedFilterGroupName: String = "",
    val selectedFilterVmsName: String = "",

    // ---- Màn hình chi tiết Camera: 3 tính năng (Trực tiếp / Xem lại VMS / Sự kiện) ----
    val cameraDetailTab: CameraDetailTab = CameraDetailTab.LIVE,
    /** Chế độ trình phát 16:9 cố định ở đầu màn hình ([CameraDetailTab.LIVE] hoặc [CameraDetailTab.PLAYBACK]) */
    val cameraStageMode: CameraDetailTab = CameraDetailTab.LIVE,

    // Xem lại (chỉ lấy danh sách file ghi hình từ VMS API, không gọi NVR)
    val defaultPlaybackChannel: String = "main", // "main" | "sub"
    val playbackChannel: String = "main", // "main" | "sub"
    val playbackTimeFilter: TimeFilter = TimeFilter.TODAY,
    val playbackCustomStartMs: Long = TimeFilter.customDateStartMs,
    val playbackCustomEndMs: Long = TimeFilter.customDateEndMs,
    val playbackCustomRangeFromMs: Long = TimeFilter.customRangeFromMs,
    val playbackCustomRangeToMs: Long = TimeFilter.customRangeToMs,
    val playbackDayGroups: List<PlaybackDayGroup> = emptyList(),
    val isLoadingPlaybacks: Boolean = false,
    val isLoadingMorePlaybackDays: Boolean = false,
    val hasMorePlaybackDays: Boolean = false,
    val selectedPlaybackVideo: VideoModel? = null,
    val isPlaybackPlaying: Boolean = false,

    // Timeline Xem lại 24h theo ngày đang chọn
    val playbackSelectedDateMs: Long = 0L,
    val playbackTimelineClips: List<PlaybackClipInterval> = emptyList(),
    val playbackTimelineSegments: List<PlaybackTimelineSegment> = emptyList(),
    val playbackHourBuckets: List<PlaybackHourBucket> = emptyList(),
    val playbackDayHasOlderClips: Boolean = false,
    val isLoadingOlderClipsInDay: Boolean = false,
    val playbackInitialSeekMs: Long = 0L,
    val playbackSeekRequest: Pair<Long, Long>? = null,
    val playbackSpeed: Float = 1f,
    val isPlaybackMuted: Boolean = false,

    // Ghi hình cắt đoạn trực tiếp khi đang xem lại (đồng bộ PlaybackPage.vue)
    val isPlaybackRecording: Boolean = false,
    val isExportingPlaybackRecording: Boolean = false,
    val playbackRecordingStartMs: Long = 0L,

    // Sự kiện theo UUID của camera đang chọn
    val cameraEvents: List<EventData> = emptyList(),
    val isLoadingCameraEvents: Boolean = false,
    val isRefreshingCameraEvents: Boolean = false,
    val isPaginatingCameraEvents: Boolean = false,
    val hasMoreCameraEvents: Boolean = false,
    val cameraEventTimeFilter: TimeFilter = TimeFilter.TODAY,
    val cameraEventCustomStartMs: Long = TimeFilter.customDateStartMs,
    val cameraEventCustomEndMs: Long = TimeFilter.customDateEndMs,
    val cameraEventCustomRangeFromMs: Long = TimeFilter.customRangeFromMs,
    val cameraEventCustomRangeToMs: Long = TimeFilter.customRangeToMs,
    val cameraEventAiType: String? = null
) {
    val hasActivePlaybackFilter: Boolean
        get() = playbackTimeFilter != TimeFilter.TODAY

    val hasActiveCameraEventFilter: Boolean
        get() = cameraEventTimeFilter != TimeFilter.TODAY || cameraEventAiType != null
}

/**
 * Chỉ mục tính sẵn từ cây camera. Dựng 1 lần trên [Dispatchers.Default] mỗi khi cây thay đổi,
 * nhờ đó mọi thao tác lọc / đếm / phân trang / tìm kiếm sau đó chỉ là tra cứu O(1) hoặc duyệt O(n) rất rẻ
 * (trước đây mỗi lần đổi trang/gõ phím lại duyệt toàn bộ cây nhiều lần trên Main thread).
 */
private class CameraTreeIndex(val tree: List<CameraTreeNode>) {
    private val nodeByKey = HashMap<String, CameraTreeNode>()
    private val camerasByNodeKey = HashMap<String, List<CameraCardItem>>()
    private val vmsNameByNodeKey = HashMap<String, String>()
    private val parentGroupKeyByNodeKey = HashMap<String, String>()
    private val normalizedNameById = HashMap<Int, String>()
    private val ipTextById = HashMap<Int, String>()
    private val locationById = HashMap<Int, String>()

    /** Các VMS có ít nhất 1 camera */
    val vmsNodes: List<CameraTreeNode.VMSNode>

    /** Toàn bộ camera (không trùng id) theo thứ tự duyệt cây */
    val allCameras: List<CameraCardItem>
    val totalCameraCount: Int
    private val cameraById: Map<Int, CameraModel>

    init {
        tree.forEach { collect(it, vmsName = "", groupPath = "", parentGroupKey = "") }
        vmsNodes = tree.filterIsInstance<CameraTreeNode.VMSNode>().filter { count(it) > 0 }
        allCameras = mergeUnique(tree.map { camerasOf(it) })
        totalCameraCount = allCameras.size
        cameraById = allCameras.associate { it.camera.id to it.camera }
        for (item in allCameras) {
            val cam = item.camera
            normalizedNameById[cam.id] = MonitorViewModel.normalizeVietnameseText(cam.name)
            ipTextById[cam.id] = MonitorViewModel.getCameraIpText(cam).lowercase()
        }
    }

    /** Duyệt hậu thứ tự: danh sách camera của node = hợp (giữ thứ tự, không trùng id) của các node con. */
    private fun collect(
        node: CameraTreeNode,
        vmsName: String,
        groupPath: String,
        parentGroupKey: String
    ): List<CameraCardItem> {
        // Giữ ngữ nghĩa "node đầu tiên khớp key theo thứ tự duyệt" như hàm tìm kiếm cũ
        nodeByKey.putIfAbsent(node.key, node)
        val items = when (node) {
            is CameraTreeNode.CameraLeaf -> {
                val cam = node.camera
                if (cam.id != 0) {
                    val loc = when {
                        groupPath.isNotEmpty() && vmsName.isNotEmpty() -> "$groupPath - $vmsName"
                        groupPath.isNotEmpty() -> groupPath
                        vmsName.isNotEmpty() -> vmsName
                        else -> ""
                    }
                    if (loc.isNotEmpty()) {
                        locationById.putIfAbsent(cam.id, loc)
                    }
                    listOf(CameraCardItem(key = "cam-${cam.id}", camera = cam))
                } else {
                    emptyList()
                }
            }
            is CameraTreeNode.GroupNode -> {
                vmsNameByNodeKey.putIfAbsent(node.key, vmsName)
                if (parentGroupKey.isNotEmpty()) {
                    parentGroupKeyByNodeKey.putIfAbsent(node.key, parentGroupKey)
                }
                val gName = node.group.name.trim()
                // Nếu có cấu trúc nhóm cha - con thì giữ nhóm cha lớn nhất làm đại diện đường dẫn
                val nextGroupPath = when {
                    groupPath.isNotEmpty() -> groupPath
                    gName.isNotEmpty() -> gName
                    else -> ""
                }
                mergeUnique(
                    node.children.map {
                        collect(it, vmsName = vmsName, groupPath = nextGroupPath, parentGroupKey = node.key)
                    }
                )
            }
            is CameraTreeNode.VMSNode -> {
                val vName = node.vms.name.trim().ifBlank { "VMS" }
                vmsNameByNodeKey.putIfAbsent(node.key, vName)
                mergeUnique(node.children.map { collect(it, vmsName = vName, groupPath = "", parentGroupKey = "") })
            }
        }
        camerasByNodeKey.putIfAbsent(node.key, items)
        return items
    }

    private fun mergeUnique(lists: List<List<CameraCardItem>>): List<CameraCardItem> {
        if (lists.size == 1) return lists[0]
        val map = LinkedHashMap<Int, CameraCardItem>()
        for (list in lists) for (item in list) map.putIfAbsent(item.camera.id, item)
        return map.values.toList()
    }

    private fun camerasOf(node: CameraTreeNode): List<CameraCardItem> = camerasByNodeKey[node.key].orEmpty()

    fun count(node: CameraTreeNode): Int = camerasOf(node).size

    fun hasNode(key: String): Boolean = nodeByKey.containsKey(key)

    fun findCamera(id: Int): CameraModel? = cameraById[id]

    fun locationLabel(id: Int): String = locationById[id].orEmpty()

    fun camerasForFilter(filterKey: String): List<CameraCardItem> {
        if (filterKey == MonitorViewModel.FILTER_ALL) return allCameras
        val node = nodeByKey[filterKey] ?: return allCameras
        return camerasOf(node)
    }

    /**
     * Trả về cặp `(groupName, vmsName)` cho bộ lọc [filterKey]:
     * - Khi chọn `FILTER_ALL`: trả về `("" to "")` (UI hiển thị "Tất cả camera").
     * - Khi chọn 1 nhóm (kể cả có cấu trúc nhóm cha - con): lấy nhóm cha lớn nhất chứa toàn bộ camera đang hiển thị
     *   và luôn hiển thị ở dạng `Nhóm - VMS`.
     * - Khi chọn 1 VMS: nếu VMS chỉ có 1 nhóm cha chứa toàn bộ camera của VMS đó thì hiển thị `Nhóm - VMS`,
     *   ngược lại hiển thị tên VMS.
     */
    fun filterPathParts(filterKey: String): Pair<String, String> {
        if (filterKey == MonitorViewModel.FILTER_ALL) return "" to ""
        val node = nodeByKey[filterKey] ?: return "" to ""
        return when (node) {
            is CameraTreeNode.GroupNode -> {
                var targetGroup: CameraTreeNode.GroupNode = node
                val targetCount = count(targetGroup)
                val visited = HashSet<String>()
                visited.add(targetGroup.key)
                while (true) {
                    val parentKey = parentGroupKeyByNodeKey[targetGroup.key] ?: break
                    if (!visited.add(parentKey)) break
                    val parentNode = nodeByKey[parentKey] as? CameraTreeNode.GroupNode ?: break
                    if (count(parentNode) == targetCount) {
                        targetGroup = parentNode
                    } else {
                        break
                    }
                }
                val gName = targetGroup.group.name.trim()
                val vName = vmsNameByNodeKey[targetGroup.key].orEmpty()
                gName to vName
            }
            is CameraTreeNode.VMSNode -> {
                val vName = node.vms.name.trim().ifBlank { "VMS" }
                "" to vName
            }
            is CameraTreeNode.CameraLeaf -> "" to ""
        }
    }

    fun matchesSearch(cam: CameraModel, normalizedQuery: String, rawLowerQuery: String): Boolean {
        if (normalizedNameById[cam.id].orEmpty().contains(normalizedQuery)) return true
        val ip = ipTextById[cam.id].orEmpty()
        return ip.isNotEmpty() && ip.contains(rawLowerQuery)
    }

    fun groupRows(expandedNodes: Set<String>): List<GroupSheetRow> {
        if (vmsNodes.isEmpty()) return emptyList()
        val rows = mutableListOf<GroupSheetRow>()

        fun subGroupsOf(children: List<CameraTreeNode>) =
            children.filter { it is CameraTreeNode.GroupNode && count(it) > 0 }

        fun walkGroups(nodes: List<CameraTreeNode>, depth: Int) {
            for (node in nodes) {
                if (node !is CameraTreeNode.GroupNode) continue
                val count = count(node)
                if (count <= 0) continue
                val subGroups = subGroupsOf(node.children)
                val hasSubGroups = subGroups.isNotEmpty()
                val isExpanded = expandedNodes.contains(node.key)
                rows.add(
                    GroupSheetRow(
                        key = node.key,
                        title = node.group.name,
                        depth = depth,
                        hasSubGroups = hasSubGroups,
                        isExpanded = isExpanded,
                        count = count,
                        isVmsNode = false
                    )
                )
                if (hasSubGroups && isExpanded) walkGroups(subGroups, depth + 1)
            }
        }

        for (vmsNode in vmsNodes) {
            val subGroups = subGroupsOf(vmsNode.children)
            val hasSubGroups = subGroups.isNotEmpty()
            val isExpanded = expandedNodes.contains(vmsNode.key)
            rows.add(
                GroupSheetRow(
                    key = vmsNode.key,
                    title = vmsNode.vms.name.ifBlank { "VMS" },
                    depth = 0,
                    hasSubGroups = hasSubGroups,
                    isExpanded = isExpanded,
                    count = count(vmsNode),
                    isVmsNode = true
                )
            )
            if (hasSubGroups && isExpanded) walkGroups(subGroups, 1)
        }
        return rows.distinctBy { it.key }
    }
}

@OptIn(FlowPreview::class)
class MonitorViewModel(
    application: Application,
    private val monitorRepository: MonitorRepository,
    private val webSocketManager: WebSocketManager = (application as TenliApp).container.webSocketManager
) : AndroidViewModel(application) {
    private val app: Application get() = getApplication()

    private val _uiState = MutableStateFlow(MonitorUiState())
    val uiState: StateFlow<MonitorUiState> = _uiState.asStateFlow()

    var activePlaybackVideo by mutableStateOf<VideoModel?>(null)
        private set
    var activePlaybackPlaying by mutableStateOf(false)
        private set
    var activePlaybackInitialSeekMs by mutableLongStateOf(0L)
        private set
    /** Mốc thời gian thực (epoch ms) của kim phát trên Timeline — dùng Compose State riêng để tránh recompose toàn màn hình mỗi 250ms */
    var livePlaybackCursorMs by mutableLongStateOf(0L)
        private set
    /** Mốc kết thúc thực (epoch ms) của đoạn đang ghi hình trực tiếp trên Playback — tách riêng tránh recompose toàn màn hình */
    var livePlaybackRecordingEndMs by mutableLongStateOf(0L)
        private set

    @Volatile private var treeIndex = CameraTreeIndex(emptyList())
    @Volatile private var latestCameraStatusMap: Map<String, String> = emptyMap()
    @Volatile private var pendingCameraStatusRecompute: Boolean = false
    @Volatile private var pendingNetworkRestoreReload: Boolean = false

    /** Dữ liệu gốc chưa lọc phân quyền để dựng lại cây khi quyền tài khoản thay đổi */
    @Volatile private var rawVmsList: List<VMSServiceModel> = emptyList()
    @Volatile private var rawGroupList: List<CameraGroupModel> = emptyList()
    @Volatile private var rawCameraList: List<CameraModel> = emptyList()
    @Volatile private var rawCameraInGroups: List<CameraInGroupModel> = emptyList()

    /** AI services chỉ dùng để lưu kèm cache Monitor (các màn hình khác đọc lại), UI màn hình này không hiển thị */
    @Volatile private var aiServices: List<AIServiceModel> = emptyList()

    private var loadDataJob: Job? = null
    private val streamJobs = arrayOfNulls<Job>(SLOT_COUNT)
    private val blinkJobs = arrayOfNulls<Job>(SLOT_COUNT)
    private val slotSnapshotJobs = arrayOfNulls<Job>(SLOT_COUNT)
    private var snapshotLookupJob: Job? = null
    private var playbackPrewarmJob: Job? = null
    private var playbackFetchJob: Job? = null
    private var playbackLoadMoreDaysJob: Job? = null
    private var playbackOlderInDayJob: Job? = null
    private var playbackThumbPrefetchJob: Job? = null
    private var playbackRecordExportJob: Job? = null
    @Volatile private var playbackRecordingCameraId: Int? = null
    @Volatile private var playbackRecordingDateMs: Long = 0L
    @Volatile private var playbackRecordAutoStopInFlight: Boolean = false
    private val playbackDayJobs = java.util.concurrent.ConcurrentHashMap<String, Job>()
    private val playbackSessionCache = LruCache<String, PlaybackSessionCacheEntry>(PLAYBACK_SESSION_CACHE_MAX_SIZE)
    private val playbackTimelineDayCache = LruCache<String, PlaybackTimelineDayState>(PLAYBACK_SESSION_CACHE_MAX_SIZE)
    private val playbackSeekToken = java.util.concurrent.atomic.AtomicLong(0L)
    @Volatile private var pendingOlderSeekTargetMs: Long? = null
    private var cameraEventPrewarmJob: Job? = null
    private var cameraEventFetchJob: Job? = null
    private var cameraEventPaginateJob: Job? = null
    private val cameraEventRealtimeChannel = Channel<Boolean>(Channel.CONFLATED)
    @Volatile private var lastCameraEventRawId: Int? = null
    @Volatile private var lastCameraEventRawIdByType: Map<String, Int?> = emptyMap()
    @Volatile private var exhaustedCameraEventTypes: Set<String> = emptySet()
    @Volatile private var effectiveCameraUnfilteredTypes: List<String> = emptyList()
    @Volatile private var playbackLoadedForCameraId: Int? = null
    @Volatile private var eventsLoadedForCameraId: Int? = null
    @Volatile private var playbackCurrentSearchDayMs: Long? = null
    @Volatile private var playbackMinSearchDayMs: Long? = null
    @Volatile private var playbackRangeMinMs: Long = 0L
    @Volatile private var playbackRangeMaxMs: Long = 0L

    private data class PlaybackSessionCacheEntry(
        val dayGroups: List<PlaybackDayGroup>,
        val hasMoreDays: Boolean,
        val nextSearchDayMs: Long?,
        val minSearchDayMs: Long?,
        val rangeMinMs: Long,
        val rangeMaxMs: Long,
        val updatedAt: Long
    )

    @Volatile private var isMonitorTabActive: Boolean = false
    private val cardSnapshotJobs = java.util.concurrent.ConcurrentHashMap<Int, Job>()
    @Volatile
    private var currentVisibleCameras: List<CameraModel> = emptyList()
    @Volatile
    private var currentVisibleCameraIds: Set<Int> = emptySet()
    private val retriedCardSnapshotIds = java.util.Collections.synchronizedSet(mutableSetOf<Int>())
    private val snapshotFetchSemaphore = kotlinx.coroutines.sync.Semaphore(4)

    companion object {
        const val CAMERA_PAGE_SIZE = 10
        const val SLOT_COUNT = 4
        const val FILTER_ALL = "all"

        private const val PREF_EXPANDED_NODES = "saved_expanded_nodes"
        private const val PREF_GRID_SIZE = "saved_monitor_grid_size"
        private const val PREF_GRID_CAMERA_IDS = "saved_monitor_grid_camera_ids"
        private const val PREF_CAMERA_ID = "saved_monitor_camera_id"

        /** Đồng bộ PlaybackPage.vue (VMS mode) & Timeline 24h: tải tối đa 1500 đoạn (~25 giờ) trong 1 ngày */
        private const val PLAYBACK_PER_DAY_COUNT = 12
        private const val PLAYBACK_TIMELINE_DAY_COUNT = 1500
        private const val PLAYBACK_SEGMENT_MERGE_GAP_MS = PlaybackTimelineEngine.SEGMENT_MERGE_GAP_MS
        private const val PLAYBACK_DAYS_BATCH = 8
        private const val PLAYBACK_SESSION_CACHE_MAX_SIZE = 24
        private const val PLAYBACK_SESSION_CACHE_TTL_MS = 5L * 60L * 1000L
        private const val PLAYBACK_TODAY_CACHE_TTL_MS = 60_000L
        private const val PLAYBACK_BACKFILL_MAX_LOOPS = 12
        private const val PLAYBACK_BACKFILL_STEP_DELAY_MS = 60L
        private val PLAYBACK_SPEED_STEPS = floatArrayOf(1f, 2f, 4f, 0.5f)

        /** Đồng bộ EventViewModel: mỗi batch lấy 50 bản ghi thô, lọc tối thiểu 20 sự kiện hợp lệ */
        private const val EVENT_RAW_BATCH_SIZE = 50
        private const val EVENT_PAGE_TARGET_COUNT = 20
        private const val EVENT_MAX_BATCH_ATTEMPTS = 5
        private const val MAX_REALTIME_CAMERA_EVENTS = 500
        private const val STATUS_DEBOUNCE_MS = 350L

        /** Đồng bộ LiveVideoView.vue: poll `LiveStream` mỗi 2000ms, tối đa 10 lần trên mobile */
        private const val LIVE_POLL_MAX_ATTEMPTS = 10
        private const val LIVE_POLL_INTERVAL_MS = 2000L
        private const val BLINK_DURATION_MS = 1000L
        private const val RETRY_MAX_DELAY_MS = 8000L
        private const val NO_IMAGE = "NO_IMAGE"
        private const val SNAPSHOT_CARD_WIDTH_PX = 420
        private const val SNAPSHOT_CARD_HEIGHT_PX = 236

        private val RTSP_HOST_REGEX = Regex("(?i)^rtsp://(?:[^@/\\s]+@)?([^:/?\\s]+)")
        private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")

        fun normalizeVietnameseText(str: String): String {
            if (str.isEmpty()) return ""
            return Normalizer.normalize(str, Normalizer.Form.NFD)
                .replace(DIACRITICS_REGEX, "")
                .replace('đ', 'd')
                .replace('Đ', 'd')
                .lowercase()
                .trim()
        }

        fun extractHostFromRtsp(rtspUrl: String): String {
            if (rtspUrl.isBlank()) return ""
            val match = RTSP_HOST_REGEX.find(rtspUrl.trim())
            return match?.groupValues?.getOrNull(1)?.lowercase().orEmpty()
        }

        fun getCameraIpText(cam: CameraModel): String {
            val mainHost = extractHostFromRtsp(cam.main)
            if (mainHost.isNotEmpty()) return mainHost
            return extractHostFromRtsp(cam.sub)
        }

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as TenliApp
                MonitorViewModel(
                    application = application,
                    monitorRepository = application.container.monitorRepository,
                    webSocketManager = application.container.webSocketManager
                )
            }
        }

        fun isCameraOffline(cam: CameraModel, statusMap: Map<String, String>): Boolean {
            val wsStatus = statusMap["cam-0-${cam.id}"]
                ?: statusMap["cam-${cam.vmsId}-${cam.cameraId}"]
                ?: statusMap["cam-${cam.vmsId}-${cam.id}"]
                ?: statusMap["cam-${cam.id}"]
            var isOffline = wsStatus == "red"
            if (!isOffline && wsStatus != "green") {
                val issues = cam.extra?.latestReport?.issues
                if (issues != null && (issues.contains("loi_ket_noi") || issues.contains("mat_ket_noi"))) {
                    isOffline = true
                }
            }
            return isOffline
        }

        /** Đồng bộ LiveVideoView.vue (line 969): trên mobile ưu tiên luồng phụ (channel = 1, độ phân giải thấp) nếu có */
        private fun preferredChannel(camera: CameraModel): Int = if (camera.sub.isNotBlank()) 1 else 0

        private fun List<SelectedCamera?>.toPaddedMutableList(): MutableList<SelectedCamera?> =
            toMutableList().also { list -> while (list.size < SLOT_COUNT) list.add(null) }

        private fun buildTree(
            vmsList: List<VMSServiceModel>,
            groupList: List<CameraGroupModel>,
            cameraList: List<CameraModel>,
            cameraInGroups: List<CameraInGroupModel>
        ): List<CameraTreeNode> {
            val permittedCameraList = UserPermissionManager.filterPermittedCameras(cameraList)
            if (permittedCameraList.isEmpty()) return emptyList()

            val treeData = mutableListOf<CameraTreeNode>()
            val groupMapData = mutableMapOf<String, CameraTreeNode.GroupNode>()

            val camerasByVms = permittedCameraList.distinctBy { it.id }.groupBy { it.vmsId }
            val groupsByVms = groupList.distinctBy { "${it.vmsId}_${it.id}" }.groupBy { it.vmsId }
            val cameraInGroupByVms = mutableMapOf<Int, MutableList<CameraInGroupModel>>()
            val cameraById = permittedCameraList.associateBy { it.id }

            val baseVmsList = (
                listOf(VMSServiceModel(id = 0, name = "VMS Local", privateHost = "", publicHost = "", apiKey = "")) +
                    vmsList
                ).distinctBy { it.id }
            val knownVmsIds = baseVmsList.mapTo(HashSet()) { it.id }
            val extraVmsServices = camerasByVms.keys
                .filter { it !in knownVmsIds }
                .map { vmsId ->
                    VMSServiceModel(id = vmsId, name = "VMS $vmsId", privateHost = "", publicHost = "", apiKey = "")
                }
            val fullVmsList = baseVmsList + extraVmsServices

            for (item in cameraInGroups) {
                val cam = cameraById[item.cameraId] ?: continue
                cameraInGroupByVms.getOrPut(cam.vmsId) { mutableListOf() }.add(item)
            }

            for (service in fullVmsList) {
                val serviceId = service.id

                val groups = groupsByVms[serviceId] ?: emptyList()
                val cameras = camerasByVms[serviceId] ?: emptyList()
                val camGroups = cameraInGroupByVms[serviceId] ?: emptyList()

                val vmsNode = CameraTreeNode.VMSNode(service, mutableListOf(), "vms-$serviceId")
                treeData.add(vmsNode)

                val nonRootGroups = groups.filter { it.parentGroupId != 0 }
                for (group in nonRootGroups) {
                    val groupNodeKey = "group-$serviceId-${group.id}"
                    groupMapData[groupNodeKey] = CameraTreeNode.GroupNode(group, mutableListOf(), groupNodeKey)
                }
                for (group in nonRootGroups) {
                    val groupNodeKey = "group-$serviceId-${group.id}"
                    val groupNode = groupMapData[groupNodeKey] ?: continue
                    val parentKey = "group-$serviceId-${group.parentGroupId}"
                    val parentNode = if (parentKey != groupNodeKey) groupMapData[parentKey] else null
                    if (parentNode != null) {
                        parentNode.children.add(groupNode)
                    } else {
                        vmsNode.children.add(groupNode)
                    }
                }

                val groupedCameraIds = mutableSetOf<Int>()
                val addedInGroup = HashSet<String>()
                fun camKey(cam: CameraModel) = "cam-$serviceId-${cam.id}"

                for (item in camGroups) {
                    val cam = cameraById[item.cameraId] ?: continue
                    val groupNodeKey = "group-$serviceId-${item.groupId}"
                    val groupNode = groupMapData[groupNodeKey] ?: continue
                    groupedCameraIds.add(cam.id)
                    if (addedInGroup.add("$groupNodeKey-${cam.id}")) {
                        groupNode.children.add(CameraTreeNode.CameraLeaf(cam, camKey(cam)))
                    }
                }

                for (cam in cameras) {
                    if (groupedCameraIds.contains(cam.id)) continue
                    vmsNode.children.add(CameraTreeNode.CameraLeaf(cam, camKey(cam)))
                }

                sortNodeChildren(vmsNode.children)
            }

            pruneEmptyNodes(treeData)
            return treeData.toList()
        }

        private fun pruneEmptyNodes(nodes: MutableList<CameraTreeNode>) {
            val it = nodes.iterator()
            while (it.hasNext()) {
                val children = when (val node = it.next()) {
                    is CameraTreeNode.GroupNode -> node.children
                    is CameraTreeNode.VMSNode -> node.children
                    is CameraTreeNode.CameraLeaf -> continue
                }
                pruneEmptyNodes(children)
                if (children.isEmpty()) it.remove()
            }
        }

        /** Nhóm con đứng trước, camera lẻ đứng sau (sort ổn định – giữ thứ tự gốc trong cùng loại) */
        private fun sortNodeChildren(children: MutableList<CameraTreeNode>) {
            if (children.size <= 1) return
            children.sortBy { if (it is CameraTreeNode.CameraLeaf) 1 else 0 }
            for (child in children) {
                when (child) {
                    is CameraTreeNode.GroupNode -> sortNodeChildren(child.children)
                    is CameraTreeNode.VMSNode -> sortNodeChildren(child.children)
                    is CameraTreeNode.CameraLeaf -> Unit
                }
            }
        }

        private fun findFirstCamera(nodes: List<CameraTreeNode>): CameraModel? {
            for (node in nodes) {
                val found = when (node) {
                    is CameraTreeNode.CameraLeaf -> node.camera
                    is CameraTreeNode.GroupNode -> findFirstCamera(node.children)
                    is CameraTreeNode.VMSNode -> findFirstCamera(node.children)
                }
                if (found != null) return found
            }
            return null
        }
    }

    init {
        val savedNodes = monitorRepository.getExpandedNodesPref()
        val savedFavorites = monitorRepository.getFavoriteCameraIds()
        latestCameraStatusMap = webSocketManager.cameraStatusMap.value
        _uiState.update {
            it.copy(
                isLoading = true,
                expandedNodes = savedNodes,
                favoriteCameraIds = savedFavorites,
                gridSize = 1
            )
        }

        viewModelScope.launch(Dispatchers.Default) {
            webSocketManager.cameraStatusMap
                .debounce(STATUS_DEBOUNCE_MS)
                .collect { statusMap ->
                    latestCameraStatusMap = statusMap
                    if (isMonitorTabActive) {
                        recomputeOfflineCameras(statusMap)
                    } else {
                        pendingCameraStatusRecompute = true
                    }
                }
        }

        // Lắng nghe cập nhật snapshot (vd. frame vừa chụp từ luồng live) để đồng bộ ngay lên thẻ camera & ô live
        viewModelScope.launch {
            monitorRepository.snapshotUpdates.collect { (camId, rawLink) ->
                val resolved = resolveFullMediaUrl(rawLink)
                if (resolved.isNotEmpty()) {
                    _uiState.update { cur ->
                        val updatedMap = if (cur.cameraSnapshots[camId] == resolved) {
                            cur.cameraSnapshots
                        } else {
                            cur.cameraSnapshots + (camId to resolved)
                        }
                        val updatedSelected = cur.selectedCameras.map { sel ->
                            // Chỉ cập nhật ảnh nền ô live nếu ô đó chưa có ảnh nền, hoặc khi nhận được frame mới chụp trực tiếp từ luồng Live (file://)
                            if (sel != null &&
                                sel.camera.id == camId &&
                                sel.fallbackImageUrl != resolved &&
                                (sel.fallbackImageUrl.isEmpty() || resolved.startsWith("file://"))
                            ) {
                                sel.copy(fallbackImageUrl = resolved)
                            } else {
                                sel
                            }
                        }
                        if (updatedMap === cur.cameraSnapshots && updatedSelected == cur.selectedCameras) {
                            cur
                        } else {
                            cur.copy(cameraSnapshots = updatedMap, selectedCameras = updatedSelected)
                        }
                    }
                }
            }
        }

        viewModelScope.launch {
            EventBus.networkRestored.collect {
                if (isMonitorTabActive) {
                    loadData()
                } else {
                    pendingNetworkRestoreReload = true
                }
            }
        }

        viewModelScope.launch {
            EventBus.eventReportedFalse.collect { eventId ->
                _uiState.update { state ->
                    if (state.cameraEvents.any { it.id == eventId }) {
                        state.copy(cameraEvents = state.cameraEvents.filter { it.id != eventId })
                    } else {
                        state
                    }
                }
            }
        }

        viewModelScope.launch(Dispatchers.IO) {
            for (mayLagDbCommit in cameraEventRealtimeChannel) {
                val state = _uiState.value
                if (!isMonitorTabActive ||
                    state.selectedCameras.getOrNull(0) == null ||
                    state.cameraDetailTab != CameraDetailTab.EVENTS ||
                    state.cameraEventTimeFilter != TimeFilter.TODAY
                ) {
                    continue
                }
                processRealtimeCameraEvents(mayLagDbCommit = mayLagDbCommit)
                delay(350L)
            }
        }

        viewModelScope.launch {
            webSocketManager.notifyEvent.collect { notify ->
                val state = _uiState.value
                if (isMonitorTabActive &&
                    state.selectedCameras.getOrNull(0) != null &&
                    state.cameraDetailTab == CameraDetailTab.EVENTS &&
                    state.cameraEventTimeFilter == TimeFilter.TODAY
                ) {
                    val mayLag = notify.event != WebSocketManager.TOPIC_APP_RESUMED
                    cameraEventRealtimeChannel.trySend(mayLag)
                }
            }
        }

        viewModelScope.launch {
            var lastVersion = UserPermissionManager.permissionState.value.version
            UserPermissionManager.permissionState.collect { permState ->
                if (permState.version != lastVersion) {
                    lastVersion = permState.version
                    if (UserSession.accessToken.isEmpty()) return@collect
                    if (rawCameraList.isNotEmpty() || rawVmsList.isNotEmpty()) {
                        val rebuiltIndex = buildIndex(rawVmsList, rawGroupList, rawCameraList, rawCameraInGroups)
                        applyTree(rebuiltIndex)
                    }
                    val openCam = _uiState.value.selectedCameras.getOrNull(0)?.camera
                    if (openCam != null &&
                        (!permState.canAccessLiveStream || !UserPermissionManager.isCameraPermitted(openCam))
                    ) {
                        closeLiveCamera()
                    } else if (openCam != null) {
                        val currentDetailTab = _uiState.value.cameraDetailTab
                        if (currentDetailTab == CameraDetailTab.PLAYBACK && !permState.canAccessPlayback) {
                            selectCameraDetailTab(CameraDetailTab.LIVE)
                        } else if (currentDetailTab == CameraDetailTab.EVENTS && !permState.canAccessEvents) {
                            selectCameraDetailTab(CameraDetailTab.LIVE)
                        }
                    }
                }
            }
        }

        loadData()
    }

    // ---------------------------------------------------------------------------------------------
    // URL helpers
    // ---------------------------------------------------------------------------------------------

    private fun getBaseDomain(): String {
        var base = UserSession.domain
            .trim()
            .trimEnd('/')
        if (base.endsWith("/api/v1")) {
            base = base.removeSuffix("/api/v1")
        }
        return base
    }

    fun resolveMediaUrl(rawUrl: String): String = resolveFullMediaUrl(rawUrl)

    private fun resolveFullMediaUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed == NO_IMAGE) return ""
        if (trimmed.startsWith("http://") ||
            trimmed.startsWith("https://") ||
            trimmed.startsWith("file://") ||
            trimmed.startsWith("data:")
        ) {
            return trimmed
        }
        val base = getBaseDomain()
        return if (trimmed.startsWith("/")) "$base$trimmed" else "$base/$trimmed"
    }

    private fun resolveWebSocketUrl(rawLink: String): String {
        val trimmed = rawLink.trim()
        if (trimmed.isEmpty()) return ""
        var resolved = trimmed
        if (resolved.startsWith("/")) {
            resolved = "${getBaseDomain()}$resolved"
        } else if (!resolved.startsWith("ws://") &&
            !resolved.startsWith("wss://") &&
            !resolved.startsWith("http://") &&
            !resolved.startsWith("https://")
        ) {
            resolved = "${getBaseDomain()}/$resolved"
        }
        if (resolved.startsWith("http://")) resolved = resolved.replaceFirst("http://", "ws://")
        if (resolved.startsWith("https://")) resolved = resolved.replaceFirst("https://", "wss://")
        return resolved
    }

    /** Đọc link snapshot đã cache (có truy cập đĩa) trên IO. Trả về null nếu chưa có cache. */
    private suspend fun readCachedSnapshot(camera: CameraModel): String? = withContext(Dispatchers.IO) {
        monitorRepository.getCachedCameraImageLink(camera.id)?.let(::resolveFullMediaUrl)
    }

    fun saveCapturedCameraFrame(cameraId: Int, bitmap: Bitmap) {
        monitorRepository.saveCapturedCameraFrame(cameraId, bitmap)
    }

    // ---------------------------------------------------------------------------------------------
    // State helpers
    // ---------------------------------------------------------------------------------------------

    private fun computeOfflineCameraIds(
        cameras: List<CameraCardItem>,
        statusMap: Map<String, String>
    ): Set<Int> {
        if (cameras.isEmpty()) return emptySet()
        val offline = HashSet<Int>()
        for (item in cameras) {
            if (isCameraOffline(item.camera, statusMap)) {
                offline.add(item.camera.id)
            }
        }
        return offline
    }

    private fun recomputeOfflineCameras(statusMap: Map<String, String>) {
        val index = treeIndex
        val nextOffline = computeOfflineCameraIds(index.allCameras, statusMap)
        _uiState.update { cur ->
            if (cur.offlineCameraIds == nextOffline) cur
            else cur.copy(offlineCameraIds = nextOffline).withDerivedData(index)
        }
    }

    /**
     * Chuẩn hoá bộ lọc/trang và tính lại dữ liệu suy ra (danh sách camera theo trang, cây nhóm...).
     * Chỉ gọi khi cây / bộ lọc / tìm kiếm / trang / nhóm mở rộng thay đổi. Giữ nguyên instance list cũ nếu nội dung
     * không đổi để Compose bỏ qua recomposition.
     */
    private fun MonitorUiState.withDerivedData(index: CameraTreeIndex = treeIndex): MonitorUiState {
        val filterKey = if (selectedFilterNodeKey != FILTER_ALL &&
            (index.vmsNodes.isEmpty() || !index.hasNode(selectedFilterNodeKey))
        ) FILTER_ALL else selectedFilterNodeKey

        val baseCameras = index.camerasForFilter(filterKey)
        val query = searchQuery.trim()
        val searchFiltered = if (query.isEmpty()) {
            baseCameras
        } else {
            val normalizedQuery = normalizeVietnameseText(query)
            val rawLower = query.lowercase()
            baseCameras.filter { index.matchesSearch(it.camera, normalizedQuery, rawLower) }
        }

        val favCount = if (favoriteCameraIds.isEmpty()) 0 else searchFiltered.count { it.camera.id in favoriteCameraIds }
        val offCount = if (offlineCameraIds.isEmpty()) 0 else searchFiltered.count { it.camera.id in offlineCameraIds }

        val quickFiltered = when (quickFilter) {
            CameraQuickFilter.ALL -> searchFiltered
            CameraQuickFilter.FAVORITES -> searchFiltered.filter { it.camera.id in favoriteCameraIds }
            CameraQuickFilter.OFFLINE -> searchFiltered.filter { it.camera.id in offlineCameraIds }
        }

        val displayed = if (favoriteCameraIds.isEmpty() || quickFilter == CameraQuickFilter.FAVORITES) {
            quickFiltered
        } else {
            quickFiltered.sortedByDescending { it.camera.id in favoriteCameraIds }
        }

        // Ưu tiên nạp đồng bộ tức thì (0ms) từ RAM cache cho toàn bộ camera được lọc
        var updatedSnapshots = cameraSnapshots
        var snapshotsChanged = false
        for (item in displayed) {
            val cam = item.camera
            val camId = cam.id
            if (camId != 0 && updatedSnapshots[camId].isNullOrEmpty()) {
                val memRaw = monitorRepository.getCachedCameraImageLinkInMemory(camId)
                if (!memRaw.isNullOrBlank()) {
                    val resolved = resolveFullMediaUrl(memRaw)
                    if (resolved.isNotEmpty()) {
                        if (!snapshotsChanged) {
                            updatedSnapshots = HashMap(cameraSnapshots)
                            snapshotsChanged = true
                        }
                        (updatedSnapshots as MutableMap<Int, String?>)[camId] = resolved
                    }
                }
            }
        }

        val rows = index.groupRows(expandedNodes)
        val (filterGroupName, filterVmsName) = index.filterPathParts(filterKey)

        return copy(
            selectedFilterNodeKey = filterKey,
            currentCameraPage = 1,
            cameraSnapshots = updatedSnapshots,
            hasAvailableCameras = index.vmsNodes.isNotEmpty(),
            totalAllCamerasCount = index.totalCameraCount,
            totalFilteredCamerasCount = displayed.size,
            favoriteCamerasCount = favCount,
            offlineCamerasCount = offCount,
            groupTreeRows = if (rows == groupTreeRows) groupTreeRows else rows,
            pagedCameraItems = if (displayed == pagedCameraItems) pagedCameraItems else displayed,
            totalCameraPages = 1,
            selectedFilterGroupName = filterGroupName,
            selectedFilterVmsName = filterVmsName
        )
    }

    /** Cập nhật 1 ô đang phát nếu ô đó vẫn đang giữ đúng camera [cameraId]. */
    private inline fun updateSlot(
        slotIndex: Int,
        cameraId: Int,
        crossinline transform: (SelectedCamera) -> SelectedCamera
    ) {
        _uiState.update { state ->
            val current = state.selectedCameras.getOrNull(slotIndex)
            if (current == null || current.camera.id != cameraId) return@update state
            val next = transform(current)
            if (next == current) {
                state
            } else {
                state.copy(selectedCameras = state.selectedCameras.toPaddedMutableList().also { it[slotIndex] = next })
            }
        }
    }

    private fun cancelStreamJob(slotIndex: Int) {
        streamJobs[slotIndex]?.cancel()
        streamJobs[slotIndex] = null
    }

    private fun cancelSlotSnapshotJob(slotIndex: Int) {
        slotSnapshotJobs[slotIndex]?.cancel()
        slotSnapshotJobs[slotIndex] = null
    }

    override fun onCleared() {
        super.onCleared()
        loadDataJob?.cancel()
        loadDataJob = null
        for (i in 0 until SLOT_COUNT) {
            cancelStreamJob(i)
            cancelSlotSnapshotJob(i)
            blinkJobs[i]?.cancel()
            blinkJobs[i] = null
        }
        cancelAllCardSnapshotFetches()
        cancelCameraDetailSubJobs()
        playbackRecordExportJob?.cancel()
        playbackRecordExportJob = null
        playbackSessionCache.evictAll()
    }

    // ---------------------------------------------------------------------------------------------
    // Tab / grid / selection
    // ---------------------------------------------------------------------------------------------

    fun setMonitorTabActive(active: Boolean) {
        webSocketManager.setReportsActive(active, "monitor")
        if (active) {
            webSocketManager.connectAllReports()
        }
        if (isMonitorTabActive == active) return
        isMonitorTabActive = active
        if (!active) {
            // Dừng mọi vòng poll LiveStream / retry, huỷ tải snapshot và tác vụ phụ khi màn hình không hiển thị hoặc app vào nền.
            // Đồng thời xóa ngay streamUrl cũ (token WS chỉ dùng 1 lần) để khi quay lại không khởi tạo nhầm ExoPlayer với link cũ ở Frame 1.
            for (i in 0 until SLOT_COUNT) {
                cancelStreamJob(i)
                cancelSlotSnapshotJob(i)
            }
            cancelAllCardSnapshotFetches()
            cancelCameraDetailSubJobs()
            _uiState.update { cur ->
                val hasActiveStreamUrl = cur.selectedCameras.any { it != null && it.streamUrl.isNotEmpty() }
                if (!hasActiveStreamUrl) {
                    cur
                } else {
                    cur.copy(
                        selectedCameras = cur.selectedCameras.map { sel ->
                            if (sel != null && sel.streamUrl.isNotEmpty()) {
                                sel.copy(streamUrl = "", retryCount = 0, hasFallbackTried = false)
                            } else {
                                sel
                            }
                        }
                    )
                }
            }
        } else {
            if (pendingCameraStatusRecompute) {
                pendingCameraStatusRecompute = false
                viewModelScope.launch(Dispatchers.Default) {
                    val statusMap = webSocketManager.cameraStatusMap.value
                    latestCameraStatusMap = statusMap
                    recomputeOfflineCameras(statusMap)
                }
            }
            if (pendingNetworkRestoreReload) {
                pendingNetworkRestoreReload = false
                loadData()
            }
        }
    }

    fun setGridSize(size: Int) {
        val normalized = if (size == 4) 4 else 1
        if (_uiState.value.gridSize == normalized) return
        monitorRepository.saveGridSizePref(normalized)

        if (normalized == 1) {
            // Các ô 2..4 không còn hiển thị: dừng poll và bỏ link live cũ (link WS dùng 1 lần) để khi quay lại 2x2 lấy link mới
            for (idx in 1 until SLOT_COUNT) cancelStreamJob(idx)
        }

        _uiState.update { state ->
            val newActiveSlot = if (normalized == 1) {
                0
            } else {
                (0 until SLOT_COUNT).firstOrNull { state.selectedCameras.getOrNull(it) == null } ?: 0
            }
            val cameras = if (normalized == 1) {
                state.selectedCameras.mapIndexed { idx, cam ->
                    if (idx == 0 || cam == null) cam
                    else cam.copy(streamUrl = "", retryCount = 0, hasFallbackTried = false)
                }
            } else {
                state.selectedCameras
            }
            state.copy(gridSize = normalized, activeSlotIndex = newActiveSlot, selectedCameras = cameras)
        }

        if (normalized == 4) {
            val currentCameras = _uiState.value.selectedCameras
            for (idx in 1 until SLOT_COUNT) {
                val selected = currentCameras.getOrNull(idx)
                if (selected != null && selected.streamUrl.isEmpty()) {
                    ensureCameraSnapshotUrl(selected.camera, idx, force = false)
                    startLiveStreamPolling(selected.camera, idx, channel = selected.channel, isFallback = false)
                }
            }
        }
    }

    private data class ExternalMonitorFilterRestoreState(
        val selectedFilterNodeKey: String,
        val searchQuery: String,
        val quickFilter: CameraQuickFilter
    )

    private var savedMonitorFilterBeforeExternalNav: ExternalMonitorFilterRestoreState? = null

    fun setSearchQuery(query: String) {
        savedMonitorFilterBeforeExternalNav = null
        _uiState.update { it.copy(searchQuery = query, currentCameraPage = 1).withDerivedData() }
        loadVisibleCameraSnapshots()
    }

    fun setQuickFilter(filter: CameraQuickFilter) {
        savedMonitorFilterBeforeExternalNav = null
        val currentFilter = _uiState.value.quickFilter
        val nextFilter = if (currentFilter == filter && filter != CameraQuickFilter.ALL) {
            CameraQuickFilter.ALL
        } else {
            filter
        }
        if (currentFilter == nextFilter) return
        _uiState.update { it.copy(quickFilter = nextFilter, currentCameraPage = 1).withDerivedData() }
        loadVisibleCameraSnapshots()
    }

    fun applyExternalQuickFilter(filter: CameraQuickFilter) {
        if (savedMonitorFilterBeforeExternalNav == null) {
            val current = _uiState.value
            savedMonitorFilterBeforeExternalNav = ExternalMonitorFilterRestoreState(
                selectedFilterNodeKey = current.selectedFilterNodeKey,
                searchQuery = current.searchQuery,
                quickFilter = current.quickFilter
            )
        }
        if (_uiState.value.selectedCameras.getOrNull(0) != null) {
            closeLiveCamera()
        }
        _uiState.update {
            it.copy(
                selectedFilterNodeKey = FILTER_ALL,
                searchQuery = "",
                quickFilter = filter,
                currentCameraPage = 1
            ).withDerivedData()
        }
        loadVisibleCameraSnapshots()
    }

    fun clearTemporaryExternalQuickFilter(): Boolean {
        val prev = savedMonitorFilterBeforeExternalNav ?: return false
        savedMonitorFilterBeforeExternalNav = null
        val current = _uiState.value
        if (current.selectedFilterNodeKey == prev.selectedFilterNodeKey &&
            current.searchQuery == prev.searchQuery &&
            current.quickFilter == prev.quickFilter
        ) {
            return false
        }
        _uiState.update {
            it.copy(
                selectedFilterNodeKey = prev.selectedFilterNodeKey,
                searchQuery = prev.searchQuery,
                quickFilter = prev.quickFilter,
                currentCameraPage = 1
            ).withDerivedData()
        }
        loadVisibleCameraSnapshots()
        return true
    }

    fun toggleFavoriteCamera(cameraId: Int) {
        if (cameraId == 0) return
        var added = false
        _uiState.update { state ->
            val nextFavs = if (cameraId in state.favoriteCameraIds) {
                added = false
                state.favoriteCameraIds - cameraId
            } else {
                added = true
                state.favoriteCameraIds + cameraId
            }
            monitorRepository.saveFavoriteCameraIds(nextFavs)
            state.copy(favoriteCameraIds = nextFavs).withDerivedData()
        }
        val isEnglish = com.tenli.oneview.data.local.GlobalData.preferences
            .getString("selected_language", "vi") == "en"
        if (added) {
            MobileTopPopupManager.info(
                if (isEnglish) "Pinned camera to favorites" else "Đã ghim camera yêu thích"
            )
        } else {
            MobileTopPopupManager.info(
                if (isEnglish) "Removed from favorites" else "Đã bỏ ghim camera yêu thích"
            )
        }
        loadVisibleCameraSnapshots()
    }

    fun handleCellTap(index: Int) {
        if (index !in 0 until SLOT_COUNT) return
        if (_uiState.value.gridSize == 4) {
            _uiState.update { it.copy(activeSlotIndex = index) }
        }
    }

    private fun setBlink(index: Int, value: Boolean) {
        _uiState.update { state ->
            val updated = state.blinkStates.toMutableList()
            while (updated.size < SLOT_COUNT) updated.add(false)
            updated[index] = value
            state.copy(blinkStates = updated)
        }
    }

    fun triggerBlink(index: Int) {
        if (index !in 0 until SLOT_COUNT) return
        blinkJobs[index]?.cancel()
        setBlink(index, true)
        blinkJobs[index] = viewModelScope.launch {
            delay(BLINK_DURATION_MS)
            setBlink(index, false)
        }
    }

    fun openGroupFilterSheet() {
        _uiState.update { it.copy(showGroupFilterSheet = true) }
    }

    fun closeGroupFilterSheet() {
        _uiState.update { it.copy(showGroupFilterSheet = false) }
    }

    fun handleGroupRowClick(groupKey: String) {
        savedMonitorFilterBeforeExternalNav = null
        _uiState.update { state ->
            val nextFilterKey = if (groupKey == FILTER_ALL || state.selectedFilterNodeKey == groupKey) {
                FILTER_ALL
            } else {
                groupKey
            }
            state.copy(
                selectedFilterNodeKey = nextFilterKey,
                currentCameraPage = 1,
                showGroupFilterSheet = false
            ).withDerivedData()
        }
        loadVisibleCameraSnapshots()
    }

    fun setCameraPage(page: Int) {
        _uiState.update { it.copy(currentCameraPage = page).withDerivedData() }
        loadVisibleCameraSnapshots()
    }

    fun prevCameraPage() {
        val cur = _uiState.value.currentCameraPage
        if (cur > 1) setCameraPage(cur - 1)
    }

    fun nextCameraPage() {
        val state = _uiState.value
        if (state.currentCameraPage < state.totalCameraPages) setCameraPage(state.currentCameraPage + 1)
    }

    fun toggleNodeExpansion(nodeId: String) {
        val current = _uiState.value.expandedNodes
        val next = if (current.contains(nodeId)) current - nodeId else current + nodeId
        monitorRepository.saveExpandedNodesPref(next)
        _uiState.update { it.copy(expandedNodes = next).withDerivedData() }
    }

    private fun saveSelectedCamerasToPrefs(cameras: List<SelectedCamera?>) {
        val idsCsv = (0 until SLOT_COUNT).joinToString(",") { idx ->
            (cameras.getOrNull(idx)?.camera?.id ?: -1).toString()
        }
        val firstCamId = cameras.getOrNull(0)?.camera?.id
        monitorRepository.saveSelectedCameraIdsPref(idsCsv, firstCamId)
    }

    // ---------------------------------------------------------------------------------------------
    // Snapshot thẻ camera (danh sách) - Ưu tiên cache (RAM 0ms + Disk) & chỉ tải mạng cho camera đang hiển thị
    // ---------------------------------------------------------------------------------------------

    /**
     * Được gọi từ UI mỗi khi tập hợp các thẻ camera đang hiển thị trong khung nhìn (`LazyVerticalGrid`)
     * thay đổi. Ngay lập tức hủy các job đang tải dở của những camera đã cuộn khuất khỏi màn hình,
     * đồng thời nạp ảnh cache và tải làm mới cho các camera đang hiển thị.
     */
    fun onVisibleCamerasChanged(visibleCameras: List<CameraModel>) {
        val validVisible = visibleCameras.filter { it.id != 0 }
        val newVisibleIds = validVisible.mapTo(HashSet(validVisible.size)) { it.id }
        currentVisibleCameras = validVisible
        currentVisibleCameraIds = newVisibleIds

        // Hủy ngay lập tức các yêu cầu tải snapshot đang dở của camera không còn nằm trong vùng hiển thị
        val iterator = cardSnapshotJobs.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (!newVisibleIds.contains(entry.key)) {
                entry.value.cancel()
                iterator.remove()
            }
        }

        if (validVisible.isNotEmpty()) {
            loadVisibleCameraSnapshots(validVisible)
        }
    }

    /**
     * Hủy toàn bộ các tác vụ tải snapshot thẻ camera đang chạy (ví dụ khi mở màn hình xem Live hoặc rời tab).
     */
    fun cancelAllCardSnapshotFetches() {
        snapshotLookupJob?.cancel()
        snapshotLookupJob = null
        val iterator = cardSnapshotJobs.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            entry.value.cancel()
            iterator.remove()
        }
    }

    fun loadVisibleCameraSnapshots(explicitVisible: List<CameraModel>? = null) {
        if (!isMonitorTabActive) return
        val state = _uiState.value
        val allDisplayedCameras = state.pagedCameraItems.map { it.camera }.filter { it.id != 0 }
        val visibleCameras = (explicitVisible ?: currentVisibleCameras)
            .filter { it.id != 0 }
            .ifEmpty { allDisplayedCameras.take(8) }
        if (allDisplayedCameras.isEmpty() && visibleCameras.isEmpty()) return

        // 1. Nạp đồng bộ tức thì (0ms) từ RAM cache cho toàn bộ camera để thẻ có ảnh ngay khi cuộn tới
        val syncUpdates = HashMap<Int, String?>()
        for (cam in allDisplayedCameras) {
            val camId = cam.id
            if (state.cameraSnapshots[camId].isNullOrEmpty()) {
                val memRaw = monitorRepository.getCachedCameraImageLinkInMemory(camId)
                if (!memRaw.isNullOrBlank()) {
                    val resolved = resolveFullMediaUrl(memRaw)
                    if (resolved.isNotEmpty()) {
                        syncUpdates[camId] = resolved
                    }
                }
            }
        }
        if (syncUpdates.isNotEmpty()) {
            _uiState.update { cur -> cur.copy(cameraSnapshots = cur.cameraSnapshots + syncUpdates) }
        }

        // 2. Chỉ đọc đĩa lần đầu nếu RAM cache của MonitorCacheManager chưa được nạp;
        // các lần cuộn tiếp theo bỏ qua hoàn toàn vòng lặp IO để cuộn mượt 120fps.
        snapshotLookupJob?.cancel()
        snapshotLookupJob = viewModelScope.launch {
            if (!monitorRepository.isSnapshotsLoadedInMemory()) {
                val diskUpdates = HashMap<Int, String?>()
                val currentSnapshots = _uiState.value.cameraSnapshots

                withContext(Dispatchers.IO) {
                    for (cam in allDisplayedCameras) {
                        val camId = cam.id
                        if (currentSnapshots[camId].isNullOrEmpty()) {
                            val cachedRaw = monitorRepository.getCachedCameraImageLink(camId)
                            if (!cachedRaw.isNullOrBlank()) {
                                val resolved = resolveFullMediaUrl(cachedRaw)
                                if (resolved.isNotEmpty()) {
                                    diskUpdates[camId] = resolved
                                }
                            }
                        }
                    }
                }

                if (diskUpdates.isNotEmpty()) {
                    _uiState.update { cur -> cur.copy(cameraSnapshots = cur.cameraSnapshots + diskUpdates) }
                }
            }

            // Nhịp chờ ngắn (60ms) để khi người dùng vuốt nhanh qua hàng loạt camera, các camera chỉ lướt ngang
            // không phát sinh gọi mạng thừa
            delay(60L)
            if (!isMonitorTabActive || _uiState.value.selectedCameras.getOrNull(0) != null) return@launch

            val activeVisible = currentVisibleCameras.ifEmpty { visibleCameras }
            if (!NetworkMonitor.isNetworkAvailable()) {
                // Khi mất mạng: các camera chưa có ảnh cache trong RAM/đĩa thì đánh dấu null ngay để tắt vòng xoay loading
                val offlineNullUpdates = HashMap<Int, String?>()
                val curSnaps = _uiState.value.cameraSnapshots
                for (cam in activeVisible) {
                    if (cam.id != 0 && !curSnaps.containsKey(cam.id)) {
                        offlineNullUpdates[cam.id] = null
                    }
                }
                if (offlineNullUpdates.isNotEmpty()) {
                    _uiState.update { cur -> cur.copy(cameraSnapshots = cur.cameraSnapshots + offlineNullUpdates) }
                }
                return@launch
            }

            val toFetch = withContext(Dispatchers.IO) {
                activeVisible.filter { cam ->
                    val camId = cam.id
                    camId != 0 &&
                        !monitorRepository.isSnapshotCacheFresh(camId) &&
                        cardSnapshotJobs[camId]?.isActive != true
                }
            }

            if (isMonitorTabActive && _uiState.value.selectedCameras.getOrNull(0) == null) {
                for (cam in toFetch) {
                    if (currentVisibleCameraIds.isEmpty() || currentVisibleCameraIds.contains(cam.id)) {
                        fetchCardSnapshot(cam, force = false)
                    }
                }
            }
        }
    }

    /**
     * Tải trước và giải mã ảnh snapshot mới vào MemoryCache/DiskCache của Coil ở nền trước khi đổi URL trên UI,
     * giúp chuyển từ ảnh cache cũ sang ảnh mới mượt tuyệt đối (không nháy trắng, không hiện vòng xoay loading).
     * Nếu coroutine bị hủy (do camera cuộn khuất), [CancellationException] được ném ra ngay để Coil dừng tải.
     */
    private suspend fun preloadCardSnapshotIntoCoil(camId: Int, url: String): Boolean {
        if (url.isEmpty()) return false
        return try {
            val request = ImageRequest.Builder(app)
                .data(MonitorCacheManager.coilDataModel(url))
                .size(SNAPSHOT_CARD_WIDTH_PX, SNAPSHOT_CARD_HEIGHT_PX)
                .precision(Precision.INEXACT)
                .allowHardware(true)
                .allowRgb565(true)
                .memoryCacheKey(MonitorCacheManager.cardMemCacheKey(camId, url))
                .diskCacheKey(MonitorCacheManager.diskCacheKey(camId, url))
                .build()
            Coil.imageLoader(app).execute(request) is SuccessResult
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    private fun fetchCardSnapshot(cam: CameraModel, force: Boolean) {
        val camId = cam.id
        if (camId == 0 || !isMonitorTabActive) return
        if (!force && currentVisibleCameraIds.isNotEmpty() && !currentVisibleCameraIds.contains(camId)) return
        val existingJob = cardSnapshotJobs[camId]
        if (!force && existingJob?.isActive == true) return
        if (force) existingJob?.cancel()

        val job = viewModelScope.launch {
            try {
                snapshotFetchSemaphore.acquire()
                try {
                    if (!isMonitorTabActive) return@launch
                    if (!force && currentVisibleCameraIds.isNotEmpty() && !currentVisibleCameraIds.contains(camId)) {
                        return@launch
                    }

                    var resolvedLink = ""
                    var rawFetchedLink = ""
                    val res = try {
                        monitorRepository.getCameraImageLink(camId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    if (res?.isSuccessful == true) {
                        val rawLink = res.body()?.link?.trim().orEmpty()
                        if (rawLink.isNotEmpty() && rawLink != NO_IMAGE) {
                            rawFetchedLink = rawLink
                            resolvedLink = resolveFullMediaUrl(rawLink)
                        }
                    }

                    // Fallback giống MobileLivePage.vue: lấy thumbnail từ bản ghi VideoList gần nhất nếu CameraImageLink không có
                    if (resolvedLink.isEmpty() && isMonitorTabActive) {
                        if (!force && currentVisibleCameraIds.isNotEmpty() && !currentVisibleCameraIds.contains(camId)) {
                            return@launch
                        }
                        val videoRes = try {
                            monitorRepository.getVideoList(camera = camId, count = 1, from = null, to = null)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            null
                        }
                        if (videoRes?.isSuccessful == true) {
                            val firstVideo = videoRes.body()?.firstOrNull()
                            val rawThumb = firstVideo?.thumbnailLink?.ifBlank { firstVideo.imageLink }?.trim().orEmpty()
                            if (rawThumb.isNotEmpty() && rawThumb != NO_IMAGE) {
                                rawFetchedLink = rawThumb
                                resolvedLink = resolveFullMediaUrl(rawThumb)
                            }
                        }
                    }

                    if (!force && currentVisibleCameraIds.isNotEmpty() && !currentVisibleCameraIds.contains(camId)) {
                        return@launch
                    }

                    val existingDisplayedUrl = _uiState.value.cameraSnapshots[camId]
                    if (resolvedLink.isNotEmpty()) {
                        // Nếu thẻ đang hiển thị sẵn ảnh cache cũ và server trả về link ảnh mới khác link cũ,
                        // nạp sẵn ảnh mới vào RAM của Coil trước khi cập nhật state để đổi ảnh 0ms không nháy
                        if (!existingDisplayedUrl.isNullOrEmpty() && existingDisplayedUrl != resolvedLink) {
                            val loadedOk = withContext(Dispatchers.IO) { preloadCardSnapshotIntoCoil(camId, resolvedLink) }
                            if (!loadedOk && !force) {
                                monitorRepository.markSnapshotCheckedInSession(camId)
                                return@launch
                            }
                        }
                        val effectiveLink = withContext(Dispatchers.IO) {
                            monitorRepository.setCachedCameraImageLink(camId, rawFetchedLink)
                            monitorRepository.getCachedCameraImageLink(camId)
                                ?.let(::resolveFullMediaUrl)
                                ?.takeIf { it.isNotEmpty() }
                                ?: resolvedLink
                        }
                        _uiState.update { cur ->
                            if (cur.cameraSnapshots[camId] == effectiveLink) cur
                            else cur.copy(cameraSnapshots = cur.cameraSnapshots + (camId to effectiveLink))
                        }
                    } else {
                        monitorRepository.markSnapshotCheckedInSession(camId)
                        _uiState.update { cur ->
                            val currentVal = cur.cameraSnapshots[camId]
                            if (currentVal.isNullOrEmpty() || force) {
                                cur.copy(cameraSnapshots = cur.cameraSnapshots + (camId to null))
                            } else {
                                cur
                            }
                        }
                    }
                } finally {
                    snapshotFetchSemaphore.release()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { cur ->
                    if (!cur.cameraSnapshots.containsKey(camId) || force) {
                        cur.copy(cameraSnapshots = cur.cameraSnapshots + (camId to null))
                    } else {
                        cur
                    }
                }
            } finally {
                val thisJob = kotlinx.coroutines.currentCoroutineContext()[Job]
                if (thisJob != null) {
                    cardSnapshotJobs.remove(camId, thisJob)
                } else {
                    cardSnapshotJobs.remove(camId)
                }
            }
        }
        cardSnapshotJobs[camId] = job
    }

    fun onCardSnapshotError(cam: CameraModel) {
        val camId = cam.id
        if (camId == 0) return
        // Khi thiết bị đang mất kết nối mạng, giữ nguyên link snapshot đã cache trên đĩa tránh xóa nhầm
        if (!NetworkMonitor.isNetworkAvailable()) return
        val shouldRetry = retriedCardSnapshotIds.add(camId)
        if (shouldRetry) {
            _uiState.update { cur -> cur.copy(cameraSnapshots = cur.cameraSnapshots - camId) }
        } else {
            _uiState.update { cur -> cur.copy(cameraSnapshots = cur.cameraSnapshots + (camId to null)) }
        }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                monitorRepository.removeCachedCameraImageLink(camId)
            }
            if (shouldRetry) {
                fetchCardSnapshot(cam, force = true)
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Load cây camera
    // ---------------------------------------------------------------------------------------------

    private suspend fun buildIndex(
        vmsList: List<VMSServiceModel>,
        groupList: List<CameraGroupModel>,
        cameraList: List<CameraModel>,
        cameraInGroups: List<CameraInGroupModel>
    ): CameraTreeIndex = withContext(Dispatchers.Default) {
        CameraTreeIndex(buildTree(vmsList, groupList, cameraList, cameraInGroups))
    }

    private fun applyTree(index: CameraTreeIndex) {
        treeIndex = index
        val savedFavorites = monitorRepository.getFavoriteCameraIds()
        val offlineIds = computeOfflineCameraIds(index.allCameras, latestCameraStatusMap)
        _uiState.update { state ->
            // Mặc định mở rộng các VMS ở lần đầu (chưa có trạng thái lưu)
            val expanded = if (state.expandedNodes.isEmpty() && index.tree.isNotEmpty()) {
                index.tree.map { it.key }.toSet()
            } else {
                state.expandedNodes
            }
            state.copy(
                isLoading = false,
                error = null,
                expandedNodes = expanded,
                favoriteCameraIds = savedFavorites,
                offlineCameraIds = offlineIds
            ).withDerivedData(index)
        }
        // Không tự động chọn camera phát live khi mới vào màn hình: chỉ hiển thị lưới snapshot camera,
        // người dùng chạm vào camera nào mới mở màn hình xem trực tiếp của camera đó.
        loadVisibleCameraSnapshots()
    }

    private fun loadData() {
        loadDataJob?.cancel()
        loadDataJob = viewModelScope.launch {
            if (treeIndex.tree.isEmpty()) {
                val cachedData = monitorRepository.getMonitorDataInMemory()
                    ?.takeIf { it.vmsList.isNotEmpty() || it.cameraList.isNotEmpty() }
                    ?: monitorRepository.getMonitorData()
                if (cachedData != null && (cachedData.vmsList.isNotEmpty() || cachedData.cameraList.isNotEmpty())) {
                    rawVmsList = cachedData.vmsList
                    rawGroupList = cachedData.groupList
                    rawCameraList = cachedData.cameraList
                    rawCameraInGroups = cachedData.cameraInGroups
                    if (cachedData.aiServices.isNotEmpty()) aiServices = cachedData.aiServices
                    applyTree(
                        buildIndex(cachedData.vmsList, cachedData.groupList, cachedData.cameraList, cachedData.cameraInGroups)
                    )
                } else {
                    _uiState.update { it.copy(isLoading = true, error = null) }
                }
            }

            try {
                // Gọi song song cả 5 API cây camera & AI Services để giảm thời gian tải xuống 1 RTT duy nhất
                coroutineScope {
                    val vmsDeferred = async { safeApiCall { monitorRepository.getVMSServiceList() } }
                    val groupDeferred = async { safeApiCall { monitorRepository.getCameraGroupList() } }
                    val cameraDeferred = async { safeApiCall { monitorRepository.getCameraList() } }
                    val cameraInGroupDeferred = async { safeApiCall { monitorRepository.getCameraInGroupList() } }
                    val aiServiceDeferred = async { safeApiCall { monitorRepository.getAIServiceList() } }

                    val vmsResult = vmsDeferred.await()
                    val groupResult = groupDeferred.await()
                    val cameraResult = cameraDeferred.await()
                    val cameraInGroupResult = cameraInGroupDeferred.await()
                    val aiServiceResult = aiServiceDeferred.await()

                    val vmsResponse = vmsResult.getOrNull()
                    val groupResponse = groupResult.getOrNull()
                    val cameraResponse = cameraResult.getOrNull()
                    val cameraInGroupResponse = cameraInGroupResult.getOrNull()
                    val aiServiceResponse = aiServiceResult.getOrNull()

                    if (vmsResponse?.isSuccessful == true &&
                        groupResponse?.isSuccessful == true &&
                        cameraResponse?.isSuccessful == true &&
                        cameraInGroupResponse?.isSuccessful == true
                    ) {
                        val vmsList = vmsResponse.body() ?: emptyList()
                        val groupList = groupResponse.body() ?: emptyList()
                        val cameraList = cameraResponse.body() ?: emptyList()
                        val cameraInGroups = cameraInGroupResponse.body() ?: emptyList()
                        rawVmsList = vmsList
                        rawGroupList = groupList
                        rawCameraList = cameraList
                        rawCameraInGroups = cameraInGroups
                        if (aiServiceResponse?.isSuccessful == true) {
                            aiServices = aiServiceResponse.body() ?: emptyList()
                        }

                        applyTree(buildIndex(vmsList, groupList, cameraList, cameraInGroups))

                        monitorRepository.saveMonitorData(
                            CachedMonitorData(
                                vmsList = vmsList,
                                groupList = groupList,
                                cameraList = cameraList,
                                cameraInGroups = cameraInGroups,
                                aiServices = aiServices,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    } else {
                        if (UserSession.accessToken.isEmpty()) return@coroutineScope
                        val firstFailure = cameraResult.exceptionOrNull()
                            ?: vmsResult.exceptionOrNull()
                            ?: groupResult.exceptionOrNull()
                            ?: cameraInGroupResult.exceptionOrNull()
                        val errMsg = (firstFailure ?: Throwable())
                            .toUserFriendlyMessage()
                            .takeIf { it.isNotEmpty() }
                        // Giữ nguyên dữ liệu cây camera cache trên màn hình (nếu có) nhưng vẫn báo lỗi backend cho người dùng
                        _uiState.update { it.copy(isLoading = false, error = errMsg) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (UserSession.accessToken.isEmpty()) return@launch
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = e.toUserFriendlyMessage().takeIf { msg -> msg.isNotEmpty() }
                    )
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Live stage (1x1 / 2x2)
    // ---------------------------------------------------------------------------------------------

    /**
     * Xử lý chọn camera trên màn hình Trực tiếp:
     * - Chế độ 1x1:
     *   + Nếu camera đang phát ở ô 0 -> nháy viền (`triggerBlink(0)`).
     *   + Nếu bấm vào camera khác -> phát ngay camera mới vào ô 0 (`addCamera(camera, 0)`).
     * - Chế độ 2x2:
     *   + Nếu camera đã có trong 1 trong 4 ô -> chuyển `activeSlotIndex` tới ô đó và nháy viền (`triggerBlink(existingIndex)`).
     *   + Nếu cả 4 ô đều đã có camera đang phát -> báo lưới đã đầy, không ghi đè.
     *   + Nếu còn ô trống -> ưu tiên đặt vào `activeSlotIndex` nếu trống, hoặc ô trống đầu tiên, sau đó chuyển `activeSlotIndex` sang ô trống tiếp theo.
     */
    /**
     * Mở màn hình xem trực tiếp 1x1 cho [camera] được chọn từ danh sách lưới.
     */
    fun openLiveCamera(camera: CameraModel) {
        cancelPlaybackRecording(silent = true, reason = PlaybackRecordingCancelReason.CONTEXT_SWITCH)
        cancelAllCardSnapshotFetches()
        cancelCameraDetailSubJobs()
        playbackLoadedForCameraId = null
        eventsLoadedForCameraId = null
        lastCameraEventRawId = null
        lastCameraEventRawIdByType = emptyMap()
        exhaustedCameraEventTypes = emptySet()
        effectiveCameraUnfilteredTypes = emptyList()
        val todayStartMs = startOfDayMillis(System.currentTimeMillis())
        val cachedDay = getPlaybackTimelineDayCache(camera.id, todayStartMs)
        val resolvedInitialChan = cachedDay?.clips?.lastOrNull()?.channel ?: PlaybackTimelineEngine.CHANNEL_MAIN
        val cachedPlayback = getPlaybackSessionCache(camera.id, TimeFilter.TODAY, resolvedInitialChan)
        if (cachedPlayback != null) {
            playbackCurrentSearchDayMs = cachedPlayback.nextSearchDayMs
            playbackMinSearchDayMs = cachedPlayback.minSearchDayMs
            playbackRangeMinMs = cachedPlayback.rangeMinMs
            playbackRangeMaxMs = cachedPlayback.rangeMaxMs
        }
        activePlaybackVideo = null
        activePlaybackPlaying = false
        activePlaybackInitialSeekMs = 0L
        livePlaybackCursorMs = cachedDay?.clips?.lastOrNull()?.startMs ?: System.currentTimeMillis()
        _uiState.update {
            it.copy(
                gridSize = 1,
                activeSlotIndex = 0,
                cameraDetailTab = CameraDetailTab.LIVE,
                cameraStageMode = CameraDetailTab.LIVE,
                defaultPlaybackChannel = PlaybackTimelineEngine.CHANNEL_MAIN,
                playbackChannel = resolvedInitialChan,
                playbackTimeFilter = TimeFilter.TODAY,
                playbackDayGroups = cachedPlayback?.dayGroups ?: emptyList(),
                isLoadingPlaybacks = false,
                isLoadingMorePlaybackDays = false,
                hasMorePlaybackDays = cachedPlayback?.hasMoreDays ?: false,
                selectedPlaybackVideo = null,
                isPlaybackPlaying = false,
                playbackSelectedDateMs = todayStartMs,
                playbackTimelineClips = cachedDay?.clips ?: emptyList(),
                playbackTimelineSegments = cachedDay?.segments ?: emptyList(),
                playbackHourBuckets = cachedDay?.hourBuckets ?: emptyList(),
                playbackDayHasOlderClips = cachedDay?.hasOlderClips ?: false,
                isLoadingOlderClipsInDay = false,
                playbackInitialSeekMs = 0L,
                playbackSeekRequest = null,
                playbackSpeed = 1f,
                isPlaybackMuted = false,
                cameraEvents = emptyList(),
                isLoadingCameraEvents = false,
                isRefreshingCameraEvents = false,
                isPaginatingCameraEvents = false,
                hasMoreCameraEvents = false,
                cameraEventTimeFilter = TimeFilter.TODAY,
                cameraEventAiType = null
            )
        }
        addCamera(camera, 0, startPolling = true)
        // Pre-warm danh sách playback & sự kiện ngầm sau khi hiệu ứng trượt mở Live hoàn tất (~350ms)
        // để khi người dùng vuốt ngang sang tab "Xem lại" hoặc "Sự kiện", dữ liệu hiển thị tức thì 0ms.
        if (UserPermissionManager.canAccessPlayback()) {
            playbackPrewarmJob = viewModelScope.launch {
                delay(350L)
                val activeCam = _uiState.value.selectedCameras.getOrNull(0)?.camera
                if (activeCam?.id == camera.id &&
                    playbackLoadedForCameraId != camera.id &&
                    playbackFetchJob?.isActive != true
                ) {
                    fetchCameraPlaybacks(isBackgroundPrewarm = true)
                }
            }
        }
        if (UserPermissionManager.canAccessEvents()) {
            cameraEventPrewarmJob = viewModelScope.launch {
                delay(480L)
                val activeCam = _uiState.value.selectedCameras.getOrNull(0)?.camera
                if (activeCam?.id == camera.id &&
                    eventsLoadedForCameraId != camera.id &&
                    cameraEventFetchJob?.isActive != true
                ) {
                    fetchCameraEvents(isUserRefresh = false, isBackgroundPrewarm = true)
                }
            }
        }
    }

    private fun cancelCameraDetailSubJobs() {
        playbackPrewarmJob?.cancel()
        playbackPrewarmJob = null
        playbackFetchJob?.cancel()
        playbackFetchJob = null
        playbackLoadMoreDaysJob?.cancel()
        playbackLoadMoreDaysJob = null
        playbackOlderInDayJob?.cancel()
        playbackOlderInDayJob = null
        pendingOlderSeekTargetMs = null
        playbackThumbPrefetchJob?.cancel()
        playbackThumbPrefetchJob = null
        for (job in playbackDayJobs.values) job.cancel()
        playbackDayJobs.clear()
        cameraEventPrewarmJob?.cancel()
        cameraEventPrewarmJob = null
        cameraEventFetchJob?.cancel()
        cameraEventFetchJob = null
        cameraEventPaginateJob?.cancel()
        cameraEventPaginateJob = null
    }

    /**
     * Chuyển đổi giữa 3 tính năng trong menu bottom của camera đang chọn:
     * - [CameraDetailTab.LIVE]: Trực tiếp
     * - [CameraDetailTab.PLAYBACK]: Xem lại (chỉ lấy danh sách file ghi hình từ VMS API, không gọi NVR)
     * - [CameraDetailTab.EVENTS]: Sự kiện (gọi API sự kiện theo UUID của camera đang chọn)
     */
    fun selectCameraDetailTab(tab: CameraDetailTab) {
        val currentSlot = _uiState.value.selectedCameras.getOrNull(0) ?: return
        val currentCam = currentSlot.camera
        if (tab == CameraDetailTab.PLAYBACK && !UserPermissionManager.canAccessPlayback()) return
        if (tab == CameraDetailTab.EVENTS && !UserPermissionManager.canAccessEvents()) return
        if (_uiState.value.cameraDetailTab == tab) return

        val prevStageMode = _uiState.value.cameraStageMode
        val nextStageMode = when (tab) {
            CameraDetailTab.LIVE -> CameraDetailTab.LIVE
            CameraDetailTab.PLAYBACK -> CameraDetailTab.PLAYBACK
            CameraDetailTab.EVENTS -> prevStageMode
        }

        if (nextStageMode != CameraDetailTab.PLAYBACK && _uiState.value.isPlaybackRecording) {
            cancelPlaybackRecording(silent = false, reason = PlaybackRecordingCancelReason.CONTEXT_SWITCH)
        }

        if (nextStageMode != CameraDetailTab.LIVE && prevStageMode == CameraDetailTab.LIVE) {
            // Dừng vòng poll LiveStream khi chuyển khung trình phát từ Trực tiếp sang Xem lại,
            // đồng thời cập nhật lại snapshot mới nhất vừa chụp từ luồng Live làm ảnh nền chờ Playback.
            cancelStreamJob(0)
            updateSlot(0, currentCam.id) {
                it.copy(streamUrl = "", retryCount = 0, hasFallbackTried = false)
            }
            refreshSlotSnapshotFromCache(0, currentCam)
        }

        var resolvedVideo: VideoModel? = null
        var resolvedPlaying = false
        var resolvedCursorMs = livePlaybackCursorMs
        _uiState.update { state ->
            val latestTimelineClip = state.playbackTimelineClips.lastOrNull()
            val firstAvailableVideo = latestTimelineClip?.video
                ?: state.playbackDayGroups.firstOrNull { it.videos.isNotEmpty() }?.videos?.firstOrNull()
            val nextVideo = if (nextStageMode == CameraDetailTab.PLAYBACK) {
                state.selectedPlaybackVideo ?: firstAvailableVideo
            } else {
                null
            }
            val nextPlaying = when {
                nextStageMode != CameraDetailTab.PLAYBACK || nextVideo == null -> false
                prevStageMode == CameraDetailTab.PLAYBACK && state.selectedPlaybackVideo != null -> state.isPlaybackPlaying
                else -> true
            }
            resolvedVideo = nextVideo
            resolvedPlaying = nextPlaying
            if (nextStageMode == CameraDetailTab.PLAYBACK && state.selectedPlaybackVideo == null && latestTimelineClip != null) {
                resolvedCursorMs = latestTimelineClip.startMs
            }
            state.copy(
                cameraDetailTab = tab,
                cameraStageMode = nextStageMode,
                playbackChannel = nextVideo?.let(PlaybackTimelineEngine::inferClipChannel) ?: state.playbackChannel,
                selectedPlaybackVideo = nextVideo,
                isPlaybackPlaying = nextPlaying
            )
        }
        activePlaybackVideo = resolvedVideo
        activePlaybackPlaying = resolvedPlaying
        if (nextStageMode == CameraDetailTab.PLAYBACK && resolvedCursorMs > 0L) {
            livePlaybackCursorMs = resolvedCursorMs
        }

        when (tab) {
            CameraDetailTab.LIVE -> {
                if (prevStageMode != CameraDetailTab.LIVE || currentSlot.streamUrl.isEmpty()) {
                    reloadLiveCamera()
                }
            }
            CameraDetailTab.PLAYBACK -> {
                if (playbackLoadedForCameraId != currentCam.id) {
                    fetchCameraPlaybacks()
                }
            }
            CameraDetailTab.EVENTS -> {
                if (eventsLoadedForCameraId != currentCam.id) {
                    fetchCameraEvents(isUserRefresh = false)
                }
            }
        }
    }

    /**
     * Tải lại luồng trực tiếp của camera đang mở trên màn hình Live 1x1.
     */
    fun reloadLiveCamera() {
        val current = _uiState.value.selectedCameras.getOrNull(0) ?: return
        updateSlot(0, current.camera.id) {
            it.copy(streamUrl = "", retryCount = 0, hasFallbackTried = false)
        }
        if (current.fallbackImageUrl.isEmpty()) {
            ensureCameraSnapshotUrl(current.camera, 0, force = false)
        }
        startLiveStreamPolling(
            camera = current.camera,
            slotIndex = 0,
            channel = current.channel,
            isFallback = false
        )
    }

    /**
     * Đóng màn hình xem trực tiếp 1x1, dừng luồng live và quay lại danh sách lưới camera.
     */
    fun closeLiveCamera() {
        cancelPlaybackRecording(silent = true, reason = PlaybackRecordingCancelReason.CONTEXT_SWITCH)
        cancelCameraDetailSubJobs()
        playbackLoadedForCameraId = null
        eventsLoadedForCameraId = null
        activePlaybackVideo = null
        activePlaybackPlaying = false
        activePlaybackInitialSeekMs = 0L
        livePlaybackCursorMs = 0L
        removeCamera(0)
    }

    /**
     * Đổi luồng phát trực tiếp giữa kênh phụ (SD - `channel = 1`) và kênh chính (HD - `channel = 0`).
     */
    fun switchLiveChannel(channel: Int) {
        val current = _uiState.value.selectedCameras.getOrNull(0) ?: return
        val normalizedChannel = if (channel == 0) 0 else 1
        if (current.channel == normalizedChannel && !current.streamUrl.startsWith("error://")) return
        updateSlot(0, current.camera.id) {
            it.copy(
                streamUrl = "",
                channel = normalizedChannel,
                hasFallbackTried = true,
                retryCount = 0
            )
        }
        startLiveStreamPolling(
            camera = current.camera,
            slotIndex = 0,
            channel = normalizedChannel,
            isFallback = true
        )
    }

    fun getCameraLocationLabel(camera: CameraModel): String =
        treeIndex.locationLabel(camera.id)

    fun selectCameraFromTree(
        camera: CameraModel,
        onGridFull: (() -> Unit)? = null
    ) {
        openLiveCamera(camera)
    }

    fun addCamera(camera: CameraModel, slotIndex: Int, startPolling: Boolean = true) {
        if (slotIndex !in 0 until SLOT_COUNT) return

        val existing = _uiState.value.selectedCameras.getOrNull(slotIndex)
        if (existing?.camera?.id == camera.id && existing.streamUrl.startsWith("ws")) return

        val initialChannel = preferredChannel(camera)
        // Lấy ngay ảnh snapshot đang hiển thị trên thẻ hoặc đã cache trong RAM (0ms) để khung phát live có ảnh nền ngay từ frame đầu tiên
        val initialFallback = _uiState.value.cameraSnapshots[camera.id]
            ?.takeIf { it.isNotEmpty() }
            ?: monitorRepository.getCachedCameraImageLinkInMemory(camera.id)
                ?.let(::resolveFullMediaUrl)
                .orEmpty()
        var updatedCameras: List<SelectedCamera?> = emptyList()
        _uiState.update { state ->
            val cameras = state.selectedCameras.toPaddedMutableList()
            cameras[slotIndex] = SelectedCamera(
                camera = camera,
                streamUrl = "",
                fallbackImageUrl = initialFallback,
                channel = initialChannel
            )
            updatedCameras = cameras
            state.copy(selectedCameras = cameras)
        }
        saveSelectedCamerasToPrefs(updatedCameras)

        if (initialFallback.isEmpty()) {
            // Fallback đọc đĩa trên IO nếu RAM cache chưa nạp xong
            viewModelScope.launch {
                val cachedSnap = readCachedSnapshot(camera).orEmpty()
                if (cachedSnap.isNotEmpty()) {
                    updateSlot(slotIndex, camera.id) {
                        if (it.fallbackImageUrl.isEmpty()) it.copy(fallbackImageUrl = cachedSnap) else it
                    }
                }
            }
        }

        if (startPolling && isMonitorTabActive) {
            // Nếu thẻ đã có sẵn snapshot hiển thị, giữ nguyên snapshot đó làm ảnh nền trong lúc kết nối luồng Live
            // để tránh đổi sang ảnh khác giữa chừng. Chỉ gọi mạng tải snapshot nếu chưa có ảnh nền.
            if (initialFallback.isEmpty()) {
                ensureCameraSnapshotUrl(camera, slotIndex, force = false)
            }
            startLiveStreamPolling(camera, slotIndex, channel = initialChannel, isFallback = false)
        }
    }

    private fun ensureCameraSnapshotUrl(camera: CameraModel, slotIndex: Int, force: Boolean) {
        if (slotIndex !in 0 until SLOT_COUNT) return
        slotSnapshotJobs[slotIndex]?.cancel()
        slotSnapshotJobs[slotIndex] = viewModelScope.launch {
            ensureCameraSnapshotUrlInternal(camera, slotIndex, force)
        }
    }

    private suspend fun ensureCameraSnapshotUrlInternal(camera: CameraModel, slotIndex: Int, force: Boolean) {
        if (!force) {
            val currentSlot = _uiState.value.selectedCameras.getOrNull(slotIndex)
            if (currentSlot?.camera?.id == camera.id && currentSlot.fallbackImageUrl.isNotEmpty()) {
                val hasFreshCache = withContext(Dispatchers.IO) {
                    monitorRepository.isSnapshotCacheFresh(camera.id) &&
                        !monitorRepository.getCachedCameraImageLink(camera.id).isNullOrBlank()
                }
                if (hasFreshCache) return
            }
        }

        try {
            var rawLink = ""
            val response = safeApiCall { monitorRepository.getCameraImageLink(camera.id) }.getOrNull()
            if (response?.isSuccessful == true) {
                val fetched = response.body()?.link?.trim().orEmpty()
                if (fetched.isNotEmpty() && fetched != NO_IMAGE) {
                    rawLink = fetched
                }
            }
            if (rawLink.isEmpty()) {
                val videoRes = safeApiCall {
                    monitorRepository.getVideoList(camera = camera.id, count = 1, from = null, to = null)
                }.getOrNull()
                if (videoRes?.isSuccessful == true) {
                    val firstVideo = videoRes.body()?.firstOrNull()
                    val rawThumb = firstVideo?.thumbnailLink?.ifBlank { firstVideo.imageLink }?.trim().orEmpty()
                    if (rawThumb.isNotEmpty() && rawThumb != NO_IMAGE) {
                        rawLink = rawThumb
                    }
                }
            }

            if (rawLink.isNotEmpty() && rawLink != NO_IMAGE) {
                val finalSnap = withContext(Dispatchers.IO) {
                    monitorRepository.setCachedCameraImageLink(camera.id, rawLink)
                    val latestCached = monitorRepository.getCachedCameraImageLink(camera.id)
                    if (latestCached != null && latestCached.startsWith("file://")) latestCached else resolveFullMediaUrl(rawLink)
                }
                updateSlot(slotIndex, camera.id) { slot ->
                    if (force || slot.fallbackImageUrl.isEmpty()) {
                        slot.copy(fallbackImageUrl = finalSnap)
                    } else {
                        slot
                    }
                }
            } else if (force) {
                clearSlotSnapshotUrl(camera.id, slotIndex)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (force) clearSlotSnapshotUrl(camera.id, slotIndex)
        }
    }

    private fun clearSlotSnapshotUrl(cameraId: Int, slotIndex: Int) {
        updateSlot(slotIndex, cameraId) { it.copy(fallbackImageUrl = "", snapshotRetried = true) }
    }

    /** Cập nhật ảnh nền của ô theo cache mới nhất (vd. frame vừa chụp từ luồng live). */
    private fun refreshSlotSnapshotFromCache(slotIndex: Int, camera: CameraModel) {
        viewModelScope.launch {
            val latest = readCachedSnapshot(camera) ?: return@launch
            updateSlot(slotIndex, camera.id) { it.copy(fallbackImageUrl = latest) }
        }
    }

    /**
     * Đồng bộ `onSnapshotError()` trong `LiveVideoView.vue` (lines 540-559):
     * Khi ảnh snapshot cache bị lỗi hoặc hết hạn, xoá khỏi cache và gọi lại `CameraImageLink/{id}` với `force = true` 1 lần.
     */
    fun onSnapshotLoadError(slotIndex: Int) {
        if (slotIndex !in 0 until SLOT_COUNT) return
        if (!NetworkMonitor.isNetworkAvailable()) return
        val current = _uiState.value.selectedCameras.getOrNull(slotIndex) ?: return
        val camera = current.camera
        val shouldRetry = !current.snapshotRetried
        if (shouldRetry) {
            updateSlot(slotIndex, camera.id) { it.copy(snapshotRetried = true) }
        } else {
            clearSlotSnapshotUrl(camera.id, slotIndex)
        }
        slotSnapshotJobs[slotIndex]?.cancel()
        slotSnapshotJobs[slotIndex] = viewModelScope.launch {
            withContext(Dispatchers.IO) {
                monitorRepository.removeCachedCameraImageLink(camera.id)
            }
            if (shouldRetry) {
                ensureCameraSnapshotUrlInternal(camera, slotIndex, force = true)
            }
        }
    }

    fun refreshActiveStreams() {
        val state = _uiState.value
        if (state.cameraStageMode != CameraDetailTab.LIVE) return
        val active = (0 until state.gridSize).mapNotNull { idx ->
            state.selectedCameras.getOrNull(idx)?.let { idx to it }
        }
        if (active.isEmpty()) return

        _uiState.update { cur ->
            val cameras = cur.selectedCameras.toPaddedMutableList()
            for ((idx, selected) in active) {
                val slotCam = cameras[idx]
                if (slotCam != null && slotCam.camera.id == selected.camera.id) {
                    cameras[idx] = slotCam.copy(streamUrl = "", retryCount = 0, hasFallbackTried = false)
                }
            }
            cur.copy(selectedCameras = cameras)
        }

        for ((idx, selected) in active) {
            refreshSlotSnapshotFromCache(idx, selected.camera)
            ensureCameraSnapshotUrl(selected.camera, idx, force = false)
            startLiveStreamPolling(selected.camera, idx, channel = selected.channel, isFallback = false)
        }
    }

    /**
     * Đồng bộ cơ chế polling `check()` + `loadLiveStream()` + `fallbackStream()` của `LiveVideoView.vue` (lines 861-1023):
     * - Gọi `POST /VMS/api/LiveStream` mỗi 2000ms (tối đa 10 lần trên mobile) cho đến khi cả `link` và `videoCodec` đều có dữ liệu.
     * - Nếu hết 10 lần mà chưa có codec và camera có luồng phụ (`sub`), tự động chuyển đổi kênh (`sub <-> main`) để thử tiếp.
     * - Không poll khi tab Trực tiếp không hiển thị / app ở nền (job bị huỷ trong [setMonitorTabActive]).
     */
    private fun startLiveStreamPolling(
        camera: CameraModel,
        slotIndex: Int,
        channel: Int,
        isFallback: Boolean = false
    ) {
        if (slotIndex !in 0 until SLOT_COUNT) return
        streamJobs[slotIndex]?.cancel()
        if (!isMonitorTabActive) return

        streamJobs[slotIndex] = viewModelScope.launch {
            for (attempt in 1..LIVE_POLL_MAX_ATTEMPTS) {
                val activeCam = _uiState.value.selectedCameras.getOrNull(slotIndex)
                if (activeCam == null || activeCam.camera.id != camera.id) return@launch

                try {
                    val response = monitorRepository.createLiveStream(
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
                        val liveStreamModel = response.body()
                        val rawLink = liveStreamModel?.link?.trim().orEmpty()
                        val videoCodec = liveStreamModel?.videoCodec?.trim().orEmpty()

                        if (rawLink.isNotEmpty() && videoCodec.isNotEmpty()) {
                            val wsUrl = resolveWebSocketUrl(rawLink)
                            updateSlot(slotIndex, camera.id) {
                                it.copy(
                                    streamUrl = wsUrl,
                                    channel = channel,
                                    hasFallbackTried = isFallback
                                )
                            }
                            _uiState.update { it.copy(error = null) }
                            return@launch
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Tiếp tục chờ tới lượt poll tiếp theo
                }

                if (attempt < LIVE_POLL_MAX_ATTEMPTS) delay(LIVE_POLL_INTERVAL_MS)
            }

            // Đã thử hết số lần poll cho channel hiện tại mà chưa nhận được link + videoCodec
            val currentSelection = _uiState.value.selectedCameras.getOrNull(slotIndex) ?: return@launch
            if (currentSelection.camera.id != camera.id) return@launch

            if (!isFallback && camera.sub.isNotBlank()) {
                val fallbackChannel = if (channel == 1) 0 else 1
                updateSlot(slotIndex, camera.id) {
                    it.copy(streamUrl = "", channel = fallbackChannel, hasFallbackTried = true, retryCount = 0)
                }
                startLiveStreamPolling(camera, slotIndex, channel = fallbackChannel, isFallback = true)
            } else {
                updateSlot(slotIndex, camera.id) { it.copy(streamUrl = "error://no-video", retryCount = 6) }
            }
        }
    }

    fun resetRetryCount(slotIndex: Int) {
        val current = _uiState.value.selectedCameras.getOrNull(slotIndex) ?: return
        updateSlot(slotIndex, current.camera.id) { it.copy(retryCount = 0) }
        refreshSlotSnapshotFromCache(slotIndex, current.camera)
    }

    fun removeCamera(slotIndex: Int) {
        if (slotIndex !in 0 until SLOT_COUNT) return
        cancelStreamJob(slotIndex)
        cancelSlotSnapshotJob(slotIndex)
        var updatedCameras: List<SelectedCamera?> = emptyList()
        _uiState.update { state ->
            val cameras = state.selectedCameras.toPaddedMutableList()
            cameras[slotIndex] = null
            updatedCameras = cameras
            state.copy(selectedCameras = cameras, activeSlotIndex = slotIndex)
        }
        saveSelectedCamerasToPrefs(updatedCameras)
    }

    fun retryCameraStream(slotIndex: Int) {
        if (slotIndex !in 0 until SLOT_COUNT) return
        val currentSelection = _uiState.value.selectedCameras.getOrNull(slotIndex) ?: return
        val cameraId = currentSelection.camera.id

        // Nếu luồng hiện tại lỗi sau vài lần thử và chưa fallback kênh (sub <-> main), chuyển sang kênh còn lại giống playerError() trong LiveVideoView.vue
        if (currentSelection.retryCount >= 2 && !currentSelection.hasFallbackTried && currentSelection.camera.sub.isNotBlank()) {
            val nextChannel = if (currentSelection.channel == 1) 0 else 1
            updateSlot(slotIndex, cameraId) {
                it.copy(streamUrl = "", channel = nextChannel, hasFallbackTried = true, retryCount = 0)
            }
            startLiveStreamPolling(currentSelection.camera, slotIndex, channel = nextChannel, isFallback = true)
            return
        }

        if (currentSelection.retryCount >= 5) {
            if (currentSelection.retryCount == 5) {
                updateSlot(slotIndex, cameraId) { it.copy(retryCount = 6, streamUrl = "error://failed") }
            }
            return
        }

        val nextRetry = currentSelection.retryCount + 1
        updateSlot(slotIndex, cameraId) { it.copy(streamUrl = "", retryCount = nextRetry) }

        streamJobs[slotIndex]?.cancel()
        if (!isMonitorTabActive) return
        streamJobs[slotIndex] = viewModelScope.launch {
            // Exponential backoff: 1s, 2s, 4s, 8s (tối đa 8s)
            delay((1000L shl (nextRetry - 1)).coerceAtMost(RETRY_MAX_DELAY_MS))
            startLiveStreamPolling(
                camera = currentSelection.camera,
                slotIndex = slotIndex,
                channel = currentSelection.channel,
                isFallback = currentSelection.hasFallbackTried
            )
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    // ---------------------------------------------------------------------------------------------
    // Xem lại (VMS VideoList API - tuyệt đối không gọi NVR)
    // ---------------------------------------------------------------------------------------------

    private val dateKeyFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    }
    private val dayDisplayFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    }
    private val timeOnlyFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    }
    private val dateTimeFormatterThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm:ss dd/MM/yyyy", Locale.getDefault())
    }

    private fun resolveMonitorTimeRangeMillis(
        filter: TimeFilter,
        customStartMs: Long,
        customEndMs: Long,
        customRangeFromMs: Long,
        customRangeToMs: Long
    ): Pair<Long, Long> = when (filter) {
        TimeFilter.CUSTOM_DATE -> {
            val start = customStartMs.takeIf { it > 0L } ?: TimeFilter.customDateStartMs
            val end = customEndMs.takeIf { it > 0L } ?: TimeFilter.customDateEndMs
            start to end
        }
        TimeFilter.CUSTOM_RANGE -> {
            val from = customRangeFromMs.takeIf { it > 0L } ?: TimeFilter.customRangeFromMs
            val to = customRangeToMs.takeIf { it > 0L } ?: TimeFilter.customRangeToMs
            if (from <= to) from to to else to to from
        }
        else -> TimeFilter.resolveTimeRangeMillis(filter)
    }

    private fun playbackCustomToken(
        filter: TimeFilter,
        customStartMs: Long,
        customEndMs: Long,
        customRangeFromMs: Long,
        customRangeToMs: Long
    ): String = when (filter) {
        TimeFilter.CUSTOM_DATE -> "${customStartMs}_${customEndMs}"
        TimeFilter.CUSTOM_RANGE -> "${customRangeFromMs}_${customRangeToMs}"
        else -> ""
    }

    private fun playbackCacheKey(
        cameraId: Int,
        filter: TimeFilter,
        channel: String,
        customStartMs: Long = 0L,
        customEndMs: Long = 0L,
        customRangeFromMs: Long = 0L,
        customRangeToMs: Long = 0L
    ): String {
        val todayDateKey = formatDateKey(System.currentTimeMillis())
        val customToken = playbackCustomToken(
            filter = filter,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )
        return if (customToken.isEmpty()) {
            "${cameraId}_${filter.name}_${todayDateKey}_$channel"
        } else {
            "${cameraId}_${filter.name}_${customToken}_${todayDateKey}_$channel"
        }
    }

    private fun getPlaybackSessionCache(
        cameraId: Int,
        filter: TimeFilter,
        channel: String,
        customStartMs: Long = 0L,
        customEndMs: Long = 0L,
        customRangeFromMs: Long = 0L,
        customRangeToMs: Long = 0L
    ): PlaybackSessionCacheEntry? {
        val key = playbackCacheKey(
            cameraId = cameraId,
            filter = filter,
            channel = channel,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )
        val entry = playbackSessionCache.get(key) ?: return null
        if (System.currentTimeMillis() - entry.updatedAt > PLAYBACK_SESSION_CACHE_TTL_MS) {
            playbackSessionCache.remove(key)
            return null
        }
        return entry
    }

    private fun putPlaybackSessionCache(
        cameraId: Int,
        filter: TimeFilter,
        channel: String,
        customStartMs: Long,
        customEndMs: Long,
        customRangeFromMs: Long,
        customRangeToMs: Long,
        dayGroups: List<PlaybackDayGroup>,
        hasMoreDays: Boolean
    ) {
        if (cameraId <= 0) return
        val key = playbackCacheKey(
            cameraId = cameraId,
            filter = filter,
            channel = channel,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )
        playbackSessionCache.put(
            key,
            PlaybackSessionCacheEntry(
                dayGroups = dayGroups,
                hasMoreDays = hasMoreDays,
                nextSearchDayMs = playbackCurrentSearchDayMs,
                minSearchDayMs = playbackMinSearchDayMs,
                rangeMinMs = playbackRangeMinMs,
                rangeMaxMs = playbackRangeMaxMs,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private fun resolveDayLabels(dateKey: String, dayStartMs: Long): Pair<String, String> {
        val targetCal = Calendar.getInstance().apply { timeInMillis = dayStartMs }
        val todayCal = Calendar.getInstance()
        if (targetCal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR)
        ) {
            return "Hôm nay" to "Today"
        }
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (targetCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)
        ) {
            return "Hôm qua" to "Yesterday"
        }
        val formatted = dayDisplayFormatterThreadLocal.get()?.format(Date(dayStartMs)) ?: dateKey
        return formatted to formatted
    }

    private fun normalizeVideoModel(v: VideoModel, streamChannel: String? = null): VideoModel {
        val millis = if (v.epochMillis > 0L) v.epochMillis else (parseVideoQueryTime(v.time) ?: 0L)
        val dispTime = if (millis > 0L) {
            timeOnlyFormatterThreadLocal.get()?.format(Date(millis)).orEmpty()
        } else {
            v.time
        }
        val dispDateTime = if (millis > 0L) {
            dateTimeFormatterThreadLocal.get()?.format(Date(millis)).orEmpty()
        } else {
            v.time
        }
        val resolvedLink = resolveFullMediaUrl(v.videoLink)
        val resolvedChannel = streamChannel
            ?: v.streamChannel?.takeIf { it == PlaybackTimelineEngine.CHANNEL_MAIN || it == PlaybackTimelineEngine.CHANNEL_SUB }
            ?: PlaybackTimelineEngine.inferClipChannel(v.copy(videoLink = resolvedLink))
        return v.copy(
            videoLink = resolvedLink,
            thumbnailLink = resolveFullMediaUrl(v.thumbnailLink),
            imageLink = resolveFullMediaUrl(v.imageLink),
            sourceType = "vms",
            displayTime = dispTime,
            displayDateTime = dispDateTime,
            epochMillis = millis,
            streamChannel = resolvedChannel
        )
    }

    /**
     * Prefetch ảnh thumbnail của các video playback vào RAM/Disk cache của Coil ở nền
     * để khi người dùng cuộn xuống các hàng tiếp theo, ảnh đã giải mã sẵn trong RAM (hiển thị 0ms, 120fps).
     */
    private fun prefetchPlaybackThumbnails(cameraId: Int, videos: List<VideoModel>) {
        if (videos.isEmpty()) return
        playbackThumbPrefetchJob?.cancel()
        playbackThumbPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            val loader = Coil.imageLoader(app)
            val memCache = loader.memoryCache
            val urlsToFetch = videos.asSequence()
                .map { it.thumbnailLink.ifEmpty { it.imageLink } }
                .filter { it.isNotEmpty() && !MonitorCacheManager.failedPlaybackThumbUrls.contains(it) }
                .distinct()
                .take(24)
                .toList()

            for (url in urlsToFetch) {
                val memKey = MonitorCacheManager.playbackThumbMemCacheKey(cameraId, url)
                if (memCache != null && memCache[coil.memory.MemoryCache.Key(memKey)] != null) {
                    continue
                }
                val req = ImageRequest.Builder(app)
                    .data(MonitorCacheManager.coilDataModel(url))
                    .size(SNAPSHOT_CARD_WIDTH_PX, SNAPSHOT_CARD_HEIGHT_PX)
                    .precision(Precision.INEXACT)
                    .allowHardware(true)
                    .allowRgb565(true)
                    .memoryCacheKey(memKey)
                    .diskCacheKey(MonitorCacheManager.playbackThumbDiskCacheKey(cameraId, url))
                    .build()
                loader.enqueue(req)
            }
        }
    }

    private fun startOfDayMillis(timeMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun endOfDayMillis(timeMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    private fun formatDateKey(dayMs: Long): String =
        dateKeyFormatterThreadLocal.get()?.format(Date(dayMs))
            ?: SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(dayMs))

    private fun parseDateKeyStartMillis(dateKey: String): Long? =
        runCatching {
            dateKeyFormatterThreadLocal.get()?.parse(dateKey)?.time
        }.getOrNull()?.let(::startOfDayMillis)

    fun applyPlaybackFilters(filter: TimeFilter) {
        playbackPrewarmJob?.cancel()
        playbackPrewarmJob = null
        val prevState = _uiState.value
        val todayStartMs = startOfDayMillis(System.currentTimeMillis())
        val customStartMs = if (filter == TimeFilter.CUSTOM_DATE) TimeFilter.customDateStartMs else prevState.playbackCustomStartMs
        val customEndMs = if (filter == TimeFilter.CUSTOM_DATE) TimeFilter.customDateEndMs else prevState.playbackCustomEndMs
        val customRangeFromMs = if (filter == TimeFilter.CUSTOM_RANGE) TimeFilter.customRangeFromMs else prevState.playbackCustomRangeFromMs
        val customRangeToMs = if (filter == TimeFilter.CUSTOM_RANGE) TimeFilter.customRangeToMs else prevState.playbackCustomRangeToMs

        val (_, rangeMaxMs) = resolveMonitorTimeRangeMillis(filter, customStartMs, customEndMs, customRangeFromMs, customRangeToMs)
        val targetDayStartMs = startOfDayMillis(rangeMaxMs).coerceAtMost(todayStartMs)
        val sameDay = prevState.playbackSelectedDateMs == targetDayStartMs
        val preserveCursor = if (sameDay && livePlaybackCursorMs > 0L) livePlaybackCursorMs else null

        _uiState.update {
            it.copy(
                playbackTimeFilter = filter,
                playbackCustomStartMs = customStartMs,
                playbackCustomEndMs = customEndMs,
                playbackCustomRangeFromMs = customRangeFromMs,
                playbackCustomRangeToMs = customRangeToMs,
                playbackSelectedDateMs = targetDayStartMs
            )
        }
        fetchPlaybackTimelineForDate(
            dayStartMs = targetDayStartMs,
            isBackgroundPrewarm = false,
            preserveCursorMs = preserveCursor,
            forceRefresh = sameDay
        )
    }

    fun resetPlaybackFilters() {
        applyPlaybackFilters(TimeFilter.TODAY)
    }

    /** Chọn một ngày cụ thể cho Timeline Xem lại (tự giới hạn không vượt quá hôm nay). */
    fun selectPlaybackDate(dayMillis: Long) {
        val todayStartMs = startOfDayMillis(System.currentTimeMillis())
        val targetDayStartMs = startOfDayMillis(dayMillis).coerceAtMost(todayStartMs)
        val state = _uiState.value
        if (state.playbackSelectedDateMs == targetDayStartMs &&
            (state.playbackTimelineClips.isNotEmpty() || state.isLoadingPlaybacks)
        ) {
            return
        }
        if (state.isPlaybackRecording && state.playbackSelectedDateMs != targetDayStartMs) {
            cancelPlaybackRecording(silent = false, reason = PlaybackRecordingCancelReason.CONTEXT_SWITCH)
        }
        val yesterdayStartMs = Calendar.getInstance().apply {
            timeInMillis = todayStartMs
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis
        val resolvedFilter = when (targetDayStartMs) {
            todayStartMs -> TimeFilter.TODAY
            yesterdayStartMs -> TimeFilter.YESTERDAY
            else -> TimeFilter.CUSTOM_DATE
        }
        if (resolvedFilter == TimeFilter.CUSTOM_DATE) {
            TimeFilter.setCustomDate(targetDayStartMs)
        }
        _uiState.update {
            it.copy(
                playbackTimeFilter = resolvedFilter,
                playbackSelectedDateMs = targetDayStartMs,
                playbackCustomStartMs = if (resolvedFilter == TimeFilter.CUSTOM_DATE) targetDayStartMs else it.playbackCustomStartMs,
                playbackCustomEndMs = if (resolvedFilter == TimeFilter.CUSTOM_DATE) endOfDayMillis(targetDayStartMs) else it.playbackCustomEndMs
            )
        }
        fetchPlaybackTimelineForDate(
            dayStartMs = targetDayStartMs,
            isBackgroundPrewarm = false
        )
    }

    /** Bước nhanh sang ngày trước (-1) hoặc ngày sau (+1) trên Timeline. */
    fun stepPlaybackDate(deltaDays: Int) {
        val currentDayMs = _uiState.value.playbackSelectedDateMs.takeIf { it > 0L }
            ?: startOfDayMillis(System.currentTimeMillis())
        val cal = Calendar.getInstance().apply {
            timeInMillis = currentDayMs
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        selectPlaybackDate(cal.timeInMillis)
    }

    fun cyclePlaybackSpeed() {
        _uiState.update { state ->
            val currentIdx = PLAYBACK_SPEED_STEPS.indexOfFirst { kotlin.math.abs(it - state.playbackSpeed) < 0.05f }
            val nextSpeed = PLAYBACK_SPEED_STEPS[(currentIdx + 1) % PLAYBACK_SPEED_STEPS.size]
            state.copy(playbackSpeed = nextSpeed)
        }
    }

    fun togglePlaybackMute() {
        _uiState.update { it.copy(isPlaybackMuted = !it.isPlaybackMuted) }
    }

    /** Tua kim phát tới mốc [targetEpochMs] bất kỳ trong ngày (hỗ trợ seek chính xác từng giây trong clip hoặc nhảy sang clip gần nhất). */
    fun seekPlaybackToTime(targetEpochMs: Long, autoPlay: Boolean = true) {
        val state = _uiState.value
        val clips = state.playbackTimelineClips
        val dayStartMs = state.playbackSelectedDateMs.takeIf { it > 0L }
            ?: startOfDayMillis(System.currentTimeMillis())
        val dayMaxMs = minOf(endOfDayMillis(dayStartMs), System.currentTimeMillis())
        val clampedTargetMs = targetEpochMs.coerceIn(dayStartMs, dayMaxMs)

        if (state.isPlaybackRecording) {
            val recStart = state.playbackRecordingStartMs
            if (clampedTargetMs < recStart - 1000L) {
                cancelPlaybackRecording(silent = false, reason = PlaybackRecordingCancelReason.BACKWARD_SEEK)
            } else if (clampedTargetMs > livePlaybackRecordingEndMs) {
                livePlaybackRecordingEndMs = clampedTargetMs
            }
        }

        if (clips.isEmpty()) {
            livePlaybackCursorMs = clampedTargetMs
            return
        }

        // Nếu người dùng kéo về trước mốc sớm nhất đã tải và máy chủ vẫn có thể còn clip cũ hơn trong ngày -> tải bổ sung
        val earliestLoadedMs = clips.first().startMs
        if (clampedTargetMs < earliestLoadedMs - PLAYBACK_SEGMENT_MERGE_GAP_MS &&
            state.playbackDayHasOlderClips
        ) {
            livePlaybackCursorMs = clampedTargetMs
            pendingOlderSeekTargetMs = clampedTargetMs
            if (!state.isLoadingOlderClipsInDay) {
                loadOlderClipsForSelectedDay(pendingSeekTargetMs = clampedTargetMs)
            }
            return
        }

        val resolved = resolveClipForTimestamp(clips, clampedTargetMs) ?: return
        applyResolvedClipPlayback(
            clip = resolved.first,
            seekOffsetMs = resolved.second,
            cursorEpochMs = resolved.first.startMs + resolved.second,
            autoPlay = autoPlay
        )
    }

    /** Chọn trực tiếp một clip cụ thể (từ dải khung giờ / danh sách mốc ghi hình). */
    fun selectPlaybackClip(clip: PlaybackClipInterval) {
        val state = _uiState.value
        if (state.isPlaybackRecording) {
            val recStart = state.playbackRecordingStartMs
            if (clip.startMs < recStart - 1000L) {
                cancelPlaybackRecording(silent = false, reason = PlaybackRecordingCancelReason.BACKWARD_SEEK)
            } else if (clip.startMs > livePlaybackRecordingEndMs) {
                livePlaybackRecordingEndMs = clip.startMs
            }
        }
        val current = state.selectedPlaybackVideo
        val isSame = current != null &&
            current.videoLink == clip.video.videoLink &&
            current.time == clip.video.time
        if (isSame) {
            setPlaybackPlaying(!state.isPlaybackPlaying)
            return
        }
        applyResolvedClipPlayback(
            clip = clip,
            seekOffsetMs = 0L,
            cursorEpochMs = clip.startMs,
            autoPlay = true
        )
    }

    /** Nhảy lùi/tiến nhanh [deltaMs] (vd. -15s / +15s) xuyên qua ranh giới giữa các đoạn clip 1 phút. */
    fun jumpPlaybackBy(deltaMs: Long) {
        val state = _uiState.value
        val clips = state.playbackTimelineClips
        if (clips.isEmpty()) return
        val baseMs = livePlaybackCursorMs.takeIf { it > 0L }
            ?: state.selectedPlaybackVideo?.epochMillis?.takeIf { it > 0L }
            ?: clips.last().startMs
        seekPlaybackToTime(baseMs + deltaMs, autoPlay = true)
    }

    /** Gọi khi đoạn clip hiện tại phát hết -> tự động chuyển liền mạch sang đoạn clip kế tiếp theo chiều thời gian. */
    fun onPlaybackClipEnded() {
        val state = _uiState.value
        val current = activePlaybackVideo ?: state.selectedPlaybackVideo ?: return
        val clips = state.playbackTimelineClips
        val idx = clips.indexOfFirst {
            it.video.videoLink == current.videoLink && it.video.time == current.time
        }
        if (state.isPlaybackRecording && !playbackRecordAutoStopInFlight) {
            val finishedMs = clips.getOrNull(idx)?.endMs ?: livePlaybackCursorMs
            if (finishedMs > livePlaybackRecordingEndMs) {
                livePlaybackRecordingEndMs = finishedMs
            }
            val recordedSpan = livePlaybackRecordingEndMs - state.playbackRecordingStartMs
            val nextClip = if (idx in 0 until clips.lastIndex) clips[idx + 1] else null
            if (nextClip == null || recordedSpan >= PlaybackVideoClipper.MAX_RECORD_DURATION_MS) {
                playbackRecordAutoStopInFlight = true
                stopAndExportPlaybackRecording(
                    hitMaxLimit = recordedSpan >= PlaybackVideoClipper.MAX_RECORD_DURATION_MS,
                    hitEndOfData = nextClip == null
                )
                return
            }
            applyResolvedClipPlayback(
                clip = nextClip,
                seekOffsetMs = 0L,
                cursorEpochMs = nextClip.startMs,
                autoPlay = true
            )
            return
        }
        if (idx in 0 until clips.lastIndex) {
            val nextClip = clips[idx + 1]
            applyResolvedClipPlayback(
                clip = nextClip,
                seekOffsetMs = 0L,
                cursorEpochMs = nextClip.startMs,
                autoPlay = true
            )
        } else {
            setPlaybackPlaying(false)
        }
    }

    /** Cập nhật kim thời gian thực theo vị trí phát của ExoPlayer (chỉ ghi Compose State riêng, 0 recompose toàn màn hình). */
    fun onPlaybackTimeUpdate(positionMs: Long) {
        val current = activePlaybackVideo ?: _uiState.value.selectedPlaybackVideo ?: return
        val startMs = current.epochMillis
        if (startMs <= 0L) return
        val state = _uiState.value
        val clips = state.playbackTimelineClips
        val activeInterval = clips.firstOrNull {
            it.video.videoLink == current.videoLink && it.video.time == current.time
        }
        val nextCursor = startMs + positionMs.coerceAtLeast(0L)
        val clampedCursor = if (activeInterval != null) {
            nextCursor.coerceIn(activeInterval.startMs, activeInterval.endMs)
        } else {
            nextCursor
        }
        livePlaybackCursorMs = clampedCursor

        if (state.isPlaybackRecording && !playbackRecordAutoStopInFlight) {
            val recStart = state.playbackRecordingStartMs
            if (recStart > 0L && clampedCursor >= recStart) {
                if (clampedCursor > livePlaybackRecordingEndMs) {
                    livePlaybackRecordingEndMs = clampedCursor
                }
                if (clampedCursor - recStart >= PlaybackVideoClipper.MAX_RECORD_DURATION_MS) {
                    playbackRecordAutoStopInFlight = true
                    stopAndExportPlaybackRecording(hitMaxLimit = true, hitEndOfData = false)
                }
            }
        }
    }

    private fun isEnglishUi(): Boolean =
        com.tenli.oneview.data.local.GlobalData.preferences
            .getString("selected_language", "vi") == "en"

    private fun resetPlaybackRecordingState() {
        playbackRecordingCameraId = null
        playbackRecordingDateMs = 0L
        playbackRecordAutoStopInFlight = false
        livePlaybackRecordingEndMs = 0L
        _uiState.update {
            if (!it.isPlaybackRecording && it.playbackRecordingStartMs == 0L) it
            else it.copy(isPlaybackRecording = false, playbackRecordingStartMs = 0L)
        }
    }

    /**
     * Bắt đầu ghi hình trực tiếp từ thời điểm video Playback đang phát (đồng bộ `startLiveRecording` của `PlaybackPage.vue`).
     */
    fun startPlaybackRecording() {
        val state = _uiState.value
        if (state.isPlaybackRecording || state.isExportingPlaybackRecording) return
        val camera = state.selectedCameras.getOrNull(0)?.camera ?: return
        val activeVideo = activePlaybackVideo ?: state.selectedPlaybackVideo ?: return
        val activeClip = state.playbackTimelineClips.firstOrNull {
            it.video.videoLink == activeVideo.videoLink && it.video.time == activeVideo.time
        }
        val rawCursor = livePlaybackCursorMs
        val startMs = when {
            activeClip != null && rawCursor in activeClip.startMs..activeClip.endMs -> rawCursor
            activeClip != null -> activeClip.startMs
            rawCursor > 0L -> rawCursor
            activeVideo.epochMillis > 0L -> activeVideo.epochMillis
            else -> return
        }

        playbackRecordingCameraId = camera.id
        playbackRecordingDateMs = state.playbackSelectedDateMs
        playbackRecordAutoStopInFlight = false
        livePlaybackRecordingEndMs = startMs
        _uiState.update {
            it.copy(
                isPlaybackRecording = true,
                playbackRecordingStartMs = startMs
            )
        }

        // Tự động phát tiếp nếu video đang tạm dừng khi bấm Ghi hình
        if (!activePlaybackPlaying) {
            setPlaybackPlaying(true)
        }

        val startClock = formatTimelineClock(startMs)
        val isEn = isEnglishUi()
        MobileTopPopupManager.info(
            if (isEn) "Recording started from $startClock" else "Bắt đầu ghi hình từ $startClock"
        )
    }

    /**
     * Hủy phiên ghi hình đang chạy (do người dùng bấm Hủy, tua ngược trước mốc bắt đầu, hoặc chuyển ngày/camera).
     */
    fun cancelPlaybackRecording(
        silent: Boolean = false,
        reason: PlaybackRecordingCancelReason = PlaybackRecordingCancelReason.USER
    ) {
        val wasActive = _uiState.value.isPlaybackRecording
        resetPlaybackRecordingState()
        if (wasActive && !silent) {
            val isEn = isEnglishUi()
            val text = when (reason) {
                PlaybackRecordingCancelReason.BACKWARD_SEEK ->
                    if (isEn) "Recording cancelled due to seeking before start time"
                    else "Đã hủy ghi hình do tua ngược trước thời điểm bắt đầu"
                PlaybackRecordingCancelReason.CONTEXT_SWITCH ->
                    if (isEn) "Recording cancelled due to switching camera or date"
                    else "Đã hủy ghi hình do chuyển camera hoặc ngày xem"
                PlaybackRecordingCancelReason.USER ->
                    if (isEn) "Recording cancelled" else "Đã hủy ghi hình"
            }
            MobileTopPopupManager.info(text)
        }
    }

    /**
     * Kết thúc phiên ghi hình, tải các đoạn clip nguồn trong khoảng `[startMs, endMs]`,
     * cắt chính xác theo keyframe + nối lossless thành 1 tệp MP4 và lưu vào Thư viện Video.
     */
    fun stopAndExportPlaybackRecording(
        hitMaxLimit: Boolean = false,
        hitEndOfData: Boolean = false
    ) {
        val state = _uiState.value
        if (!state.isPlaybackRecording || state.isExportingPlaybackRecording) return

        val startMs = state.playbackRecordingStartMs
        val liveMs = livePlaybackCursorMs
        val endMs = maxOf(
            livePlaybackRecordingEndMs,
            if (startMs > 0L && liveMs >= startMs) liveMs else startMs
        )
        val cameraName = state.selectedCameras.getOrNull(0)?.camera?.name.orEmpty().ifBlank { "camera" }
        val clipsSnapshot = state.playbackTimelineClips
        val isEn = isEnglishUi()

        resetPlaybackRecordingState()

        if (startMs <= 0L || endMs - startMs < PlaybackVideoClipper.MIN_RECORD_DURATION_MS) {
            MobileTopPopupManager.warning(
                if (isEn) "Clip is too short, please play at least 1 second before stopping"
                else "Đoạn video quá ngắn, vui lòng phát ít nhất 1 giây rồi kết thúc"
            )
            return
        }

        val specs = PlaybackVideoClipper.computeClipSegmentSpecs(
            clips = clipsSnapshot,
            startEpochMs = startMs,
            endEpochMs = endMs
        )
        if (specs.isEmpty()) {
            MobileTopPopupManager.error(
                if (isEn) "No video data found in recorded range"
                else "Không tìm thấy dữ liệu video trong đoạn vừa ghi"
            )
            return
        }

        val startClock = formatTimelineClock(startMs)
        val endClock = formatTimelineClock(endMs)
        val fileName = PlaybackVideoClipper.buildClipFileName(
            cameraName = cameraName,
            startEpochMs = startMs,
            endEpochMs = endMs
        )

        _uiState.update { it.copy(isExportingPlaybackRecording = true) }
        MobileTopPopupManager.info(
            text = if (isEn) "Trimming & saving video ($startClock - $endClock)..."
            else "Đang cắt và lưu đoạn video ($startClock - $endClock)...",
            durationMs = 6000L
        )

        playbackRecordExportJob?.cancel()
        playbackRecordExportJob = viewModelScope.launch(Dispatchers.IO) {
            val workDir = java.io.File(app.cacheDir, "playback_clip_work/${System.currentTimeMillis()}")
            try {
                workDir.mkdirs()
                val downloadedSegments = ArrayList<Pair<java.io.File, com.tenli.oneview.ui.utils.PlaybackClipSegmentSpec>>(specs.size)
                for (i in specs.indices) {
                    val spec = specs[i]
                    val segFile = java.io.File(workDir, "seg_$i.mp4")
                    val ok = MediaActionHelper.downloadVideoToFile(spec.videoUrl, segFile)
                    if (ok && segFile.exists() && segFile.length() > 0L) {
                        downloadedSegments.add(segFile to spec)
                    }
                }

                if (downloadedSegments.isEmpty()) {
                    withContext(Dispatchers.Main.immediate) {
                        MobileTopPopupManager.error(
                            if (isEn) "Failed to download video data for trimming"
                            else "Không thể lấy dữ liệu video để cắt"
                        )
                    }
                    return@launch
                }

                val outFile = java.io.File(workDir, "clipped_output.mp4")
                var skippedIncompatibleCount = 0
                var usedSingleClipFallback = false
                var savedToGallery = false

                try {
                    val muxResult = PlaybackVideoClipper.clipAndConcatMp4Files(
                        segmentFiles = downloadedSegments,
                        outputFile = outFile,
                        isCancelled = { !coroutineContext[Job]!!.isActive }
                    )
                    skippedIncompatibleCount = muxResult.skippedIncompatibleCount
                    savedToGallery = MediaActionHelper.saveLocalVideoFileToGallery(app, muxResult.outputFile, fileName)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: InterruptedException) {
                    throw CancellationException("Clip export cancelled")
                } catch (_: Throwable) {
                    // Fallback giống PlaybackPage.vue: nếu chỉ có 1 clip nguồn và không cắt được -> lưu nguyên clip gốc
                    if (downloadedSegments.size == 1) {
                        usedSingleClipFallback = true
                        savedToGallery = MediaActionHelper.saveLocalVideoFileToGallery(
                            context = app,
                            sourceFile = downloadedSegments[0].first,
                            fileName = fileName
                        )
                    } else {
                        savedToGallery = false
                    }
                }

                withContext(Dispatchers.Main.immediate) {
                    when {
                        !savedToGallery -> MobileTopPopupManager.error(
                            if (isEn) "Failed to trim and save recorded video"
                            else "Lỗi khi cắt và lưu đoạn video đã ghi"
                        )
                        usedSingleClipFallback -> MobileTopPopupManager.warning(
                            if (isEn) "Could not trim this stream precisely; saved the full source clip to Gallery"
                            else "Không thể cắt chính xác định dạng luồng này, đã lưu toàn bộ đoạn clip gốc vào Thư viện"
                        )
                        skippedIncompatibleCount > 0 -> MobileTopPopupManager.warning(
                            if (isEn) "Saved video (skipped main/sub resolution transition segments that cannot be stitched)"
                            else "Đã lưu đoạn video vào Thư viện (bỏ qua phần chuyển đổi độ phân giải main/sub)"
                        )
                        hitMaxLimit -> MobileTopPopupManager.warning(
                            if (isEn) "Reached 30-minute limit and saved video to Gallery"
                            else "Đã đạt giới hạn ghi tối đa 30 phút và tự động lưu vào Thư viện"
                        )
                        hitEndOfData -> MobileTopPopupManager.success(
                            if (isEn) "Reached end of recordings and saved video to Gallery"
                            else "Đã phát hết dữ liệu ghi hình và tự động lưu vào Thư viện"
                        )
                        else -> MobileTopPopupManager.success(
                            if (isEn) "Saved video ($startClock - $endClock) to Gallery"
                            else "Đã cắt và lưu video ($startClock - $endClock) vào Thư viện"
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                withContext(Dispatchers.Main.immediate) {
                    MobileTopPopupManager.error(
                        if (isEn) "Failed to trim and save recorded video"
                        else "Lỗi khi cắt và lưu đoạn video đã ghi"
                    )
                }
            } finally {
                runCatching { workDir.deleteRecursively() }
                withContext(Dispatchers.Main.immediate) {
                    _uiState.update { it.copy(isExportingPlaybackRecording = false) }
                }
            }
        }
    }

    private fun applyResolvedClipPlayback(
        clip: PlaybackClipInterval,
        seekOffsetMs: Long,
        cursorEpochMs: Long,
        autoPlay: Boolean
    ) {
        val safeOffset = seekOffsetMs.coerceIn(0L, (clip.durationMs - 1000L).coerceAtLeast(0L))
        val current = activePlaybackVideo ?: _uiState.value.selectedPlaybackVideo
        val isSameVideo = current != null &&
            current.videoLink == clip.video.videoLink &&
            current.time == clip.video.time

        pendingOlderSeekTargetMs = null
        livePlaybackCursorMs = cursorEpochMs
        activePlaybackVideo = clip.video
        activePlaybackPlaying = autoPlay

        if (isSameVideo) {
            val req = playbackSeekToken.incrementAndGet() to safeOffset
            _uiState.update {
                it.copy(
                    playbackChannel = clip.channel,
                    selectedPlaybackVideo = clip.video,
                    isPlaybackPlaying = autoPlay,
                    playbackSeekRequest = req
                )
            }
        } else {
            activePlaybackInitialSeekMs = safeOffset
            _uiState.update {
                it.copy(
                    playbackChannel = clip.channel,
                    selectedPlaybackVideo = clip.video,
                    isPlaybackPlaying = autoPlay,
                    playbackInitialSeekMs = safeOffset,
                    playbackSeekRequest = null
                )
            }
        }
    }

    private fun playbackTimelineDayCacheKey(cameraId: Int, dayStartMs: Long): String =
        "${cameraId}_${formatDateKey(dayStartMs)}"

    private fun getPlaybackTimelineDayCache(
        cameraId: Int,
        dayStartMs: Long
    ): PlaybackTimelineDayState? {
        if (cameraId <= 0) return null
        val key = playbackTimelineDayCacheKey(cameraId, dayStartMs)
        val entry = playbackTimelineDayCache.get(key) ?: return null
        if (System.currentTimeMillis() - entry.updatedAt > PLAYBACK_SESSION_CACHE_TTL_MS) {
            playbackTimelineDayCache.remove(key)
            return null
        }
        return entry
    }

    private fun putPlaybackTimelineDayCache(
        cameraId: Int,
        dayStartMs: Long,
        state: PlaybackTimelineDayState
    ) {
        if (cameraId <= 0) return
        val key = playbackTimelineDayCacheKey(cameraId, dayStartMs)
        playbackTimelineDayCache.put(key, state)
    }

    private suspend fun fetchSingleChannelVmsVideos(
        cameraId: Int,
        fromMs: Long,
        toMs: Long,
        channel: String,
        batchCount: Int
    ): SingleChannelFetchResult {
        val fromStr = formatVideoQueryTime(fromMs)
        val toStr = formatVideoQueryTime(toMs)
        val result = safeApiCall {
            monitorRepository.getVideoList(
                camera = cameraId,
                count = batchCount,
                from = fromStr,
                to = toStr,
                channel = channel
            )
        }
        val response = result.getOrNull()
        if (response == null) {
            return SingleChannelFetchResult(
                videos = emptyList(),
                rawCount = 0,
                isSuccess = false,
                isNetworkError = true,
                error = result.exceptionOrNull()
            )
        }
        if (!response.isSuccessful) {
            return SingleChannelFetchResult(
                videos = emptyList(),
                rawCount = 0,
                isSuccess = false,
                isNetworkError = false,
                error = IllegalStateException("HTTP ${response.code()}")
            )
        }
        val rawVideos = response.body().orEmpty()
        val normalized = rawVideos.map { normalizeVideoModel(it, streamChannel = channel) }
        return SingleChannelFetchResult(
            videos = normalized,
            rawCount = rawVideos.size,
            isSuccess = true,
            isNetworkError = false
        )
    }

    /**
     * Tải toàn bộ mốc ghi hình của 1 ngày ([dayStartMs]) cho giao diện Playback dạng Timeline 24h.
     * Đồng bộ logic linh hoạt của `PlaybackPage.vue`:
     * - Luôn ưu tiên lấy luồng `main` trước.
     * - Nếu luồng `main` không có dữ liệu (cả ngày hoặc khoảng trống >= 90s), tự động lấy luồng `sub` để bù đắp liền mạch.
     */
    fun fetchPlaybackTimelineForDate(
        dayStartMs: Long = _uiState.value.playbackSelectedDateMs.takeIf { it > 0L }
            ?: startOfDayMillis(System.currentTimeMillis()),
        isBackgroundPrewarm: Boolean = false,
        preserveCursorMs: Long? = null,
        forceRefresh: Boolean = false
    ) {
        val camera = _uiState.value.selectedCameras.getOrNull(0)?.camera ?: return
        val normalizedDayStartMs = startOfDayMillis(dayStartMs)

        if (!isBackgroundPrewarm) {
            playbackPrewarmJob?.cancel()
            playbackPrewarmJob = null
        }
        playbackFetchJob?.cancel()
        playbackOlderInDayJob?.cancel()
        pendingOlderSeekTargetMs = null

        val nowMs = System.currentTimeMillis()
        val isTodayDate = normalizedDayStartMs == startOfDayMillis(nowMs)
        val cached = getPlaybackTimelineDayCache(camera.id, normalizedDayStartMs)
        val hasCached = cached != null
        val isCacheFresh = cached != null &&
            (!isTodayDate || (nowMs - cached.updatedAt) < PLAYBACK_TODAY_CACHE_TTL_MS)

        var resolvedAutoVideo: VideoModel? = null
        var resolvedAutoSeekMs = 0L
        var resolvedAutoPlaying = false
        var resolvedCursor = livePlaybackCursorMs

        _uiState.update { state ->
            val cachedClips = cached?.clips ?: emptyList()
            val isPlaybackStage = state.cameraStageMode == CameraDetailTab.PLAYBACK
            val resolvedPair = if (isPlaybackStage && cachedClips.isNotEmpty()) {
                if (preserveCursorMs != null) {
                    resolveClipForTimestamp(cachedClips, preserveCursorMs)
                } else {
                    cachedClips.last() to 0L
                }
            } else {
                null
            }
            val nextVideo = if (isPlaybackStage) resolvedPair?.first?.video else null
            val nextSeek = resolvedPair?.second ?: 0L
            val nextPlaying = isPlaybackStage && nextVideo != null
            val nextChan = resolvedPair?.first?.channel
                ?: cachedClips.lastOrNull()?.channel
                ?: PlaybackTimelineEngine.CHANNEL_MAIN
            resolvedAutoVideo = nextVideo
            resolvedAutoSeekMs = nextSeek
            resolvedAutoPlaying = nextPlaying
            if (resolvedPair != null) {
                resolvedCursor = resolvedPair.first.startMs + nextSeek
            } else if (!hasCached) {
                resolvedCursor = minOf(endOfDayMillis(normalizedDayStartMs), nowMs)
            }
            state.copy(
                playbackSelectedDateMs = normalizedDayStartMs,
                playbackChannel = nextChan,
                playbackTimelineClips = cachedClips,
                playbackTimelineSegments = cached?.segments ?: emptyList(),
                playbackHourBuckets = cached?.hourBuckets ?: emptyList(),
                playbackDayHasOlderClips = cached?.hasOlderClips ?: false,
                isLoadingPlaybacks = !isBackgroundPrewarm && !hasCached,
                isLoadingOlderClipsInDay = false,
                selectedPlaybackVideo = nextVideo,
                isPlaybackPlaying = nextPlaying,
                playbackInitialSeekMs = nextSeek,
                playbackSeekRequest = null
            )
        }
        if (_uiState.value.cameraStageMode == CameraDetailTab.PLAYBACK) {
            activePlaybackVideo = resolvedAutoVideo
            activePlaybackPlaying = resolvedAutoPlaying
            activePlaybackInitialSeekMs = resolvedAutoSeekMs
            livePlaybackCursorMs = resolvedCursor
        }

        val freshCached = if (!forceRefresh && isCacheFresh) cached else null
        if (freshCached != null) {
            playbackLoadedForCameraId = camera.id
            if (freshCached.hasOlderClips) {
                loadOlderClipsForSelectedDay()
            }
            return
        }

        playbackFetchJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val queryStartNowMs = System.currentTimeMillis()
                val fullDayEndMs = endOfDayMillis(normalizedDayStartMs)
                val dayBoundEndMs = minOf(fullDayEndMs, queryStartNowMs)
                val baseState = if (forceRefresh || (isTodayDate && !isCacheFresh)) null else cached

                val batchRes = PlaybackTimelineEngine.fetchFlexibleBatch(
                    dayStartMs = normalizedDayStartMs,
                    dayEndMs = fullDayEndMs,
                    fromMs = normalizedDayStartMs,
                    toMs = dayBoundEndMs,
                    batchCount = PLAYBACK_TIMELINE_DAY_COUNT,
                    existingState = baseState,
                    nowMs = queryStartNowMs
                ) { qFromMs, qToMs, qChannel, qCount ->
                    fetchSingleChannelVmsVideos(
                        cameraId = camera.id,
                        fromMs = qFromMs,
                        toMs = qToMs,
                        channel = qChannel,
                        batchCount = qCount
                    )
                }

                if (!batchRes.isSuccess) {
                    withContext(Dispatchers.Main.immediate) {
                        _uiState.update { cur ->
                            if (cur.selectedCameras.getOrNull(0)?.camera?.id != camera.id ||
                                cur.playbackSelectedDateMs != normalizedDayStartMs
                            ) {
                                return@update cur
                            }
                            cur.copy(
                                isLoadingPlaybacks = false,
                                error = batchRes.error?.toUserFriendlyMessage()?.takeIf { it.isNotEmpty() } ?: cur.error
                            )
                        }
                    }
                    return@launch
                }

                val mergeNowMs = System.currentTimeMillis()
                val mergedState = withContext(Dispatchers.Default) {
                    PlaybackTimelineEngine.mergeVideosIntoDayState(
                        existing = baseState,
                        incoming = batchRes.videos,
                        dayStartMs = normalizedDayStartMs,
                        dayEndMs = fullDayEndMs,
                        nowMs = mergeNowMs,
                        dayBoundEndMs = dayBoundEndMs,
                        newScannedRange = batchRes.scannedRange,
                        mainScannedRange = batchRes.mainScannedRange,
                        subScannedRange = batchRes.subScannedRange
                    )
                }

                putPlaybackTimelineDayCache(
                    cameraId = camera.id,
                    dayStartMs = normalizedDayStartMs,
                    state = mergedState
                )

                withContext(Dispatchers.Main.immediate) {
                    val curSnap = _uiState.value
                    if (curSnap.selectedCameras.getOrNull(0)?.camera?.id != camera.id ||
                        curSnap.playbackSelectedDateMs != normalizedDayStartMs
                    ) {
                        return@withContext
                    }
                    playbackLoadedForCameraId = camera.id

                    var nextActiveVideo: VideoModel? = activePlaybackVideo
                    var nextActivePlaying = activePlaybackPlaying
                    var nextActiveSeek = activePlaybackInitialSeekMs
                    var nextCursor = livePlaybackCursorMs

                    _uiState.update { state ->
                        val isPlaybackStage = state.cameraStageMode == CameraDetailTab.PLAYBACK
                        val currentStillValid = state.selectedPlaybackVideo != null &&
                            mergedState.clips.any {
                                it.video.videoLink == state.selectedPlaybackVideo.videoLink &&
                                    it.video.time == state.selectedPlaybackVideo.time
                            }
                        val resolvedPair = when {
                            !isPlaybackStage || mergedState.clips.isEmpty() -> null
                            currentStillValid -> null
                            preserveCursorMs != null -> resolveClipForTimestamp(mergedState.clips, preserveCursorMs)
                            else -> mergedState.clips.last() to 0L
                        }
                        val targetVideo = when {
                            !isPlaybackStage -> null
                            currentStillValid -> state.selectedPlaybackVideo
                            else -> resolvedPair?.first?.video
                        }
                        val targetSeek = if (currentStillValid) state.playbackInitialSeekMs else (resolvedPair?.second ?: 0L)
                        val targetPlaying = when {
                            !isPlaybackStage || targetVideo == null -> false
                            currentStillValid -> state.isPlaybackPlaying
                            else -> true
                        }
                        val targetChannel = targetVideo?.let(PlaybackTimelineEngine::inferClipChannel)
                            ?: mergedState.clips.lastOrNull()?.channel
                            ?: PlaybackTimelineEngine.CHANNEL_MAIN
                        nextActiveVideo = targetVideo
                        nextActivePlaying = targetPlaying
                        nextActiveSeek = targetSeek
                        if (!currentStillValid) {
                            nextCursor = resolvedPair?.let { it.first.startMs + targetSeek }
                                ?: mergedState.clips.lastOrNull()?.startMs
                                ?: minOf(fullDayEndMs, mergeNowMs)
                        }
                        state.copy(
                            playbackChannel = targetChannel,
                            playbackTimelineClips = mergedState.clips,
                            playbackTimelineSegments = mergedState.segments,
                            playbackHourBuckets = mergedState.hourBuckets,
                            playbackDayHasOlderClips = mergedState.hasOlderClips,
                            isLoadingPlaybacks = false,
                            selectedPlaybackVideo = targetVideo,
                            isPlaybackPlaying = targetPlaying,
                            playbackInitialSeekMs = targetSeek,
                            playbackSeekRequest = if (currentStillValid) state.playbackSeekRequest else null
                        )
                    }
                    if (_uiState.value.cameraStageMode == CameraDetailTab.PLAYBACK) {
                        activePlaybackVideo = nextActiveVideo
                        activePlaybackPlaying = nextActivePlaying
                        activePlaybackInitialSeekMs = nextActiveSeek
                        if (nextCursor > 0L) {
                            livePlaybackCursorMs = nextCursor
                        }
                    }
                    // Nếu máy chủ giới hạn mỗi request (vd. 500/1000 đoạn) -> tự tải ngầm các khoảng cũ hơn để lấp đầy thước 24h
                    if (mergedState.hasOlderClips) {
                        loadOlderClipsForSelectedDay()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                withContext(Dispatchers.Main.immediate) {
                    _uiState.update { it.copy(isLoadingPlaybacks = false) }
                }
            }
        }
    }

    /** Tải cuốn chiếu các khoảng chưa quét cũ hơn trong cùng ngày (ưu tiên main, tự động bù sub cho các khoảng trống). */
    fun loadOlderClipsForSelectedDay(pendingSeekTargetMs: Long? = null) {
        val state = _uiState.value
        val camera = state.selectedCameras.getOrNull(0)?.camera ?: return
        val dayStartMs = state.playbackSelectedDateMs.takeIf { it > 0L } ?: return
        if (pendingSeekTargetMs != null) {
            pendingOlderSeekTargetMs = pendingSeekTargetMs
        }
        if (state.isLoadingOlderClipsInDay || !state.playbackDayHasOlderClips) return

        val initialCached = getPlaybackTimelineDayCache(camera.id, dayStartMs) ?: return
        val fullDayEndMs = endOfDayMillis(dayStartMs)
        val dayBoundEndMs = minOf(
            fullDayEndMs,
            initialCached.scannedRanges.maxOfOrNull { it.endMs } ?: System.currentTimeMillis()
        )
        if (PlaybackTimelineEngine.findNextUnloadedGap(initialCached.scannedRanges, dayStartMs, dayBoundEndMs) == null) {
            _uiState.update { it.copy(playbackDayHasOlderClips = false) }
            return
        }

        _uiState.update { it.copy(isLoadingOlderClipsInDay = true) }
        playbackOlderInDayJob?.cancel()
        playbackOlderInDayJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                for (step in 0 until PLAYBACK_BACKFILL_MAX_LOOPS) {
                    val curSnap = _uiState.value
                    if (curSnap.selectedCameras.getOrNull(0)?.camera?.id != camera.id ||
                        curSnap.playbackSelectedDateMs != dayStartMs
                    ) {
                        return@launch
                    }
                    val latestState = getPlaybackTimelineDayCache(camera.id, dayStartMs) ?: break
                    val gap = PlaybackTimelineEngine.findNextUnloadedGap(
                        scannedRanges = latestState.scannedRanges,
                        minMs = dayStartMs,
                        maxMs = dayBoundEndMs
                    ) ?: break

                    val queryToMs = maxOf(gap.startMs, gap.endMs - 1000L)
                    val batchRes = PlaybackTimelineEngine.fetchFlexibleBatch(
                        dayStartMs = dayStartMs,
                        dayEndMs = fullDayEndMs,
                        fromMs = gap.startMs,
                        toMs = queryToMs,
                        batchCount = PLAYBACK_TIMELINE_DAY_COUNT,
                        existingState = latestState
                    ) { qFromMs, qToMs, qChannel, qCount ->
                        fetchSingleChannelVmsVideos(
                            cameraId = camera.id,
                            fromMs = qFromMs,
                            toMs = qToMs,
                            channel = qChannel,
                            batchCount = qCount
                        )
                    }
                    if (!batchRes.isSuccess) {
                        break
                    }

                    val normalizedRange = PlaybackTimeInterval(
                        startMs = batchRes.scannedRange.startMs,
                        endMs = maxOf(batchRes.scannedRange.endMs, gap.endMs)
                    )
                    val mergedState = withContext(Dispatchers.Default) {
                        PlaybackTimelineEngine.mergeVideosIntoDayState(
                            existing = latestState,
                            incoming = batchRes.videos,
                            dayStartMs = dayStartMs,
                            dayEndMs = fullDayEndMs,
                            nowMs = System.currentTimeMillis(),
                            dayBoundEndMs = dayBoundEndMs,
                            newScannedRange = normalizedRange,
                            mainScannedRange = batchRes.mainScannedRange,
                            subScannedRange = batchRes.subScannedRange
                        )
                    }

                    val nextGap = PlaybackTimelineEngine.findNextUnloadedGap(
                        scannedRanges = mergedState.scannedRanges,
                        minMs = dayStartMs,
                        maxMs = dayBoundEndMs
                    )
                    val stalled = nextGap != null && nextGap == gap
                    val committedState = if (stalled) {
                        mergedState.copy(hasOlderClips = false)
                    } else {
                        mergedState
                    }

                    putPlaybackTimelineDayCache(
                        cameraId = camera.id,
                        dayStartMs = dayStartMs,
                        state = committedState
                    )

                    withContext(Dispatchers.Main.immediate) {
                        val cur = _uiState.value
                        if (cur.selectedCameras.getOrNull(0)?.camera?.id != camera.id ||
                            cur.playbackSelectedDateMs != dayStartMs
                        ) {
                            return@withContext
                        }
                        val hasMoreSteps = committedState.hasOlderClips && step + 1 < PLAYBACK_BACKFILL_MAX_LOOPS
                        _uiState.update {
                            it.copy(
                                playbackTimelineClips = committedState.clips,
                                playbackTimelineSegments = committedState.segments,
                                playbackHourBuckets = committedState.hourBuckets,
                                playbackDayHasOlderClips = committedState.hasOlderClips,
                                isLoadingOlderClipsInDay = hasMoreSteps
                            )
                        }
                        val pendingTarget = pendingOlderSeekTargetMs
                        if (pendingTarget != null && committedState.clips.isNotEmpty()) {
                            val reachedTarget = pendingTarget >= committedState.clips.first().startMs || !committedState.hasOlderClips
                            if (reachedTarget) {
                                pendingOlderSeekTargetMs = null
                                val resolved = resolveClipForTimestamp(committedState.clips, pendingTarget)
                                if (resolved != null) {
                                    applyResolvedClipPlayback(
                                        clip = resolved.first,
                                        seekOffsetMs = resolved.second,
                                        cursorEpochMs = resolved.first.startMs + resolved.second,
                                        autoPlay = true
                                    )
                                }
                            }
                        }
                    }

                    if (!committedState.hasOlderClips) {
                        break
                    }
                    delay(PLAYBACK_BACKFILL_STEP_DELAY_MS)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Giữ playbackDayHasOlderClips hiện tại để người dùng có thể nhấn tải lại nếu muốn
            } finally {
                withContext(Dispatchers.Main.immediate) {
                    val cur = _uiState.value
                    if (cur.selectedCameras.getOrNull(0)?.camera?.id == camera.id &&
                        cur.playbackSelectedDateMs == dayStartMs
                    ) {
                        _uiState.update { it.copy(isLoadingOlderClipsInDay = false) }
                    }
                }
            }
        }
    }

    /**
     * Tìm clip chứa [targetMs] bằng tìm kiếm nhị phân O(log N); nếu rơi vào khoảng trống giữa các đoạn,
     * ưu tiên bắt vào clip gần nhất phía trước (trong vòng 20 phút) hoặc clip gần nhất toàn ngày.
     */
    private fun resolveClipForTimestamp(
        clips: List<PlaybackClipInterval>,
        targetMs: Long
    ): Pair<PlaybackClipInterval, Long>? {
        if (clips.isEmpty()) return null
        if (targetMs <= clips.first().startMs) return clips.first() to 0L
        if (targetMs >= clips.last().endMs) {
            val last = clips.last()
            return last to 0L
        }

        var low = 0
        var high = clips.lastIndex
        var candidateIdx = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            val clip = clips[mid]
            when {
                targetMs < clip.startMs -> high = mid - 1
                targetMs > clip.endMs -> {
                    candidateIdx = mid
                    low = mid + 1
                }
                else -> {
                    val offset = (targetMs - clip.startMs).coerceIn(0L, (clip.durationMs - 1000L).coerceAtLeast(0L))
                    return clip to offset
                }
            }
        }

        // targetMs nằm trong khoảng trống giữa clips[candidateIdx] và clips[candidateIdx + 1]
        val prev = clips[candidateIdx]
        val next = clips.getOrNull(candidateIdx + 1)
        if (next != null) {
            val distForward = next.startMs - targetMs
            val distBackward = targetMs - prev.endMs
            if (distForward <= 20 * 60_000L && distForward <= distBackward * 2L) {
                return next to 0L
            }
            return if (distForward <= distBackward) next to 0L else prev to 0L
        }
        return prev to 0L
    }

    fun selectPlaybackVideo(video: VideoModel?) {
        var resolvedVideo: VideoModel? = null
        var resolvedPlaying = false
        _uiState.update { state ->
            if (video == null) {
                resolvedVideo = null
                resolvedPlaying = false
                state.copy(selectedPlaybackVideo = null, isPlaybackPlaying = false)
            } else {
                val current = state.selectedPlaybackVideo
                val isSame = current != null &&
                    current.videoLink == video.videoLink &&
                    current.time == video.time
                if (isSame) {
                    val nextPlaying = !state.isPlaybackPlaying
                    resolvedVideo = current
                    resolvedPlaying = nextPlaying
                    state.copy(isPlaybackPlaying = nextPlaying)
                } else {
                    resolvedVideo = video
                    resolvedPlaying = true
                    state.copy(
                        playbackChannel = PlaybackTimelineEngine.inferClipChannel(video),
                        selectedPlaybackVideo = video,
                        isPlaybackPlaying = true
                    )
                }
            }
        }
        activePlaybackVideo = resolvedVideo
        activePlaybackPlaying = resolvedPlaying
    }

    fun setPlaybackPlaying(isPlaying: Boolean) {
        var resolvedPlaying = false
        _uiState.update { state ->
            if (state.selectedPlaybackVideo == null) {
                resolvedPlaying = false
                if (!state.isPlaybackPlaying) state else state.copy(isPlaybackPlaying = false)
            } else if (state.isPlaybackPlaying == isPlaying) {
                resolvedPlaying = isPlaying
                state
            } else {
                resolvedPlaying = isPlaying
                state.copy(isPlaybackPlaying = isPlaying)
            }
        }
        activePlaybackPlaying = resolvedPlaying
    }

    /**
     * Đồng bộ logic linh hoạt của `PlaybackPage.vue` (khi `playbackSource === 'vms'`):
     * Luôn ưu tiên lấy luồng `main` trước và tự động bù luồng `sub` ở các khoảng thời gian không có `main`.
     * Tuyệt đối không gọi bất kỳ API nào của NVR.
     */
    fun fetchCameraPlaybacks(isBackgroundPrewarm: Boolean = false) {
        val stateSnapshot = _uiState.value
        val dayStartMs = stateSnapshot.playbackSelectedDateMs.takeIf { it > 0L }
            ?: startOfDayMillis(System.currentTimeMillis())
        fetchPlaybackTimelineForDate(
            dayStartMs = dayStartMs,
            isBackgroundPrewarm = isBackgroundPrewarm
        )
    }

    @Suppress("unused")
    private fun fetchCameraPlaybacksLegacy(isBackgroundPrewarm: Boolean = false) {
        val stateSnapshot = _uiState.value
        val camera = stateSnapshot.selectedCameras.getOrNull(0)?.camera ?: return
        val channel = stateSnapshot.playbackChannel
        val filter = stateSnapshot.playbackTimeFilter
        val customStartMs = stateSnapshot.playbackCustomStartMs
        val customEndMs = stateSnapshot.playbackCustomEndMs
        val customRangeFromMs = stateSnapshot.playbackCustomRangeFromMs
        val customRangeToMs = stateSnapshot.playbackCustomRangeToMs

        if (!isBackgroundPrewarm) {
            playbackPrewarmJob?.cancel()
            playbackPrewarmJob = null
        }
        playbackFetchJob?.cancel()
        playbackLoadMoreDaysJob?.cancel()
        for (job in playbackDayJobs.values) job.cancel()
        playbackDayJobs.clear()

        val cached = getPlaybackSessionCache(
            cameraId = camera.id,
            filter = filter,
            channel = channel,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )
        val hasCachedGroups = cached != null && cached.dayGroups.isNotEmpty()

        var resolvedAutoVideo: VideoModel? = null
        var resolvedAutoPlaying = false
        _uiState.update { state ->
            val cachedGroups = if (hasCachedGroups) cached!!.dayGroups else emptyList()
            val shouldAutoSelectFirst = state.cameraStageMode == CameraDetailTab.PLAYBACK &&
                state.selectedPlaybackVideo == null &&
                cachedGroups.isNotEmpty()
            val firstVideo = if (shouldAutoSelectFirst) {
                cachedGroups.firstOrNull { it.videos.isNotEmpty() }?.videos?.firstOrNull()
            } else {
                state.selectedPlaybackVideo
            }
            val nextPlaying = if (shouldAutoSelectFirst && firstVideo != null) true else state.isPlaybackPlaying
            resolvedAutoVideo = firstVideo
            resolvedAutoPlaying = nextPlaying
            state.copy(
                isLoadingPlaybacks = !isBackgroundPrewarm && !hasCachedGroups,
                isLoadingMorePlaybackDays = false,
                hasMorePlaybackDays = if (hasCachedGroups) cached!!.hasMoreDays else false,
                playbackDayGroups = cachedGroups,
                selectedPlaybackVideo = firstVideo,
                isPlaybackPlaying = nextPlaying
            )
        }
        if (_uiState.value.cameraStageMode == CameraDetailTab.PLAYBACK && activePlaybackVideo == null && resolvedAutoVideo != null) {
            activePlaybackVideo = resolvedAutoVideo
            activePlaybackPlaying = resolvedAutoPlaying
        }

        playbackFetchJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val anyBatchSucceeded = fetchPlaybackDaysBatchInternal(
                    cameraId = camera.id,
                    filter = filter,
                    channel = channel,
                    customStartMs = customStartMs,
                    customEndMs = customEndMs,
                    customRangeFromMs = customRangeFromMs,
                    customRangeToMs = customRangeToMs,
                    targetDaysCount = PLAYBACK_DAYS_BATCH,
                    isInitial = true
                )
                if (anyBatchSucceeded) {
                    val activeCamId = _uiState.value.selectedCameras.getOrNull(0)?.camera?.id
                    if (activeCamId == camera.id) {
                        playbackLoadedForCameraId = camera.id
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isLoadingPlaybacks = false,
                        isLoadingMorePlaybackDays = false,
                        hasMorePlaybackDays = if (it.playbackDayGroups.isNotEmpty()) it.hasMorePlaybackDays else false
                    )
                }
            }
        }
    }

    fun loadMorePlaybackDays() {
        val state = _uiState.value
        val camera = state.selectedCameras.getOrNull(0)?.camera ?: return
        if (state.isLoadingPlaybacks || state.isLoadingMorePlaybackDays || !state.hasMorePlaybackDays) return

        playbackLoadMoreDaysJob?.cancel()
        playbackLoadMoreDaysJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isLoadingMorePlaybackDays = true) }
            try {
                fetchPlaybackDaysBatchInternal(
                    cameraId = camera.id,
                    filter = state.playbackTimeFilter,
                    channel = state.playbackChannel,
                    customStartMs = state.playbackCustomStartMs,
                    customEndMs = state.playbackCustomEndMs,
                    customRangeFromMs = state.playbackCustomRangeFromMs,
                    customRangeToMs = state.playbackCustomRangeToMs,
                    targetDaysCount = PLAYBACK_DAYS_BATCH,
                    isInitial = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(isLoadingMorePlaybackDays = false) }
            }
        }
    }

    private suspend fun fetchPlaybackDaysBatchInternal(
        cameraId: Int,
        filter: TimeFilter,
        channel: String,
        customStartMs: Long,
        customEndMs: Long,
        customRangeFromMs: Long,
        customRangeToMs: Long,
        targetDaysCount: Int,
        isInitial: Boolean
    ): Boolean {
        val expectedCustomToken = playbackCustomToken(
            filter = filter,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )
        val (rangeMinMs, rangeMaxMs) = if (isInitial) {
            resolveMonitorTimeRangeMillis(filter, customStartMs, customEndMs, customRangeFromMs, customRangeToMs)
        } else {
            playbackRangeMinMs to playbackRangeMaxMs
        }
        val minDay: Long? = if (isInitial) startOfDayMillis(rangeMinMs) else playbackMinSearchDayMs
        var cursorDayMs: Long? = if (isInitial) startOfDayMillis(rangeMaxMs) else playbackCurrentSearchDayMs

        val accumulatedNewGroups = mutableListOf<PlaybackDayGroup>()
        var anyBatchSucceeded = false
        var firstBatchError: Throwable? = null
        var hasMoreDays = false
        var scanRound = 0
        val maxScanRounds = 4 // Tối đa quét 4 lô (32 ngày) nếu các ngày gần nhất trống

        fun isStillMatchingCurrentState(state: MonitorUiState): Boolean {
            return state.selectedCameras.getOrNull(0)?.camera?.id == cameraId &&
                state.playbackTimeFilter == filter &&
                state.playbackChannel == channel &&
                playbackCustomToken(
                    filter = state.playbackTimeFilter,
                    customStartMs = state.playbackCustomStartMs,
                    customEndMs = state.playbackCustomEndMs,
                    customRangeFromMs = state.playbackCustomRangeFromMs,
                    customRangeToMs = state.playbackCustomRangeToMs
                ) == expectedCustomToken
        }

        while (scanRound < maxScanRounds) {
            scanRound++
            val startCursor = cursorDayMs
            if (startCursor == null || minDay == null || startCursor < minDay) {
                hasMoreDays = false
                break
            }

            val dayMillisList = mutableListOf<Long>()
            val cal = Calendar.getInstance().apply { timeInMillis = startCursor }
            while (cal.timeInMillis >= minDay && dayMillisList.size < targetDaysCount) {
                dayMillisList.add(cal.timeInMillis)
                cal.add(Calendar.DAY_OF_YEAR, -1)
            }

            if (dayMillisList.isEmpty()) {
                cursorDayMs = null
                playbackCurrentSearchDayMs = null
                hasMoreDays = false
                break
            }

            val nextSearchDay = cal.timeInMillis
            val moreDaysAfterRound = nextSearchDay >= minDay

            val fetchedResults = coroutineScope {
                dayMillisList.map { dayStartMs ->
                    async {
                        val dateKey = formatDateKey(dayStartMs)
                        val (labelVi, labelEn) = resolveDayLabels(dateKey, dayStartMs)
                        val dayEndMs = endOfDayMillis(dayStartMs)
                        val fromMs = maxOf(dayStartMs, rangeMinMs)
                        val toMs = minOf(dayEndMs, rangeMaxMs)
                        val fromStr = formatVideoQueryTime(fromMs)
                        val toStr = formatVideoQueryTime(toMs)

                        val result = safeApiCall {
                            monitorRepository.getVideoList(
                                camera = cameraId,
                                count = PLAYBACK_PER_DAY_COUNT,
                                from = fromStr,
                                to = toStr,
                                channel = channel
                            )
                        }
                        val response = result.getOrNull()
                        val rawVideos = if (response?.isSuccessful == true) {
                            response.body().orEmpty()
                        } else {
                            emptyList()
                        }

                        val normalizedVideos = rawVideos.map { normalizeVideoModel(it, streamChannel = channel) }

                        PlaybackDayGroup(
                            dateKey = dateKey,
                            videos = normalizedVideos,
                            hasMore = rawVideos.size >= PLAYBACK_PER_DAY_COUNT,
                            isLoadingMore = false,
                            labelVi = labelVi,
                            labelEn = labelEn
                        ) to result.exceptionOrNull()
                    }
                }.awaitAll()
            }

            if (!isStillMatchingCurrentState(_uiState.value)) return false

            val fetchedGroups = fetchedResults.map { it.first }
            val roundSucceeded = fetchedResults.any { it.second == null }
            if (roundSucceeded) {
                anyBatchSucceeded = true
                cursorDayMs = if (moreDaysAfterRound) nextSearchDay else null
                playbackRangeMinMs = rangeMinMs
                playbackRangeMaxMs = rangeMaxMs
                playbackMinSearchDayMs = minDay
                playbackCurrentSearchDayMs = cursorDayMs
                hasMoreDays = moreDaysAfterRound
            } else {
                // Lỗi mạng tạm thời: KHÔNG tịnh tiến playbackCurrentSearchDayMs để lần thử lại lấy đúng các ngày này
                hasMoreDays = true
            }
            if (firstBatchError == null) {
                firstBatchError = fetchedResults.firstNotNullOfOrNull { it.second }
            }

            if (roundSucceeded) {
                val nonEmpty = fetchedGroups.filter { it.videos.isNotEmpty() }
                accumulatedNewGroups.addAll(nonEmpty)
            }

            // Nếu đã tìm thấy ít nhất 1 ngày có bản ghi, hoặc không còn ngày cũ hơn, hoặc mạng lỗi -> dừng vòng quét
            if (accumulatedNewGroups.isNotEmpty() || !hasMoreDays || !roundSucceeded) {
                break
            }
        }

        if (!isStillMatchingCurrentState(_uiState.value)) return false

        var finalMergedGroups: List<PlaybackDayGroup> = emptyList()
        var committed = false

        withContext(Dispatchers.Main.immediate) {
            if (!isStillMatchingCurrentState(_uiState.value)) return@withContext
            var autoSelectedVideo: VideoModel? = null
            var autoSelectedPlaying = false

            _uiState.update { state ->
                if (!isStillMatchingCurrentState(state)) return@update state
                val merged = if (!anyBatchSucceeded) {
                    state.playbackDayGroups
                } else if (isInitial) {
                    accumulatedNewGroups.distinctBy { it.dateKey }
                } else {
                    val existingByKey = state.playbackDayGroups.associateBy { it.dateKey }.toMutableMap()
                    for (grp in accumulatedNewGroups) {
                        existingByKey[grp.dateKey] = grp
                    }
                    existingByKey.values.sortedByDescending { it.dateKey }
                }
                finalMergedGroups = merged
                committed = true
                val nextHasMoreDays = when {
                    anyBatchSucceeded -> hasMoreDays
                    !isInitial -> true
                    state.playbackDayGroups.isNotEmpty() -> state.hasMorePlaybackDays
                    else -> false
                }
                val shouldAutoSelectFirst = state.cameraStageMode == CameraDetailTab.PLAYBACK &&
                    state.selectedPlaybackVideo == null &&
                    merged.isNotEmpty()
                val firstVideo = if (shouldAutoSelectFirst) {
                    merged.firstOrNull { it.videos.isNotEmpty() }?.videos?.firstOrNull()
                } else {
                    state.selectedPlaybackVideo
                }
                val nextPlaying = if (shouldAutoSelectFirst && firstVideo != null) true else state.isPlaybackPlaying
                autoSelectedVideo = firstVideo
                autoSelectedPlaying = nextPlaying
                state.copy(
                    playbackDayGroups = merged,
                    selectedPlaybackVideo = firstVideo,
                    isPlaybackPlaying = nextPlaying,
                    isLoadingPlaybacks = false,
                    isLoadingMorePlaybackDays = false,
                    hasMorePlaybackDays = nextHasMoreDays,
                    error = if (!anyBatchSucceeded) {
                        firstBatchError?.toUserFriendlyMessage()?.takeIf { it.isNotEmpty() } ?: state.error
                    } else {
                        state.error
                    }
                )
            }
            if (committed &&
                _uiState.value.cameraStageMode == CameraDetailTab.PLAYBACK &&
                activePlaybackVideo == null &&
                autoSelectedVideo != null
            ) {
                activePlaybackVideo = autoSelectedVideo
                activePlaybackPlaying = autoSelectedPlaying
            }
        }

        if (committed && anyBatchSucceeded) {
            putPlaybackSessionCache(
                cameraId = cameraId,
                filter = filter,
                channel = channel,
                customStartMs = customStartMs,
                customEndMs = customEndMs,
                customRangeFromMs = customRangeFromMs,
                customRangeToMs = customRangeToMs,
                dayGroups = finalMergedGroups,
                hasMoreDays = hasMoreDays
            )
            val newVideosForPrefetch = accumulatedNewGroups.flatMap { it.videos }
            prefetchPlaybackThumbnails(cameraId, newVideosForPrefetch)
        }
        return committed && anyBatchSucceeded
    }

    /**
     * Đồng bộ `loadMoreForDay(dateKey)` trong `PlaybackPage.vue` (lines 1047-1177, VMS mode):
     * Lấy mốc thời gian của video cuối cùng trong ngày trừ đi 1 giây làm `to` tiếp theo và gọi `VMS/api/VideoList`.
     */
    fun loadMorePlaybackForDay(dateKey: String) {
        val state = _uiState.value
        val camera = state.selectedCameras.getOrNull(0)?.camera ?: return
        val targetGroup = state.playbackDayGroups.find { it.dateKey == dateKey } ?: return
        if (targetGroup.isLoadingMore || !targetGroup.hasMore || targetGroup.videos.isEmpty()) return

        val lastVideo = targetGroup.videos.last()
        val lastTimeMs = if (lastVideo.epochMillis > 0L) {
            lastVideo.epochMillis
        } else {
            parseVideoQueryTime(lastVideo.time) ?: return
        }
        val dayStartMs = parseDateKeyStartMillis(dateKey) ?: return
        val fromMs = maxOf(dayStartMs, playbackRangeMinMs)
        val nextToMs = (lastTimeMs - 1000L).coerceAtLeast(fromMs)

        val fromStr = formatVideoQueryTime(fromMs)
        val nextToStr = formatVideoQueryTime(nextToMs)
        val channel = state.playbackChannel
        val filter = state.playbackTimeFilter
        val customStartMs = state.playbackCustomStartMs
        val customEndMs = state.playbackCustomEndMs
        val customRangeFromMs = state.playbackCustomRangeFromMs
        val customRangeToMs = state.playbackCustomRangeToMs
        val expectedCustomToken = playbackCustomToken(
            filter = filter,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )

        fun isMatchingPlaybackContext(cur: MonitorUiState): Boolean {
            return cur.selectedCameras.getOrNull(0)?.camera?.id == camera.id &&
                cur.playbackTimeFilter == filter &&
                cur.playbackChannel == channel &&
                playbackCustomToken(
                    filter = cur.playbackTimeFilter,
                    customStartMs = cur.playbackCustomStartMs,
                    customEndMs = cur.playbackCustomEndMs,
                    customRangeFromMs = cur.playbackCustomRangeFromMs,
                    customRangeToMs = cur.playbackCustomRangeToMs
                ) == expectedCustomToken
        }

        _uiState.update { cur ->
            cur.copy(
                playbackDayGroups = cur.playbackDayGroups.map { grp ->
                    if (grp.dateKey == dateKey) grp.copy(isLoadingMore = true) else grp
                }
            )
        }

        playbackDayJobs[dateKey]?.cancel()
        playbackDayJobs[dateKey] = viewModelScope.launch(Dispatchers.IO) {
            try {
                val result = safeApiCall {
                    monitorRepository.getVideoList(
                        camera = camera.id,
                        count = PLAYBACK_PER_DAY_COUNT,
                        from = fromStr,
                        to = nextToStr,
                        channel = channel
                    )
                }
                val response = result.getOrNull()
                if (response == null) {
                    // Lỗi mạng tạm thời: giữ nguyên grp.hasMore, chỉ tắt isLoadingMore và không ghi đè cache
                    _uiState.update { cur ->
                        if (!isMatchingPlaybackContext(cur)) return@update cur
                        cur.copy(
                            playbackDayGroups = cur.playbackDayGroups.map { grp ->
                                if (grp.dateKey == dateKey) grp.copy(isLoadingMore = false) else grp
                            },
                            error = result.exceptionOrNull()?.toUserFriendlyMessage()?.takeIf { it.isNotEmpty() } ?: cur.error
                        )
                    }
                    return@launch
                }

                val rawVideos = response.body().orEmpty()
                val newVideos = rawVideos.map { normalizeVideoModel(it, streamChannel = channel) }

                var updatedGroups: List<PlaybackDayGroup>? = null
                var latestHasMoreDays = false
                _uiState.update { cur ->
                    if (!isMatchingPlaybackContext(cur)) return@update cur
                    val nextGroups = cur.playbackDayGroups.map { grp ->
                        if (grp.dateKey != dateKey) {
                            grp
                        } else {
                            val combined = (grp.videos + newVideos).distinctBy {
                                it.videoLink.ifEmpty { it.time }
                            }
                            grp.copy(
                                videos = combined,
                                hasMore = rawVideos.size >= PLAYBACK_PER_DAY_COUNT && combined.size > grp.videos.size,
                                isLoadingMore = false
                            )
                        }
                    }
                    updatedGroups = nextGroups
                    latestHasMoreDays = cur.hasMorePlaybackDays
                    cur.copy(playbackDayGroups = nextGroups)
                }

                val committedGroups = updatedGroups
                if (committedGroups != null) {
                    putPlaybackSessionCache(
                        cameraId = camera.id,
                        filter = filter,
                        channel = channel,
                        customStartMs = customStartMs,
                        customEndMs = customEndMs,
                        customRangeFromMs = customRangeFromMs,
                        customRangeToMs = customRangeToMs,
                        dayGroups = committedGroups,
                        hasMoreDays = latestHasMoreDays
                    )
                    prefetchPlaybackThumbnails(camera.id, newVideos)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { cur ->
                    if (!isMatchingPlaybackContext(cur)) return@update cur
                    cur.copy(
                        playbackDayGroups = cur.playbackDayGroups.map { grp ->
                            if (grp.dateKey == dateKey) grp.copy(isLoadingMore = false) else grp
                        }
                    )
                }
            }
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Sự kiện theo UUID của Camera đang chọn (`GET Data/api/Data?cameraUUID=...`)
    // ---------------------------------------------------------------------------------------------

    fun applyCameraEventFilters(filter: TimeFilter, aiType: String?) {
        cameraEventPrewarmJob?.cancel()
        cameraEventPrewarmJob = null
        val prevState = _uiState.value
        val customStartMs = if (filter == TimeFilter.CUSTOM_DATE) TimeFilter.customDateStartMs else prevState.cameraEventCustomStartMs
        val customEndMs = if (filter == TimeFilter.CUSTOM_DATE) TimeFilter.customDateEndMs else prevState.cameraEventCustomEndMs
        val customRangeFromMs = if (filter == TimeFilter.CUSTOM_RANGE) TimeFilter.customRangeFromMs else prevState.cameraEventCustomRangeFromMs
        val customRangeToMs = if (filter == TimeFilter.CUSTOM_RANGE) TimeFilter.customRangeToMs else prevState.cameraEventCustomRangeToMs
        _uiState.update {
            it.copy(
                cameraEventTimeFilter = filter,
                cameraEventCustomStartMs = customStartMs,
                cameraEventCustomEndMs = customEndMs,
                cameraEventCustomRangeFromMs = customRangeFromMs,
                cameraEventCustomRangeToMs = customRangeToMs,
                cameraEventAiType = aiType,
                isRefreshingCameraEvents = false
            )
        }
        fetchCameraEvents(isUserRefresh = false)
    }

    fun resetCameraEventFilters() {
        applyCameraEventFilters(filter = TimeFilter.TODAY, aiType = null)
    }

    fun refreshCameraEvents() {
        cameraEventPrewarmJob?.cancel()
        cameraEventPrewarmJob = null
        _uiState.update { it.copy(isRefreshingCameraEvents = true) }
        fetchCameraEvents(isUserRefresh = true)
    }

    fun cacheClickedCameraEvent(event: EventData) {
        val cameras = treeIndex.allCameras.map { it.camera }
        val services = aiServices.ifEmpty { monitorRepository.getAiServicesInMemory() }
        monitorRepository.cacheClickedCameraEvent(
            event = event,
            cameras = cameras,
            aiServices = services
        )
    }

    fun fetchCameraEvents(isUserRefresh: Boolean = false, isBackgroundPrewarm: Boolean = false) {
        val state = _uiState.value
        val camera = state.selectedCameras.getOrNull(0)?.camera ?: return
        val cameraUuid = camera.extra?.uuid?.trim().orEmpty()

        if (!isBackgroundPrewarm) {
            cameraEventPrewarmJob?.cancel()
            cameraEventPrewarmJob = null
        }
        cameraEventFetchJob?.cancel()
        cameraEventPaginateJob?.cancel()
        lastCameraEventRawId = null
        lastCameraEventRawIdByType = emptyMap()
        exhaustedCameraEventTypes = emptySet()
        effectiveCameraUnfilteredTypes = emptyList()

        // Nếu camera chưa có UUID thì không gọi API sự kiện (tránh trả về sự kiện của toàn bộ camera)
        if (cameraUuid.isEmpty()) {
            eventsLoadedForCameraId = camera.id
            _uiState.update {
                it.copy(
                    cameraEvents = emptyList(),
                    isLoadingCameraEvents = false,
                    isRefreshingCameraEvents = false,
                    isPaginatingCameraEvents = false,
                    hasMoreCameraEvents = false
                )
            }
            return
        }

        val filter = state.cameraEventTimeFilter
        val aiType = state.cameraEventAiType
        val customStartMs = state.cameraEventCustomStartMs
        val customEndMs = state.cameraEventCustomEndMs
        val customRangeFromMs = state.cameraEventCustomRangeFromMs
        val customRangeToMs = state.cameraEventCustomRangeToMs
        val expectedCustomToken = playbackCustomToken(
            filter = filter,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )

        fun isMatchingEventContext(cur: MonitorUiState): Boolean {
            return cur.selectedCameras.getOrNull(0)?.camera?.id == camera.id &&
                cur.cameraEventTimeFilter == filter &&
                cur.cameraEventAiType == aiType &&
                playbackCustomToken(
                    filter = cur.cameraEventTimeFilter,
                    customStartMs = cur.cameraEventCustomStartMs,
                    customEndMs = cur.cameraEventCustomEndMs,
                    customRangeFromMs = cur.cameraEventCustomRangeFromMs,
                    customRangeToMs = cur.cameraEventCustomRangeToMs
                ) == expectedCustomToken
        }

        if (!isBackgroundPrewarm) {
            _uiState.update {
                it.copy(
                    isLoadingCameraEvents = !isUserRefresh,
                    isPaginatingCameraEvents = false,
                    hasMoreCameraEvents = true
                )
            }
        }

        cameraEventFetchJob = viewModelScope.launch(Dispatchers.IO) {
            try {
                val (fromMs, toMs) = resolveMonitorTimeRangeMillis(
                    filter = filter,
                    customStartMs = customStartMs,
                    customEndMs = customEndMs,
                    customRangeFromMs = customRangeFromMs,
                    customRangeToMs = customRangeToMs
                )
                val fromSec = fromMs / 1000
                val toSec = toMs / 1000
                val resolvedTypes = resolveApiEventTypes(aiType)

                var batchResult = fetchPermittedCameraEventBatch(
                    startLastId = null,
                    fromSec = fromSec,
                    toSec = toSec,
                    cameraUuid = cameraUuid,
                    resolvedTypes = resolvedTypes
                )
                if (aiType.isNullOrBlank() &&
                    batchResult.apiSucceeded &&
                    !batchResult.reachedEnd &&
                    batchResult.events.size < EVENT_PAGE_TARGET_COUNT
                ) {
                    val fallbackTypes = resolveAllPermittedApiEventTypes()
                    if (fallbackTypes.isNotEmpty()) {
                        effectiveCameraUnfilteredTypes = fallbackTypes
                        val typedBatch = fetchPermittedCameraEventBatch(
                            startLastId = null,
                            fromSec = fromSec,
                            toSec = toSec,
                            cameraUuid = cameraUuid,
                            resolvedTypes = fallbackTypes
                        )
                        if (typedBatch.apiSucceeded || typedBatch.events.isNotEmpty()) {
                            val merged = (batchResult.events + typedBatch.events)
                                .distinctBy { it.uniqueKey() }
                                .sortedWith(EventDescendingComparator)
                            batchResult = typedBatch.copy(
                                events = merged,
                                lastRawId = if (fallbackTypes.size <= 1) typedBatch.lastRawId else merged.lastOrNull()?.id
                            )
                        }
                    }
                }
                val events = batchResult.events
                val nextLastId = batchResult.lastRawId
                val hasMore = batchResult.hasMore

                if (!isMatchingEventContext(_uiState.value)) return@launch

                if (batchResult.apiSucceeded) {
                    lastCameraEventRawId = nextLastId
                    lastCameraEventRawIdByType = batchResult.lastRawIdByType
                    exhaustedCameraEventTypes = batchResult.exhaustedTypes
                    eventsLoadedForCameraId = camera.id
                }

                if (events.isNotEmpty()) {
                    monitorRepository.cacheInMemory(
                        events = events,
                        cameras = treeIndex.allCameras.map { it.camera },
                        aiServices = aiServices
                    )
                }

                _uiState.update {
                    if (!isMatchingEventContext(it)) return@update it
                    it.copy(
                        cameraEvents = if (batchResult.apiSucceeded || events.isNotEmpty()) events else it.cameraEvents,
                        isLoadingCameraEvents = false,
                        isRefreshingCameraEvents = false,
                        isPaginatingCameraEvents = false,
                        hasMoreCameraEvents = if (batchResult.apiSucceeded) {
                            hasMore
                        } else if (it.cameraEvents.isNotEmpty()) {
                            it.hasMoreCameraEvents
                        } else {
                            false
                        },
                        error = if (!isBackgroundPrewarm) {
                            batchResult.firstError?.toUserFriendlyMessage()?.takeIf { msg -> msg.isNotEmpty() } ?: it.error
                        } else {
                            it.error
                        }
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (UserSession.accessToken.isEmpty()) return@launch
                _uiState.update {
                    if (!isMatchingEventContext(it)) return@update it
                    it.copy(
                        isLoadingCameraEvents = false,
                        isRefreshingCameraEvents = false,
                        isPaginatingCameraEvents = false,
                        hasMoreCameraEvents = if (it.cameraEvents.isNotEmpty()) it.hasMoreCameraEvents else false,
                        error = if (!isBackgroundPrewarm) {
                            e.toUserFriendlyMessage().takeIf { msg -> msg.isNotEmpty() }
                        } else {
                            it.error
                        }
                    )
                }
            }
        }
    }

    fun loadMoreCameraEvents() {
        if (cameraEventFetchJob?.isActive == true) return
        val state = _uiState.value
        val camera = state.selectedCameras.getOrNull(0)?.camera ?: return
        val cameraUuid = camera.extra?.uuid?.trim().orEmpty()
        if (cameraUuid.isEmpty()) return
        if (state.isLoadingCameraEvents || state.isPaginatingCameraEvents || !state.hasMoreCameraEvents || state.cameraEvents.isEmpty()) return

        val filter = state.cameraEventTimeFilter
        val aiType = state.cameraEventAiType
        val customStartMs = state.cameraEventCustomStartMs
        val customEndMs = state.cameraEventCustomEndMs
        val customRangeFromMs = state.cameraEventCustomRangeFromMs
        val customRangeToMs = state.cameraEventCustomRangeToMs
        val expectedCustomToken = playbackCustomToken(
            filter = filter,
            customStartMs = customStartMs,
            customEndMs = customEndMs,
            customRangeFromMs = customRangeFromMs,
            customRangeToMs = customRangeToMs
        )

        fun isMatchingEventContext(cur: MonitorUiState): Boolean {
            return cur.selectedCameras.getOrNull(0)?.camera?.id == camera.id &&
                cur.cameraEventTimeFilter == filter &&
                cur.cameraEventAiType == aiType &&
                playbackCustomToken(
                    filter = cur.cameraEventTimeFilter,
                    customStartMs = cur.cameraEventCustomStartMs,
                    customEndMs = cur.cameraEventCustomEndMs,
                    customRangeFromMs = cur.cameraEventCustomRangeFromMs,
                    customRangeToMs = cur.cameraEventCustomRangeToMs
                ) == expectedCustomToken
        }

        cameraEventPaginateJob?.cancel()
        cameraEventPaginateJob = viewModelScope.launch(Dispatchers.IO) {
            _uiState.update { it.copy(isPaginatingCameraEvents = true) }
            try {
                val resolvedTypes = resolveApiEventTypes(aiType)
                    .ifEmpty { effectiveCameraUnfilteredTypes }
                val startId: Int? = if (resolvedTypes.size <= 1) {
                    val sid = lastCameraEventRawId ?: state.cameraEvents.lastOrNull()?.id
                    if (sid == null) {
                        _uiState.update { it.copy(isPaginatingCameraEvents = false, hasMoreCameraEvents = false) }
                        return@launch
                    }
                    sid
                } else {
                    if (resolvedTypes.all { it in exhaustedCameraEventTypes }) {
                        _uiState.update { it.copy(isPaginatingCameraEvents = false, hasMoreCameraEvents = false) }
                        return@launch
                    }
                    null
                }
                val (fromMs, toMs) = resolveMonitorTimeRangeMillis(
                    filter = filter,
                    customStartMs = customStartMs,
                    customEndMs = customEndMs,
                    customRangeFromMs = customRangeFromMs,
                    customRangeToMs = customRangeToMs
                )
                val batchResult = fetchPermittedCameraEventBatch(
                    startLastId = startId,
                    fromSec = fromMs / 1000,
                    toSec = toMs / 1000,
                    cameraUuid = cameraUuid,
                    resolvedTypes = resolvedTypes,
                    startLastIdByType = lastCameraEventRawIdByType,
                    currentExhaustedTypes = exhaustedCameraEventTypes,
                    isLoadMore = true
                )
                val newEvents = batchResult.events
                val nextLastId = batchResult.lastRawId
                val hasMore = batchResult.hasMore

                if (!isMatchingEventContext(_uiState.value)) return@launch

                if (batchResult.apiSucceeded) {
                    lastCameraEventRawId = nextLastId
                    lastCameraEventRawIdByType = batchResult.lastRawIdByType
                    exhaustedCameraEventTypes = batchResult.exhaustedTypes
                }
                if (newEvents.isNotEmpty()) {
                    monitorRepository.cacheInMemory(events = newEvents)
                }

                _uiState.update { cur ->
                    if (!isMatchingEventContext(cur)) return@update cur
                    val merged = (cur.cameraEvents + newEvents)
                        .distinctBy { ev -> ev.uniqueKey() }
                        .let { list -> if (resolvedTypes.size > 1) list.sortedWith(EventDescendingComparator) else list }
                    cur.copy(
                        isPaginatingCameraEvents = false,
                        cameraEvents = merged,
                        hasMoreCameraEvents = if (batchResult.apiSucceeded) {
                            hasMore && (merged.size > cur.cameraEvents.size || (!batchResult.reachedEnd && nextLastId != startId))
                        } else {
                            cur.hasMoreCameraEvents
                        },
                        error = batchResult.firstError?.toUserFriendlyMessage()?.takeIf { msg -> msg.isNotEmpty() } ?: cur.error
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (UserSession.accessToken.isEmpty()) return@launch
                _uiState.update {
                    if (!isMatchingEventContext(it)) return@update it
                    it.copy(
                        isPaginatingCameraEvents = false,
                        error = e.toUserFriendlyMessage().takeIf { msg -> msg.isNotEmpty() }
                    )
                }
            }
        }
    }

    private data class CameraEventBatchResult(
        val events: List<EventData>,
        val lastRawId: Int?,
        val lastRawIdByType: Map<String, Int?> = emptyMap(),
        val exhaustedTypes: Set<String> = emptySet(),
        val hasMore: Boolean,
        val reachedEnd: Boolean = true,
        val apiSucceeded: Boolean,
        val firstError: Throwable? = null
    )

    private suspend fun fetchSingleTypeCameraEventBatch(
        startLastId: Int?,
        fromSec: Long,
        toSec: Long,
        cameraUuid: String,
        resolvedType: String?
    ): CameraEventBatchResult {
        if (!UserPermissionManager.canAccessEvents()) {
            return CameraEventBatchResult(
                events = emptyList(),
                lastRawId = startLastId,
                hasMore = false,
                reachedEnd = true,
                apiSucceeded = true
            )
        }
        val validData = mutableListOf<EventData>()
        val seenKeys = mutableSetOf<String>()
        var currentLastId = startLastId
        var attempts = 0
        var reachedEnd = false
        var anySuccessful = false
        var failedOnRetryAttempt = false
        var firstError: Throwable? = null

        val allCameras = rawCameraList.ifEmpty { monitorRepository.getCamerasInMemory() }
        val canUseFastFirstBatch = resolvedType != null ||
            (!UserPermissionManager.isCustomAiEventPermission() && !AiTypeHelper.isProjectModuleRestricted)

        while (attempts < EVENT_MAX_BATCH_ATTEMPTS) {
            attempts++
            val requestBatchSize = if (attempts == 1 && canUseFastFirstBatch) 25 else EVENT_RAW_BATCH_SIZE
            val result = safeApiCall {
                monitorRepository.getEventDataList(
                    lastId = currentLastId,
                    count = requestBatchSize,
                    from = fromSec,
                    to = toSec,
                    serviceId = null,
                    cameraUUID = cameraUuid,
                    type = resolvedType
                )
            }
            val response = result.getOrNull()
            if (response == null) {
                if (firstError == null) firstError = result.exceptionOrNull()
                if (attempts >= 2) {
                    failedOnRetryAttempt = true
                }
                break
            }
            anySuccessful = true

            val batchData = response.body().orEmpty()
            if (batchData.isEmpty()) {
                reachedEnd = true
                break
            }

            val inRangeEvents = batchData.filter { it.isWithinTimeRangeSeconds(fromSec, toSec) }
            val permittedEvents = UserPermissionManager.filterEventsByPermissions(inRangeEvents, allCameras)
            for (ev in permittedEvents) {
                if (seenKeys.add(ev.uniqueKey())) {
                    validData.add(ev)
                }
            }

            val allOlderThanFrom = batchData.all { it.time > 0.0 && eventTimeToSeconds(it.time) < fromSec }
            if (allOlderThanFrom) {
                reachedEnd = true
                break
            }

            val lastItem = batchData.lastOrNull()
            if (lastItem == null || lastItem.id <= 0 || lastItem.id == currentLastId) {
                reachedEnd = true
                break
            }
            currentLastId = lastItem.id

            if (batchData.size < requestBatchSize) {
                reachedEnd = true
                break
            }
            if (validData.size >= EVENT_PAGE_TARGET_COUNT) {
                break
            }
        }

        val hasMore = !reachedEnd && (validData.isNotEmpty() || failedOnRetryAttempt)
        return CameraEventBatchResult(
            events = validData,
            lastRawId = currentLastId,
            hasMore = hasMore,
            reachedEnd = reachedEnd,
            apiSucceeded = anySuccessful,
            firstError = if (anySuccessful) null else firstError
        )
    }

    private suspend fun fetchPermittedCameraEventBatch(
        startLastId: Int?,
        fromSec: Long,
        toSec: Long,
        cameraUuid: String,
        resolvedTypes: List<String>,
        startLastIdByType: Map<String, Int?> = emptyMap(),
        currentExhaustedTypes: Set<String> = emptySet(),
        isLoadMore: Boolean = false
    ): CameraEventBatchResult = coroutineScope {
        if (!UserPermissionManager.canAccessEvents()) {
            return@coroutineScope CameraEventBatchResult(
                events = emptyList(),
                lastRawId = startLastId,
                hasMore = false,
                reachedEnd = true,
                apiSucceeded = true
            )
        }
        if (resolvedTypes.size <= 1) {
            return@coroutineScope fetchSingleTypeCameraEventBatch(
                startLastId = startLastId,
                fromSec = fromSec,
                toSec = toSec,
                cameraUuid = cameraUuid,
                resolvedType = resolvedTypes.firstOrNull()
            )
        }
        val typesToQuery = if (isLoadMore) {
            resolvedTypes.filter { it !in currentExhaustedTypes }
        } else {
            resolvedTypes
        }
        if (typesToQuery.isEmpty()) {
            return@coroutineScope CameraEventBatchResult(
                events = emptyList(),
                lastRawId = null,
                lastRawIdByType = startLastIdByType,
                exhaustedTypes = currentExhaustedTypes,
                hasMore = false,
                reachedEnd = true,
                apiSucceeded = true
            )
        }

        val semaphore = Semaphore(10)
        val subResults = typesToQuery.map { type ->
            async {
                semaphore.withPermit {
                    type to fetchSingleTypeCameraEventBatch(
                        startLastId = if (isLoadMore) startLastIdByType[type] else null,
                        fromSec = fromSec,
                        toSec = toSec,
                        cameraUuid = cameraUuid,
                        resolvedType = type
                    )
                }
            }
        }.awaitAll()

        val nextCursors = LinkedHashMap<String, Int?>(startLastIdByType)
        val nextExhausted = HashSet<String>(if (isLoadMore) currentExhaustedTypes else emptySet())
        var anySucceeded = false
        var firstError: Throwable? = null
        val combined = ArrayList<EventData>()

        for ((type, sub) in subResults) {
            if (sub.apiSucceeded) {
                anySucceeded = true
                nextCursors[type] = sub.lastRawId
                if (!sub.hasMore) {
                    nextExhausted.add(type)
                } else {
                    nextExhausted.remove(type)
                }
            } else if (firstError == null && sub.firstError != null) {
                firstError = sub.firstError
            }
            combined.addAll(sub.events)
        }

        val mergedEvents = combined
            .distinctBy { it.uniqueKey() }
            .sortedWith(EventDescendingComparator)
        val hasMore = resolvedTypes.any { it !in nextExhausted } &&
            (mergedEvents.isNotEmpty() || subResults.any { (_, sub) -> !sub.reachedEnd })

        CameraEventBatchResult(
            events = mergedEvents,
            lastRawId = mergedEvents.lastOrNull()?.id,
            lastRawIdByType = nextCursors,
            exhaustedTypes = nextExhausted,
            hasMore = hasMore,
            reachedEnd = !hasMore,
            apiSucceeded = anySucceeded,
            firstError = if (anySucceeded) null else firstError
        )
    }

    private suspend fun processRealtimeCameraEvents(mayLagDbCommit: Boolean) {
        try {
            if (!UserPermissionManager.canAccessEvents()) return
            val state = _uiState.value
            val camera = state.selectedCameras.getOrNull(0)?.camera ?: return
            val cameraUuid = camera.extra?.uuid?.trim().orEmpty()
            if (cameraUuid.isEmpty() || state.cameraEventTimeFilter != TimeFilter.TODAY) return

            val (fromMs, toMs) = TimeFilter.resolveTimeRangeMillis(TimeFilter.TODAY)
            val fromSec = fromMs / 1000
            val toSec = toMs / 1000
            val resolvedTypes = resolveApiEventTypes(state.cameraEventAiType)
                .ifEmpty { effectiveCameraUnfilteredTypes }
            val prevMaxId = state.cameraEvents.maxOfOrNull { it.id } ?: 0

            var batch = fetchPermittedCameraEventBatch(
                startLastId = null,
                fromSec = fromSec,
                toSec = toSec,
                cameraUuid = cameraUuid,
                resolvedTypes = resolvedTypes
            )
            val firstMaxId = batch.events.maxOfOrNull { it.id } ?: 0
            if (mayLagDbCommit && firstMaxId <= prevMaxId) {
                delay(650L)
                val curAfter = _uiState.value
                if (!isMonitorTabActive ||
                    curAfter.selectedCameras.getOrNull(0)?.camera?.id != camera.id ||
                    curAfter.cameraDetailTab != CameraDetailTab.EVENTS ||
                    curAfter.cameraEventTimeFilter != TimeFilter.TODAY ||
                    curAfter.cameraEventAiType != state.cameraEventAiType
                ) {
                    return
                }
                val retry = fetchPermittedCameraEventBatch(
                    startLastId = null,
                    fromSec = fromSec,
                    toSec = toSec,
                    cameraUuid = cameraUuid,
                    resolvedTypes = resolvedTypes
                )
                if (retry.apiSucceeded) {
                    batch = retry
                }
            }

            if (batch.events.isNotEmpty()) {
                val curCheck = _uiState.value
                if (curCheck.selectedCameras.getOrNull(0)?.camera?.id != camera.id ||
                    curCheck.cameraEventTimeFilter != state.cameraEventTimeFilter ||
                    curCheck.cameraEventAiType != state.cameraEventAiType
                ) {
                    return
                }
                monitorRepository.cacheInMemory(events = batch.events)
                _uiState.update { cur ->
                    val mergedRaw = (batch.events + cur.cameraEvents.filter { it.isWithinTimeRangeSeconds(fromSec, toSec) })
                        .distinctBy { it.uniqueKey() }
                        .sortedWith(EventDescendingComparator)
                    val shouldCap = !cur.isPaginatingCameraEvents && mergedRaw.size > MAX_REALTIME_CAMERA_EVENTS
                    val merged = if (shouldCap) mergedRaw.take(MAX_REALTIME_CAMERA_EVENTS) else mergedRaw
                    if (merged == cur.cameraEvents) {
                        cur
                    } else {
                        cur.copy(
                            cameraEvents = merged,
                            hasMoreCameraEvents = cur.hasMoreCameraEvents || shouldCap
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }
}
