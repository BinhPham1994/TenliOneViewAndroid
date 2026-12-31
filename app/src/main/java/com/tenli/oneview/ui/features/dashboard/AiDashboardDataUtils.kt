package com.tenli.oneview.ui.features.dashboard

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.tenli.oneview.model.network.BsProfileGroupModel
import com.tenli.oneview.model.network.BsProfileModel
import com.tenli.oneview.model.network.EventProfileGroupCountModel
import com.tenli.oneview.model.network.UniformCountByLabelModel
import com.tenli.oneview.model.network.VehicleCountByPrefixModel
import com.tenli.oneview.model.network.VehicleQuickCountModel
import com.tenli.oneview.model.network.VmsCountOverviewModel
import com.tenli.oneview.model.network.VmsEventCountByCameraModel
import com.tenli.oneview.model.network.VmsEventStatisticalOverTimeModel
import com.tenli.oneview.ui.utils.AiTypeHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

@Immutable
data class DashboardChartBuckets(
    val isHourly: Boolean,
    val labels: List<String>,
    val bucketStartMs: List<Long>,
    val rangeEndMs: Long
)

@Immutable
data class DashboardPeakHours(
    val morningPeak: String,
    val afternoonPeak: String
)

@Immutable
data class DashboardDayPeriodPeakHours(
    val morningPeak: String,
    val afternoonPeak: String,
    val eveningPeak: String
)

@Immutable
data class DashboardBarEntry(
    val key: String,
    val label: String,
    val value: Long,
    val secondaryValue: Long = 0L,
    val color: Color,
    val secondaryColor: Color = Color.Unspecified,
    val clickableCameraUuid: String? = null,
    val labelEn: String = label
)

@Immutable
data class DashboardGroupRecognitionEntry(
    val id: String,
    val name: String,
    val color: Color,
    val total: Int,
    val identified: Int,
    val unidentified: Int
)

@Immutable
data class VehicleBreakdownCounts(
    val total: Long,
    val cars: Long,
    val trucks: Long,
    val motorbikes: Long
)

@Immutable
data class UniformKpiCounts(
    val total: Long,
    val noUniform: Long,
    val noMask: Long
)

/**
 * Tiện ích xử lý dữ liệu thống kê & biểu đồ cho màn Hình Điều hành (AI Dashboard),
 * bám sát 100% logic của `useTimeRange.ts`, `useAiDashboard.ts`, `vehicleEvent.ts`, `lprUtils.ts` trong `tenli-oneview`.
 */
object AiDashboardDataUtils {

    private const val DAY_MS = 86_400_000L

