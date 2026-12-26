package com.tenli.oneview.ui.features.dashboard

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.tenli.oneview.model.network.BsProfileGroupModel
import com.tenli.oneview.model.network.EventProfileGroupCountModel
import com.tenli.oneview.model.network.UniformCountByLabelModel
import com.tenli.oneview.model.network.VehicleCountByPrefixModel
import com.tenli.oneview.model.network.VehicleQuickCountModel
import com.tenli.oneview.model.network.VmsCountOverviewModel
import com.tenli.oneview.model.network.VmsEventCountByCameraModel
import com.tenli.oneview.model.network.VmsEventStatisticalOverTimeModel
import com.tenli.oneview.ui.theme.ErrorRed
import com.tenli.oneview.ui.theme.InfoSkyDeep
import com.tenli.oneview.ui.theme.OrangeDeep
import com.tenli.oneview.ui.theme.PurpleAccent
import com.tenli.oneview.ui.theme.SuccessGreen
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
data class DashboardBarEntry(
    val key: String,
    val label: String,
    val value: Long,
    val secondaryValue: Long = 0L,
    val color: Color,
    val secondaryColor: Color = Color.Unspecified,
    val clickableCameraUuid: String? = null
)

@Immutable
data class VehicleBreakdownCounts(
    val total: Long,
    val cars: Long,
    val trucks: Long,
    val motorbikes: Long
)

/**
 * Tiện ích xử lý dữ liệu thống kê & biểu đồ cho màn Hình Điều hành (AI Dashboard),
 * bám sát 100% logic của `useTimeRange.ts`, `useAiDashboard.ts`, `lprUtils.ts` trong `tenli-oneview`.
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

    private val PROFILE_GROUP_FALLBACK_COLORS = listOf(
        Color(0xFF2563EB),
        Color(0xFF10B981),
        Color(0xFFF59E0B),
        Color(0xFF8B5CF6),
        Color(0xFF0EA5E9),
        Color(0xFFEC4899),
        Color(0xFF14B8A6),
        Color(0xFFE11D48)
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
        val diffDays = (((endDay - startDay) / DAY_MS).toInt() + 1).coerceAtLeast(1)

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

    /** Tổng hợp KPI phương tiện (LPR / VehicleRecognition) từ `vehical/count-by-label`. */
    fun buildVehicleBreakdown(items: List<VehicleQuickCountModel>): VehicleBreakdownCounts {
        var total = 0L
        var cars = 0L
        var trucks = 0L
        var motorbikes = 0L

        for (item in items) {
            val label = item.label.trim().lowercase()
            val cnt = item.count.toLong().coerceAtLeast(0L)
            when {
                label == "all" -> total = cnt
                label == "car" -> cars += cnt
                label == "truck" -> trucks += cnt
                label in MOTORBIKE_QUICK_COUNT_LABELS -> motorbikes += cnt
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
                    value = pair.second,
                    color = barColor
                )
            }
    }

    /** Tổng hợp biểu đồ phân bổ theo nhóm khuôn mặt (khớp `face-recognition/DashboardPage.vue`). */
    fun buildFaceGroupBars(
        groupCounts: List<EventProfileGroupCountModel>,
        profileGroups: List<BsProfileGroupModel>,
        strangerCount: Long,
        isEn: Boolean,
        limit: Int = 10
    ): List<DashboardBarEntry> {
        val groupByUuid = HashMap<String, BsProfileGroupModel>()
        val groupById = HashMap<Int, BsProfileGroupModel>()
        for (g in profileGroups) {
            g.uuid?.takeIf { it.isNotBlank() }?.let { groupByUuid[it] = g }
            g.id?.let { groupById[it] = g }
        }

        val entries = ArrayList<DashboardBarEntry>()
        groupCounts.forEachIndexed { idx, item ->
            val cnt = (item.recursive?.count ?: item.count).toLong().coerceAtLeast(0L)
            if (cnt <= 0L) return@forEachIndexed
            val meta = item.groupUuid?.let { groupByUuid[it] } ?: item.groupId?.let { groupById[it] }
            val name = meta?.name?.takeIf { it.isNotBlank() }
                ?: item.groupName?.takeIf { it.isNotBlank() }
                ?: (if (isEn) "Group ${item.groupId ?: idx + 1}" else "Nhóm ${item.groupId ?: idx + 1}")
            val parsedColor = AiTypeHelper.parseHexColor(meta?.config?.ui?.color)
                ?: PROFILE_GROUP_FALLBACK_COLORS[idx % PROFILE_GROUP_FALLBACK_COLORS.size]
            entries.add(
                DashboardBarEntry(
                    key = item.groupUuid ?: "group_${item.groupId ?: idx}",
                    label = name,
                    value = cnt,
                    color = parsedColor
                )
            )
        }

        if (strangerCount > 0L) {
            entries.add(
                DashboardBarEntry(
                    key = "stranger",
                    label = if (isEn) "Stranger" else "Người lạ",
                    value = strangerCount,
                    color = ErrorRed
                )
            )
        }

        return entries.sortedByDescending { it.value }.take(limit)
    }

    /** Tổng hợp biểu đồ phân bổ theo nhãn trang phục (khớp `uniform-detection/DashboardPage.vue`). */
    fun buildUniformLabelBars(
        items: List<UniformCountByLabelModel>,
        isEn: Boolean,
        limit: Int = 10
    ): List<DashboardBarEntry> {
        val palette = listOf(InfoSkyDeep, SuccessGreen, OrangeDeep, PurpleAccent, ErrorRed)
        val merged = LinkedHashMap<String, Long>()
        for (item in items) {
            val cnt = item.count.toLong().coerceAtLeast(0L)
            if (cnt <= 0L) continue
            val raw = item.label.trim()
            val lower = raw.lowercase()
            val display = if (raw.isEmpty() || raw == "-" || lower == "unknown" || lower == "unknow" || lower == "nouniform" || lower == "no_uniform") {
                if (isEn) "Wrong uniform" else "Đồng phục không đúng"
            } else {
                raw
            }
            merged[display] = (merged[display] ?: 0L) + cnt
        }

        return merged.entries
            .sortedByDescending { it.value }
            .take(limit)
            .mapIndexed { idx, (label, cnt) ->
                val isViolation = label.lowercase().let {
                    it.contains("không đúng") || it.contains("wrong") || it.contains("vi phạm") || it.contains("sai")
                }
                DashboardBarEntry(
                    key = "uniform_$label",
                    label = label,
                    value = cnt,
                    color = if (isViolation) ErrorRed else palette[idx % palette.size]
                )
            }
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
