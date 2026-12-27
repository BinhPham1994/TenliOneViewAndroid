package com.tenli.oneview.ui.features.home

import androidx.compose.runtime.Immutable
import com.tenli.oneview.model.network.AIServiceModel
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.VmsCountOverviewModel
import com.tenli.oneview.model.network.VmsEventCountByTypeModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Mốc thời gian tùy chỉnh của một màn hình, truyền kèm khi điều hướng sang tab Sự kiện
 * để tab đích hiển thị đúng ngày/khoảng mà người dùng đang xem (không phụ thuộc biến toàn cục [TimeFilter]).
 */
@Immutable
data class CustomTimeBounds(
    val dateStartMs: Long,
    val dateEndMs: Long,
    val rangeFromMs: Long,
    val rangeToMs: Long
)

enum class TimeFilter(val title: String, val titleEn: String = title) {
    TODAY("Hôm nay", "Today"),
    YESTERDAY("Hôm qua", "Yesterday"),
    LAST_7_DAYS("7 ngày qua", "Last 7 days"),
    CUSTOM_DATE("Tùy chọn ngày", "Select date"),
    CUSTOM_RANGE("Tùy chỉnh", "Custom");

    companion object {
        private val dateFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
        }
        private val dateTimeFormatThreadLocal = object : ThreadLocal<SimpleDateFormat>() {
            override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
        }

        @Volatile
        var customDateStartMs: Long = run {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        }

        @Volatile
        var customDateEndMs: Long = run {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            cal.timeInMillis
        }

        @Volatile
        var customRangeFromMs: Long = System.currentTimeMillis() - 24L * 3600L * 1000L

        @Volatile
        var customRangeToMs: Long = System.currentTimeMillis()

        fun dayBounds(dayMillis: Long): Pair<Long, Long> {
            val cal = Calendar.getInstance().apply { timeInMillis = dayMillis }
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val start = cal.timeInMillis
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            return start to cal.timeInMillis
        }

        fun setCustomDate(dayMillis: Long) {
            val (start, end) = dayBounds(dayMillis)
            customDateStartMs = start
            customDateEndMs = end
        }

        fun setCustomRange(fromMillis: Long, toMillis: Long) {
            if (fromMillis <= toMillis) {
                customRangeFromMs = fromMillis
                customRangeToMs = toMillis
            } else {
                customRangeFromMs = toMillis
                customRangeToMs = fromMillis
            }
        }

        fun resetToToday() {
            val now = System.currentTimeMillis()
            val (start, end) = dayBounds(now)
            customDateStartMs = start
            customDateEndMs = end
            customRangeFromMs = now - 24L * 3600L * 1000L
            customRangeToMs = now
        }

        fun cacheKeyToken(
            filter: TimeFilter,
            customDateStartMs: Long = TimeFilter.customDateStartMs,
            customDateEndMs: Long = TimeFilter.customDateEndMs,
            customRangeFromMs: Long = TimeFilter.customRangeFromMs,
            customRangeToMs: Long = TimeFilter.customRangeToMs
        ): String {
            return when (filter) {
                CUSTOM_DATE -> "${filter.name}_${customDateStartMs}_${customDateEndMs}"
                CUSTOM_RANGE -> "${filter.name}_${customRangeFromMs}_${customRangeToMs}"
                else -> filter.name
            }
        }

