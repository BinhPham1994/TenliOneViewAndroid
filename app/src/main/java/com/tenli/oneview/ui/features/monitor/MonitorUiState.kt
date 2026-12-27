package com.tenli.oneview.ui.features.monitor

import androidx.compose.runtime.Immutable
import com.tenli.oneview.model.network.CameraGroupModel
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.VMSServiceModel
import com.tenli.oneview.model.network.VideoModel
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.features.main.CameraDetailTab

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
    val isLiveCameraOriginalRatio: Boolean = false,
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
    val isLoadingPlaybacks: Boolean = false,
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
    /** Bộ đếm đánh thức hiệu ứng phân trang khi initialFetch xong hoặc cursor tiến lên mà số item chưa tăng. */
    val cameraEventsPaginationVersion: Int = 0,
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