    private val ddMmFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd/MM", Locale.getDefault())
    }

    private val yyyyMmDdFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    private val MOTORBIKE_QUICK_COUNT_LABELS = setOf(
        "motorbike",
        "person-motorbike",
        "motobike",
        "person-motobike"
    )

    internal data class VehicleObjectDefinition(
        val labelId: Int,
        val key: String,
        val labelVi: String,
        val labelEn: String,
        val color: Color
    )

    /** Bảng định nghĩa loại phương tiện đồng bộ 100% với `VEHICLE_OBJECT_DEFINITIONS` trong `tenli-oneview/src/utils/vehicleEvent.ts` */
    private val VEHICLE_OBJECT_DEFINITIONS: List<VehicleObjectDefinition> = listOf(
        VehicleObjectDefinition(1, "bicycle", "Xe đạp", "Bicycle", Color(0xFF15803D)),
        VehicleObjectDefinition(2, "car", "Ô tô", "Car", Color(0xFF9333EA)),
        VehicleObjectDefinition(3, "motorbike", "Xe máy", "Motorbike", Color(0xFFC84B11)),
        VehicleObjectDefinition(5, "bus", "Xe buýt", "Bus", Color(0xFFDB2777)),
        VehicleObjectDefinition(7, "truck", "Xe tải", "Truck", Color(0xFFC81E3A)),
        VehicleObjectDefinition(8, "excavator", "Máy xúc", "Excavator", Color(0xFFA16207))
    )

    private val VEHICLE_DEF_BY_LABEL_ID: Map<Int, VehicleObjectDefinition> =
        VEHICLE_OBJECT_DEFINITIONS.associateBy { it.labelId }

    private val VEHICLE_DEF_BY_KEY: Map<String, VehicleObjectDefinition> =
        VEHICLE_OBJECT_DEFINITIONS.associateBy { it.key }

    private val VEHICLE_NUMERIC_LABEL_ALIASES: Map<Int, Int> = mapOf(
        4 to 3, // person-motorbike -> motorbike
        6 to 1  // person-bicycle -> bicycle
    )

    private val VEHICLE_STRING_LABEL_ALIASES: Map<String, Int> = mapOf(
        "bicycle" to 1,
        "person-bicycle" to 1,
        "xe đạp" to 1,
        "người đi xe đạp" to 1,
        "car" to 2,
        "ô tô" to 2,
        "motorbike" to 3,
        "motobike" to 3,
        "motorcycle" to 3,
        "bike" to 3,
        "xe máy" to 3,
        "person-motorbike" to 3,
        "person-motobike" to 3,
        "person-motorcycle" to 3,
        "người đi xe máy" to 3,
        "bus" to 5,
        "xe buýt" to 5,
        "xe khách" to 5,
        "truck" to 7,
        "xe tải" to 7,
        "excavator" to 8,
        "máy xúc" to 8
    )

    private val VEHICLE_SUMMARY_LABELS = setOf("all", "total")
    private val VEHICLE_UNKNOWN_LABELS = setOf("", "unknown", "unknow", "other", "khác", "khac", "none")
    private val VEHICLE_UNKNOWN_COLOR = Color(0xFF64748B)
    private val WHITESPACE_UNDERSCORE_REGEX = Regex("[_\\s]+")

    internal fun vehicleColorByLabelId(labelId: Int, fallback: Color): Color =
        VEHICLE_DEF_BY_LABEL_ID[labelId]?.color ?: fallback

    private fun resolveVehicleDefinition(rawLabel: String): VehicleObjectDefinition? {
        val trimmed = rawLabel.trim()
        if (trimmed.isEmpty()) return null
        val numericId = trimmed.toIntOrNull()
        if (numericId != null) {
            val canonical = VEHICLE_NUMERIC_LABEL_ALIASES[numericId] ?: numericId
            return VEHICLE_DEF_BY_LABEL_ID[canonical]
        }
        val lower = trimmed.lowercase()
        val normalized = lower.replace(WHITESPACE_UNDERSCORE_REGEX, "-")
        VEHICLE_DEF_BY_KEY[normalized]?.let { return it }
        val aliasId = VEHICLE_STRING_LABEL_ALIASES[normalized] ?: VEHICLE_STRING_LABEL_ALIASES[lower]
        return aliasId?.let { VEHICLE_DEF_BY_LABEL_ID[it] }
    }

    /** Bảng ánh xạ mã đầu biển số xe sang tỉnh/thành phố (đồng bộ `lprUtils.ts` của `tenli-oneview`) */
    val PLATE_PROVINCE_MAP: Map<String, String> = mapOf(
        "11" to "Cao Bằng",
        "12" to "Lạng Sơn",
        "14" to "Quảng Ninh",
        "15" to "Hải Phòng",
        "16" to "Hải Phòng",
        "17" to "Thái Bình",
        "18" to "Nam Định",
        "19" to "Phú Thọ",
        "20" to "Thái Nguyên",
        "21" to "Yên Bái",
        "22" to "Tuyên Quang",
        "23" to "Hà Giang",
        "24" to "Lào Cai",
        "25" to "Lai Châu",
        "26" to "Sơn La",
        "27" to "Điện Biên",
        "28" to "Hòa Bình",
        "29" to "Hà Nội",
        "30" to "Hà Nội",
        "31" to "Hà Nội",
        "32" to "Hà Nội",
        "33" to "Hà Nội",
        "40" to "Hà Nội",
        "34" to "Hải Dương",
        "35" to "Ninh Bình",
        "36" to "Thanh Hóa",
        "37" to "Nghệ An",
        "38" to "Hà Tĩnh",
        "43" to "Đà Nẵng",
        "47" to "Đắk Lắk",
        "48" to "Đắk Nông",
        "49" to "Lâm Đồng",
        "41" to "TP. Hồ Chí Minh",
        "50" to "TP. Hồ Chí Minh",
        "51" to "TP. Hồ Chí Minh",
        "52" to "TP. Hồ Chí Minh",
        "53" to "TP. Hồ Chí Minh",
        "54" to "TP. Hồ Chí Minh",
        "55" to "TP. Hồ Chí Minh",
        "56" to "TP. Hồ Chí Minh",
        "57" to "TP. Hồ Chí Minh",
        "58" to "TP. Hồ Chí Minh",
        "59" to "TP. Hồ Chí Minh",
        "60" to "Đồng Nai",
        "61" to "Bình Dương",
        "62" to "Long An",
        "63" to "Tiền Giang",
        "64" to "Vĩnh Long",
        "65" to "Cần Thơ",
        "66" to "Đồng Tháp",
        "67" to "An Giang",
        "68" to "Kiên Giang",
        "69" to "Cà Mau",
        "70" to "Tây Ninh",
        "71" to "Bến Tre",
        "72" to "Bà Rịa - Vũng Tàu",
        "73" to "Quảng Bình",
        "74" to "Quảng Trị",
        "75" to "Thừa Thiên Huế",
        "76" to "Quảng Ngãi",
        "77" to "Bình Định",
        "78" to "Phú Yên",
        "79" to "Khánh Hòa",
        "81" to "Gia Lai",
        "82" to "Kon Tum",
        "83" to "Sóc Trăng",
        "84" to "Trà Vinh",
        "85" to "Ninh Thuận",
        "86" to "Bình Thuận",
        "88" to "Vĩnh Phúc",
        "89" to "Hưng Yên",
        "90" to "Hà Nam",
        "92" to "Quảng Nam",
        "93" to "Bình Phước",
        "94" to "Bạc Liêu",
        "95" to "Hậu Giang",
        "97" to "Bắc Kạn",
        "98" to "Bắc Giang",
        "99" to "Bắc Ninh",
        "80" to "Cơ quan TW"
    )

    fun roundDownTo10Seconds(ms: Long): Long = (ms / 10_000L) * 10_000L

    private fun startOfDayMs(timeMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    private fun endOfDayMs(timeMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMs
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    /**
     * Tạo hệ trục X cho biểu đồ xu hướng (khớp `getChartCategories` + `getChartBucketInfo` trong `useTimeRange.ts`):
     * - Trong cùng 1 ngày: 24 mốc giờ `00:00` .. `23:00`.
     * - Nhiều ngày (≤ 62 ngày): mỗi ngày 1 mốc `DD/MM`.
     * - Nhiều ngày (> 62 ngày): gom tối đa ~15 mốc đều nhau.
     */
    fun buildChartBuckets(fromMs: Long, toMs: Long): DashboardChartBuckets {
        val startDay = startOfDayMs(fromMs)
        val endDay = startOfDayMs(toMs.coerceAtLeast(fromMs))
        val diffDays = (kotlin.math.round((endDay - startDay).toDouble() / DAY_MS.toDouble()).toInt() + 1).coerceAtLeast(1)

        if (diffDays <= 1) {
            val labels = List(24) { h -> "%02d:00".format(Locale.US, h) }
            return DashboardChartBuckets(
                isHourly = true,
                labels = labels,
                bucketStartMs = emptyList(),
                rangeEndMs = endOfDayMs(toMs)
            )
        }

        val step = if (diffDays <= 62) 1 else ceil(diffDays / 15.0).toInt().coerceAtLeast(1)
        val bucketCount = ceil(diffDays.toDouble() / step.toDouble()).toInt().coerceAtLeast(1)
        val cal = Calendar.getInstance()
        val fmt = ddMmFormat.get()!!
        val starts = ArrayList<Long>(bucketCount)
        val labels = ArrayList<String>(bucketCount)

        for (i in 0 until bucketCount) {
            cal.timeInMillis = startDay
            cal.add(Calendar.DAY_OF_YEAR, i * step)
            val ms = cal.timeInMillis
            starts.add(ms)
            labels.add(fmt.format(Date(ms)))
        }

        return DashboardChartBuckets(
            isHourly = false,
            labels = labels,
            bucketStartMs = starts,
            rangeEndMs = endOfDayMs(endDay)
        )
    }

    private fun parseStatDateToStartOfDayMs(item: VmsEventStatisticalOverTimeModel): Long? {
        val rawDate = item.date.trim()
        if (rawDate.length >= 10) {
            val datePrefix = rawDate.substring(0, 10)
            val parsed = runCatching { yyyyMmDdFormat.get()!!.parse(datePrefix)?.time }.getOrNull()
            if (parsed != null) return startOfDayMs(parsed)
        }
        if (item.time > 0L) {
            val ms = if (item.time < 100_000_000_000L) item.time * 1000L else item.time
            return startOfDayMs(ms)
        }
        return null
    }

    private fun findDailyBucketIndex(targetDayMs: Long, starts: List<Long>, rangeEndMs: Long): Int {
        if (starts.isEmpty()) return -1
        if (targetDayMs < starts.first() || targetDayMs > rangeEndMs) return -1
        for (i in starts.lastIndex downTo 0) {
            if (targetDayMs >= starts[i]) return i
        }
        return -1
    }

    /** Gom dữ liệu `summary-by-time` vào từng cột/điểm trên biểu đồ xu hướng. */
    fun aggregateTrendSeries(
        rawItems: List<VmsEventStatisticalOverTimeModel>,
        buckets: DashboardChartBuckets
    ): List<Int> {
        val counts = IntArray(buckets.labels.size)
        if (counts.isEmpty() || rawItems.isEmpty()) return counts.toList()

        if (buckets.isHourly) {
            for (item in rawItems) {
                val h = item.hour
                if (h in counts.indices) {
                    counts[h] += item.intValue().coerceAtLeast(0)
                }
            }
            return counts.toList()
        }

        for (item in rawItems) {
            val dayMs = parseStatDateToStartOfDayMs(item) ?: continue
            val idx = findDailyBucketIndex(dayMs, buckets.bucketStartMs, buckets.rangeEndMs)
            if (idx in counts.indices) {
                counts[idx] += item.intValue().coerceAtLeast(0)
            }
        }
        return counts.toList()
    }

    /** Tính giờ cao điểm sáng (00:00-11:00) & chiều (12:00-23:00), khớp `getPeakHours` của `tenli-oneview`. */
    fun computePeakHours(
        trendCounts: List<Int>,
        isHourly: Boolean,
        isEn: Boolean
    ): DashboardPeakHours {
        if (!isHourly) {
            val dailyOnly = if (isEn) "Daily only" else "Chỉ tính theo ngày"
            return DashboardPeakHours(dailyOnly, dailyOnly)
        }

        var mMax = 0
        var mPeak = "--:--"
        for (h in 0 until minOf(12, trendCounts.size)) {
            if (trendCounts[h] > mMax) {
                mMax = trendCounts[h]
                mPeak = "%02d:00".format(Locale.US, h)
            }
        }

        var aMax = 0
        var aPeak = "--:--"
        for (h in 12 until minOf(24, trendCounts.size)) {
            if (trendCounts[h] > aMax) {
                aMax = trendCounts[h]
                aPeak = "%02d:00".format(Locale.US, h)
            }
        }

        return DashboardPeakHours(morningPeak = mPeak, afternoonPeak = aPeak)
    }

    /**
     * Tính giờ cao điểm theo 3 khung giờ trong ngày (khớp `getDayPeriodPeakHours` của `tenli-oneview`):
     * - Buổi sáng: 00:00 – 11:59
     * - Buổi chiều: 12:00 – 17:59
     * - Buổi tối: 18:00 – 23:59
     */
    fun computeDayPeriodPeakHours(
        trendCounts: List<Int>,
        isHourly: Boolean,
        isEn: Boolean
    ): DashboardDayPeriodPeakHours {
        if (!isHourly) {
            val dailyOnly = if (isEn) "Daily only" else "Chỉ tính theo ngày"
            return DashboardDayPeriodPeakHours(
                morningPeak = dailyOnly,
                afternoonPeak = dailyOnly,
                eveningPeak = dailyOnly
            )
        }

        var mMax = 0
        var mPeak = "--:--"
        for (h in 0 until minOf(12, trendCounts.size)) {
            if (trendCounts[h] > mMax) {
                mMax = trendCounts[h]
                mPeak = "%02d:00".format(Locale.US, h)
            }
        }

        var aMax = 0
        var aPeak = "--:--"
        for (h in 12 until minOf(18, trendCounts.size)) {
            if (trendCounts[h] > aMax) {
                aMax = trendCounts[h]
                aPeak = "%02d:00".format(Locale.US, h)
            }
        }

        var eMax = 0
        var ePeak = "--:--"
        for (h in 18 until minOf(24, trendCounts.size)) {
            if (trendCounts[h] > eMax) {
                eMax = trendCounts[h]
                ePeak = "%02d:00".format(Locale.US, h)
            }
        }

        return DashboardDayPeriodPeakHours(
            morningPeak = mPeak,
            afternoonPeak = aPeak,
            eveningPeak = ePeak
        )
    }

    /** Trích xuất tổng sự kiện từ `count-overview`, khớp `useAiDashboard.ts -> totalEventCount`. */
    fun extractOverviewEventCount(
        overview: List<VmsCountOverviewModel>,
        serviceId: Int?,
        expectedEventType: String? = null
    ): Long? {
        if (overview.isEmpty()) return null
        val isAll = serviceId == null
        val targetTag = if (isAll) "all" else "item"
        val targetSvc = serviceId?.toString()

        val matched = overview.firstOrNull { item ->
            item.label == "event-count" &&
                item.tag == targetTag &&
                (expectedEventType == null || item.eventType.isNullOrBlank() || item.eventType.equals(expectedEventType, ignoreCase = true)) &&
                (isAll || item.serviceId == targetSvc)
        } ?: overview.firstOrNull { item ->
            item.label == "event-count" &&
                (expectedEventType == null || item.eventType.isNullOrBlank() || item.eventType.equals(expectedEventType, ignoreCase = true))
        }

        return matched?.count?.toLong()?.coerceAtLeast(0L)
    }

    /** Tổng hợp Top 10 camera cho biểu đồ phân bổ theo camera. */
    fun buildCameraBars(
        rawCounts: List<VmsEventCountByCameraModel>,
        cameraNameMap: Map<String, String>,
        allowedCameraUuidsLower: Set<String>?,
        barColor: Color,
        unknownLabel: String,
        limit: Int = 10
    ): List<DashboardBarEntry> {
        val merged = LinkedHashMap<String, Long>()
        for (item in rawCounts) {
            val uuid = item.cameraUUID.trim()
            if (uuid.isEmpty()) continue
            if (allowedCameraUuidsLower != null && uuid.lowercase() !in allowedCameraUuidsLower) continue
            val cnt = item.count.toLong().coerceAtLeast(0L)
            if (cnt <= 0L) continue
            merged[uuid] = (merged[uuid] ?: 0L) + cnt
        }

        return merged.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { (uuid, cnt) ->
                val name = cameraNameMap[uuid]?.takeIf { it.isNotBlank() }
                    ?: cameraNameMap.entries.firstOrNull { it.key.equals(uuid, ignoreCase = true) }?.value
                    ?: unknownLabel
                DashboardBarEntry(
                    key = uuid,
                    label = name,
                    value = cnt,
                    color = barColor,
                    clickableCameraUuid = uuid
                )
            }
    }

    /** Tổng hợp Top 10 camera dạng cột kép Người vào / Người ra cho `PersonInOut`. */
    fun buildDualCameraBars(
        inCounts: List<VmsEventCountByCameraModel>,
        outCounts: List<VmsEventCountByCameraModel>,
        cameraNameMap: Map<String, String>,
        allowedCameraUuidsLower: Set<String>?,
        inColor: Color,
        outColor: Color,
        unknownLabel: String,
        limit: Int = 10
    ): List<DashboardBarEntry> {
        val inMap = LinkedHashMap<String, Long>()
        val outMap = LinkedHashMap<String, Long>()

        fun accumulate(list: List<VmsEventCountByCameraModel>, dest: MutableMap<String, Long>) {
            for (item in list) {
                val uuid = item.cameraUUID.trim()
                if (uuid.isEmpty()) continue
                if (allowedCameraUuidsLower != null && uuid.lowercase() !in allowedCameraUuidsLower) continue
                val cnt = item.count.toLong().coerceAtLeast(0L)
                if (cnt <= 0L) continue
                dest[uuid] = (dest[uuid] ?: 0L) + cnt
            }
        }
        accumulate(inCounts, inMap)
        accumulate(outCounts, outMap)

        val allUuids = (inMap.keys + outMap.keys).distinct()
        return allUuids
            .map { uuid ->
                val inVal = inMap[uuid] ?: 0L
                val outVal = outMap[uuid] ?: 0L
                val name = cameraNameMap[uuid]?.takeIf { it.isNotBlank() }
                    ?: cameraNameMap.entries.firstOrNull { it.key.equals(uuid, ignoreCase = true) }?.value
                    ?: unknownLabel
                DashboardBarEntry(
                    key = uuid,
                    label = name,
                    value = inVal,
                    secondaryValue = outVal,
                    color = inColor,
                    secondaryColor = outColor,
                    clickableCameraUuid = uuid
                )
            }
            .sortedByDescending { it.value + it.secondaryValue }
            .take(limit)
    }

    /** Tổng hợp KPI phương tiện (`VehicleRecognition`) từ `vehical/count-by-label`. */
    fun buildVehicleBreakdown(items: List<VehicleQuickCountModel>): VehicleBreakdownCounts {
        var total = 0L
        var cars = 0L
        var trucks = 0L
        var motorbikes = 0L

        for (item in items) {
            val label = item.label.trim().lowercase()
            val cnt = item.count.toLong().coerceAtLeast(0L)
            if (cnt <= 0L) continue
            when {
                label == "all" || label == "total" -> total = cnt
                label == "car" -> cars += cnt
                label == "truck" -> trucks += cnt
                label in MOTORBIKE_QUICK_COUNT_LABELS -> motorbikes += cnt
                else -> {
                    when (resolveVehicleDefinition(item.label)?.labelId) {
                        2 -> cars += cnt
                        7 -> trucks += cnt
                        3 -> motorbikes += cnt
                    }
                }
            }
        }
        if (total == 0L && (cars > 0L || trucks > 0L || motorbikes > 0L)) {
            total = cars + trucks + motorbikes
        }
        return VehicleBreakdownCounts(
            total = total,
            cars = cars,
            trucks = trucks,
            motorbikes = motorbikes
        )
    }

    /**
     * Tính tổng lượt xe cho thẻ KPI `lpr.total_vehicles` khớp `lpr/DashboardPage.vue` của `tenli-oneview`:
     * ưu tiên mục `all` từ `vehical/count-by-label`, nếu không có thì ưu tiên tổng chuỗi biểu đồ theo thời gian,
     * rồi mới cộng các mục quickCount và cuối cùng dự phòng theo `count-overview`.
     */
    fun resolveLprTotalVehicles(
        quickCounts: List<VehicleQuickCountModel>,
        trendCounts: List<Int>,
        overviewTotal: Long = 0L
    ): Long {
        val allItem = quickCounts.firstOrNull { it.label.trim().lowercase() == "all" }
        if (allItem != null) {
            return allItem.count.toLong().coerceAtLeast(0L)
        }
        val seriesSum = trendCounts.sumOf { it.toLong().coerceAtLeast(0L) }
        if (seriesSum > 0L) return seriesSum
        val quickCountSum = quickCounts.sumOf { it.count.toLong().coerceAtLeast(0L) }
        if (quickCountSum > 0L) return quickCountSum
        return overviewTotal.coerceAtLeast(0L)
    }

    /**
     * Chuẩn hóa dữ liệu `/ts/api/v1/e/vehical/count-by-label` cho biểu đồ "Thống kê theo loại phương tiện"
     * của bài AI Nhận diện phương tiện (`VehicleRecognition`), khớp 100% `buildVehicleTypeCountStats` trong `tenli-oneview/src/utils/vehicleEvent.ts`.
     */
    fun buildVehicleTypeBars(
        items: List<VehicleQuickCountModel>,
        fallbackColor: Color = Color(0xFF0284C7)
    ): List<DashboardBarEntry> {
        if (items.isEmpty()) return emptyList()

        data class MutableVehicleStat(
            val key: String,
            val labelId: Int?,
            val labelVi: String,
            val labelEn: String,
            var count: Long,
            val color: Color
        )

        val merged = LinkedHashMap<String, MutableVehicleStat>()
        for (item in items) {
            val cnt = item.count.toLong()
            if (cnt <= 0L) continue
            val rawLabel = item.label.trim()
            val lowerLabel = rawLabel.lowercase()
            if (lowerLabel in VEHICLE_SUMMARY_LABELS) continue

            val def = resolveVehicleDefinition(rawLabel)
            val key: String
            val labelId: Int?
            val labelVi: String
            val labelEn: String
            val color: Color

            when {
                def != null -> {
                    key = def.key
                    labelId = def.labelId
                    labelVi = def.labelVi
                    labelEn = def.labelEn
                    color = def.color
                }

                lowerLabel in VEHICLE_UNKNOWN_LABELS -> {
                    key = "__unknown__"
                    labelId = null
                    labelVi = "Không xác định"
                    labelEn = "Unknown"
                    color = VEHICLE_UNKNOWN_COLOR
                }

                else -> {
                    key = "custom:$lowerLabel"
                    labelId = null
                    labelVi = rawLabel
                    labelEn = rawLabel
                    color = fallbackColor
                }
            }

            val existing = merged[key]
            if (existing != null) {
                existing.count += cnt
            } else {
                merged[key] = MutableVehicleStat(
                    key = key,
                    labelId = labelId,
                    labelVi = labelVi,
                    labelEn = labelEn,
                    count = cnt,
                    color = color
                )
            }
        }

        return merged.values
            .sortedWith(
                compareByDescending<MutableVehicleStat> { it.count }
                    .thenBy { it.labelId == null }
                    .thenBy { it.labelId ?: Int.MAX_VALUE }
                    .thenBy { it.labelVi.lowercase() }
            )
            .map { stat ->
                DashboardBarEntry(
                    key = stat.key,
                    label = stat.labelVi,
                    labelEn = stat.labelEn,
                    value = stat.count,
                    color = stat.color
                )
            }
    }

    /** Tổng hợp Top 10 tỉnh thành theo đầu biển số (`vehical/count-by-prefix`, khớp `lpr/DashboardPage.vue`). */
    fun buildProvinceBars(
        items: List<VehicleCountByPrefixModel>,
        barColor: Color,
        unknownLabel: String,
        limit: Int = 10
    ): List<DashboardBarEntry> {
        val map = LinkedHashMap<String, Pair<String, Long>>()
        for (item in items) {
            val cnt = item.count.toLong().coerceAtLeast(0L)
            if (cnt <= 0L) continue
            val prefix = item.platePrefix.trim()
            val province = PLATE_PROVINCE_MAP[prefix]
            val key = province ?: "__unknown__"
            val displayName = province ?: unknownLabel
            val existing = map[key]
            map[key] = displayName to ((existing?.second ?: 0L) + cnt)
        }

        return map.entries
            .sortedByDescending { it.value.second }
            .take(limit)
            .map { (key, pair) ->
                DashboardBarEntry(
                    key = key,
                    label = pair.first,
                    labelEn = if (key == "__unknown__") "Unknown" else pair.first,
                    value = pair.second,
                    color = barColor
                )
            }
    }

    /**
     * Tổng hợp dữ liệu biểu đồ "Tỉ lệ nhận diện theo nhóm" của bài AI Nhận diện khuôn mặt (`FaceID`),
     * khớp 100% logic `displayGroupsData` + `GroupRecognitionChart.vue` trong `tenli-oneview`:
     * - Lọc bỏ nhóm `default`.
     * - Nếu cấp gốc chỉ có duy nhất 1 nhóm cha không chứa hồ sơ trực tiếp và có nhóm con, tự động đi sâu xuống các nhóm con.
     * - Với mỗi nhóm: tính tổng hồ sơ đăng ký (kể cả nhóm con) và số hồ sơ nhận diện được (`pcount`, không vượt quá `total`).
     */
    fun buildFaceGroupRecognitionEntries(
        groupCounts: List<EventProfileGroupCountModel>,
        profileGroups: List<BsProfileGroupModel>,
        profiles: List<BsProfileModel>,
        fallbackColor: Color
    ): List<DashboardGroupRecognitionEntry> {
        val nonDefaultGroups = profileGroups.filter { it.name.trim().lowercase() != "default" }
        if (nonDefaultGroups.isEmpty()) return emptyList()

        fun groupKey(g: BsProfileGroupModel): String =
            g.uuid?.takeIf { it.isNotBlank() } ?: g.id?.toString().orEmpty()

        fun parentKey(g: BsProfileGroupModel): String? =
            (g.parentUuid ?: g.parentUUID)?.trim()?.takeIf { it.isNotEmpty() }

        fun resolveGroupColor(g: BsProfileGroupModel): Color {
            AiTypeHelper.parseHexColor(g.config?.ui?.color)?.let { return it }
            val pKey = parentKey(g)
            if (pKey != null) {
                val parent = nonDefaultGroups.firstOrNull {
                    it.uuid == pKey || it.id?.toString() == pKey
                } ?: profileGroups.firstOrNull {
                    it.uuid == pKey || it.id?.toString() == pKey
                }
                AiTypeHelper.parseHexColor(parent?.config?.ui?.color)?.let { return it }
            }
            return fallbackColor
        }

        val pcountByKey = HashMap<String, Int>()
        val pcountByName = HashMap<String, Int>()
        for (item in groupCounts) {
            val pc = (item.recursive?.pcount ?: item.pcount).toInt().coerceAtLeast(0)
            item.groupUuid?.takeIf { it.isNotBlank() }?.let { pcountByKey[it] = pc }
            item.groupId?.let { pcountByKey[it.toString()] = pc }
            item.groupName?.takeIf { it.isNotBlank() }?.let { pcountByName[it] = pc }
        }

        fun getGroupDescendants(rootKey: String, visited: MutableSet<String> = HashSet()): List<String> {
            if (rootKey.isEmpty() || !visited.add(rootKey)) return emptyList()
            val result = ArrayList<String>()
            result.add(rootKey)
            val rootGroup = nonDefaultGroups.firstOrNull { groupKey(it) == rootKey }
            val altRootId = rootGroup?.id?.toString()
            if (!altRootId.isNullOrEmpty() && altRootId != rootKey) {
                result.add(altRootId)
            }
            for (child in nonDefaultGroups) {
                val pKey = parentKey(child) ?: continue
                if (pKey == rootKey || (altRootId != null && pKey == altRootId)) {
                    val cKey = groupKey(child)
                    if (cKey.isNotEmpty() && cKey !in visited) {
                        result.addAll(getGroupDescendants(cKey, visited))
                    }
                }
            }
            return result
        }

        fun profileMatchesGroupKeys(profile: BsProfileModel, keys: Set<String>): Boolean {
            val gList = profile.groups
            if (!gList.isNullOrEmpty()) {
                return gList.any { g ->
                    val u = g.uuid?.takeIf { it.isNotBlank() }
                    val idStr = g.id?.toString()
                    (u != null && u in keys) || (idStr != null && idStr in keys)
                }
            }
            val gIds = profile.groupIds
            if (!gIds.isNullOrEmpty()) {
                return gIds.any { id -> id.toString() in keys }
            }
            return false
        }

        fun getDirectProfilesCount(g: BsProfileGroupModel): Int {
            val keySet = buildSet {
                groupKey(g).takeIf { it.isNotEmpty() }?.let { add(it) }
                g.id?.toString()?.let { add(it) }
            }
            if (keySet.isEmpty()) return 0
            return profiles.count { profileMatchesGroupKeys(it, keySet) }
        }

        fun getTotalProfilesCount(g: BsProfileGroupModel): Int {
            val gKey = groupKey(g)
            if (gKey.isEmpty()) return 0
            val descendantKeys = getGroupDescendants(gKey).toHashSet()
            g.id?.toString()?.let { descendantKeys.add(it) }
            return profiles.count { profileMatchesGroupKeys(it, descendantKeys) }
        }

        var currentLevel = nonDefaultGroups.filter { parentKey(it) == null }
        val visitedParents = HashSet<String>()
        while (currentLevel.size == 1) {
            val parent = currentLevel[0]
            val parentId = groupKey(parent)
            if (parentId.isEmpty() || !visitedParents.add(parentId)) break
            if (getDirectProfilesCount(parent) > 0) break
            val altId = parent.id?.toString()
            val children = nonDefaultGroups.filter { child ->
                val pKey = parentKey(child)
                pKey == parentId || (altId != null && pKey == altId)
            }
            if (children.isEmpty()) break
            currentLevel = children
        }

        return currentLevel.map { g ->
            val gKey = groupKey(g)
            val total = getTotalProfilesCount(g)
            val pcount = pcountByKey[gKey]
                ?: g.id?.toString()?.let { pcountByKey[it] }
                ?: pcountByName[g.name]
                ?: 0
            val identified = minOf(pcount, total)
            val unidentified = (total - identified).coerceAtLeast(0)
            DashboardGroupRecognitionEntry(
                id = gKey.ifEmpty { g.name },
                name = g.name,
                color = resolveGroupColor(g),
                total = total,
                identified = identified,
                unidentified = unidentified
            )
        }
    }

    /** Tổng hợp số liệu KPI trang phục từ `uniform/count-by-label` (khớp `uniform-detection/DashboardPage.vue`). */
    fun buildUniformKpiCounts(items: List<UniformCountByLabelModel>): UniformKpiCounts {
        var total = 0L
        var noUniform = 0L
        var noMask = 0L
        for (item in items) {
            val cnt = item.count.toLong().coerceAtLeast(0L)
            when (item.label.trim().lowercase()) {
                "all" -> total = cnt
                "nouniform", "no_uniform", "no-uniform" -> noUniform += cnt
                "nomask", "no_mask", "no-mask" -> noMask += cnt
            }
        }
        return UniformKpiCounts(total = total, noUniform = noUniform, noMask = noMask)
    }

    fun formatGroupedNumber(value: Long, isEn: Boolean): String {
        if (value in -999L..999L) return value.toString()
        val sep = if (isEn) ',' else '.'
        val raw = value.toString()
        val startIdx = if (raw[0] == '-') 1 else 0
        val digits = raw.length - startIdx
        val sb = StringBuilder(raw.length + (digits - 1) / 3)
        if (startIdx == 1) sb.append('-')
        for (i in startIdx until raw.length) {
            val posFromStart = i - startIdx
            if (posFromStart > 0 && (digits - posFromStart) % 3 == 0) sb.append(sep)
            sb.append(raw[i])
        }
        return sb.toString()
    }
}