        fun getDateRange(
            filter: TimeFilter,
            customDateStartMs: Long = TimeFilter.customDateStartMs,
            customDateEndMs: Long = TimeFilter.customDateEndMs,
            customRangeFromMs: Long = TimeFilter.customRangeFromMs,
            customRangeToMs: Long = TimeFilter.customRangeToMs
        ): Pair<Long, Long> {
            val calendar = Calendar.getInstance()
            return when (filter) {
                TODAY -> {
                    calendar.set(Calendar.HOUR_OF_DAY, 0)
                    calendar.set(Calendar.MINUTE, 0)
                    calendar.set(Calendar.SECOND, 0)
                    calendar.set(Calendar.MILLISECOND, 0)
                    val fromTime = calendar.timeInMillis
                    calendar.set(Calendar.HOUR_OF_DAY, 23)
                    calendar.set(Calendar.MINUTE, 59)
                    calendar.set(Calendar.SECOND, 59)
                    calendar.set(Calendar.MILLISECOND, 999)
                    Pair(fromTime, calendar.timeInMillis)
                }
                YESTERDAY -> {
                    calendar.set(Calendar.HOUR_OF_DAY, 0)
                    calendar.set(Calendar.MINUTE, 0)
                    calendar.set(Calendar.SECOND, 0)
                    calendar.set(Calendar.MILLISECOND, 0)
                    val toTime = calendar.timeInMillis - 1
                    calendar.add(Calendar.DAY_OF_YEAR, -1)
                    Pair(calendar.timeInMillis, toTime)
                }
                LAST_7_DAYS -> {
                    calendar.set(Calendar.HOUR_OF_DAY, 23)
                    calendar.set(Calendar.MINUTE, 59)
                    calendar.set(Calendar.SECOND, 59)
                    calendar.set(Calendar.MILLISECOND, 999)
                    val toTime = calendar.timeInMillis
                    calendar.add(Calendar.DAY_OF_YEAR, -7)
                    calendar.set(Calendar.HOUR_OF_DAY, 0)
                    calendar.set(Calendar.MINUTE, 0)
                    calendar.set(Calendar.SECOND, 0)
                    calendar.set(Calendar.MILLISECOND, 0)
                    Pair(calendar.timeInMillis, toTime)
                }
                CUSTOM_DATE -> Pair(customDateStartMs, customDateEndMs)
                CUSTOM_RANGE -> Pair(customRangeFromMs, customRangeToMs)
            }
        }

        fun resolveTimeRangeMillis(filter: TimeFilter): Pair<Long, Long> =
            getDateRange(filter)

        fun formatDisplayLabel(
            filter: TimeFilter,
            isEn: Boolean,
            customDateStartMs: Long = TimeFilter.customDateStartMs,
            customRangeFromMs: Long = TimeFilter.customRangeFromMs,
            customRangeToMs: Long = TimeFilter.customRangeToMs
        ): String {
            return when (filter) {
                TODAY -> if (isEn) TODAY.titleEn else TODAY.title
                YESTERDAY -> if (isEn) YESTERDAY.titleEn else YESTERDAY.title
                LAST_7_DAYS -> if (isEn) LAST_7_DAYS.titleEn else LAST_7_DAYS.title
                CUSTOM_DATE -> {
                    val prefix = if (isEn) CUSTOM_DATE.titleEn else CUSTOM_DATE.title
                    val dateFmt = dateFormatThreadLocal.get()!!
                    "$prefix (${dateFmt.format(Date(customDateStartMs))})"
                }
                CUSTOM_RANGE -> {
                    val dateTimeFmt = dateTimeFormatThreadLocal.get()!!
                    "${dateTimeFmt.format(Date(customRangeFromMs))} - ${dateTimeFmt.format(Date(customRangeToMs))}"
                }
            }
        }
    }
}

@Immutable
data class HomeAiDistributionItem(
    val filterSensorType: String,
    val labelVi: String,
    val labelEn: String,
    val count: Long,
    val percentage: Float
)

@Immutable
data class HomeUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val selectedFilter: TimeFilter = TimeFilter.TODAY,
    val selectedServiceId: Int? = null,
    val customDateStartMs: Long = TimeFilter.customDateStartMs,
    val customDateEndMs: Long = TimeFilter.customDateEndMs,
    val customRangeFromMs: Long = TimeFilter.customRangeFromMs,
    val customRangeToMs: Long = TimeFilter.customRangeToMs,
    val overviewStats: List<VmsCountOverviewModel> = emptyList(),
    val eventsByType: List<VmsEventCountByTypeModel> = emptyList(),
    val hasLoadedEventsByType: Boolean = false,
    val aiDistribution: List<HomeAiDistributionItem> = emptyList(),
    val aiModuleEvents: Map<String, List<EventData>> = emptyMap(),
    val loadingAiModuleTypes: Set<String> = emptySet(),
    val cameraList: List<CameraModel> = emptyList(),
    val offlineCameraIds: Set<Int> = emptySet(),
    val favoriteCameraIds: Set<Int> = emptySet(),
    val cameraSnapshots: Map<Int, String> = emptyMap(),
    val aiServices: List<AIServiceModel> = emptyList(),
    val recentEvents: List<EventData> = emptyList(),
    val totalDetectionsCount: Long = 0L,
    val totalCamerasCount: Int = 0,
    val onlineCamerasCount: Int = 0,
    val recordingCamerasCount: Int = 0,
    val runningAiTasks: Int = 0,
    val totalAiTasks: Int = 0,
    val error: String? = null
)
