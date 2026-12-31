package com.tenli.oneview.ui.features.dashboard

import androidx.compose.ui.graphics.Color
import com.tenli.oneview.model.network.BsProfileGroupConfig
import com.tenli.oneview.model.network.BsProfileGroupConfigUi
import com.tenli.oneview.model.network.BsProfileGroupModel
import com.tenli.oneview.model.network.BsProfileModel
import com.tenli.oneview.model.network.EventProfileGroupCountModel
import com.tenli.oneview.model.network.EventProfileGroupRecursiveCount
import com.tenli.oneview.model.network.UniformCountByLabelModel
import com.tenli.oneview.model.network.VehicleCountByPrefixModel
import com.tenli.oneview.model.network.VehicleQuickCountModel
import com.tenli.oneview.model.network.VmsEventCountByCameraModel
import com.tenli.oneview.model.network.VmsEventStatisticalOverTimeModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AiDashboardDataUtilsTest {

    @Test
    fun hourlyBucketsAndPeakHours_matchTenliOneView() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 26, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val fromMs = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        val toMs = cal.timeInMillis

        val buckets = AiDashboardDataUtils.buildChartBuckets(fromMs, toMs)
        assertTrue(buckets.isHourly)
        assertEquals(24, buckets.labels.size)
        assertEquals("00:00", buckets.labels.first())
        assertEquals("23:00", buckets.labels.last())

        val raw = listOf(
            VmsEventStatisticalOverTimeModel(hour = 8, value = "12"),
            VmsEventStatisticalOverTimeModel(hour = 8, value = "5"),
            VmsEventStatisticalOverTimeModel(hour = 15, value = "24"),
            VmsEventStatisticalOverTimeModel(hour = 19, value = "9")
        )
        val trend = AiDashboardDataUtils.aggregateTrendSeries(raw, buckets)
        assertEquals(17, trend[8])
        assertEquals(24, trend[15])
        assertEquals(9, trend[19])

        val peaksVi = AiDashboardDataUtils.computePeakHours(trend, isHourly = true, isEn = false)
        assertEquals("08:00", peaksVi.morningPeak)
        assertEquals("15:00", peaksVi.afternoonPeak)

        val multiDayVi = AiDashboardDataUtils.computePeakHours(trend, isHourly = false, isEn = false)
        assertEquals("Chỉ tính theo ngày", multiDayVi.morningPeak)
        val multiDayEn = AiDashboardDataUtils.computePeakHours(trend, isHourly = false, isEn = true)
        assertEquals("Daily only", multiDayEn.afternoonPeak)
    }

    @Test
    fun dayPeriodPeakHours_matchTenliOneViewLprLogic() {
        val counts = MutableList(24) { 0 }.apply {
            this[7] = 14
            this[11] = 14 // tie with 07:00 -> earlier hour 07:00 wins
            this[12] = 10
            this[17] = 22 // afternoon boundary: 12:00..17:59
            this[18] = 30 // evening boundary: 18:00..23:59 (must NOT affect afternoon)
            this[21] = 25
        }
        val peaks = AiDashboardDataUtils.computeDayPeriodPeakHours(counts, isHourly = true, isEn = false)
        assertEquals("07:00", peaks.morningPeak)
        assertEquals("17:00", peaks.afternoonPeak)
        assertEquals("18:00", peaks.eveningPeak)

        val morningOnly = MutableList(24) { 0 }.apply { this[9] = 5 }
        val partial = AiDashboardDataUtils.computeDayPeriodPeakHours(morningOnly, isHourly = true, isEn = true)
        assertEquals("09:00", partial.morningPeak)
        assertEquals("--:--", partial.afternoonPeak)
        assertEquals("--:--", partial.eveningPeak)

        val multiDayVi = AiDashboardDataUtils.computeDayPeriodPeakHours(counts, isHourly = false, isEn = false)
        assertEquals("Chỉ tính theo ngày", multiDayVi.morningPeak)
        assertEquals("Chỉ tính theo ngày", multiDayVi.afternoonPeak)
        assertEquals("Chỉ tính theo ngày", multiDayVi.eveningPeak)

        val multiDayEn = AiDashboardDataUtils.computeDayPeriodPeakHours(counts, isHourly = false, isEn = true)
        assertEquals("Daily only", multiDayEn.morningPeak)
        assertEquals("Daily only", multiDayEn.afternoonPeak)
        assertEquals("Daily only", multiDayEn.eveningPeak)
    }

    @Test
    fun resolveLprTotalVehicles_matchesTenliOneViewPrecedence() {
        val withAll = listOf(
            VehicleQuickCountModel(label = "all", count = 128.0),
            VehicleQuickCountModel(label = "car", count = 50.0)
        )
        assertEquals(
            128L,
            AiDashboardDataUtils.resolveLprTotalVehicles(
                quickCounts = withAll,
                trendCounts = listOf(10, 20, 30),
                overviewTotal = 99L
            )
        )

        val withoutAll = listOf(
            VehicleQuickCountModel(label = "car", count = 30.0),
            VehicleQuickCountModel(label = "motorbike", count = 20.0)
        )
        // Without "all", prefer trend sum if > 0
        assertEquals(
            60L,
            AiDashboardDataUtils.resolveLprTotalVehicles(
                quickCounts = withoutAll,
                trendCounts = listOf(10, 20, 30),
                overviewTotal = 99L
            )
        )
        // If trend sum == 0, fall back to sum of quickCounts
        assertEquals(
            50L,
            AiDashboardDataUtils.resolveLprTotalVehicles(
                quickCounts = withoutAll,
                trendCounts = listOf(0, 0, 0),
                overviewTotal = 99L
            )
        )
        // If both quickCounts and trend are empty, fall back to overviewTotal
        assertEquals(
            99L,
            AiDashboardDataUtils.resolveLprTotalVehicles(
                quickCounts = emptyList(),
                trendCounts = emptyList(),
                overviewTotal = 99L
            )
        )
    }

    @Test
    fun dailyBucketsAndAggregation_groupByDateCorrectly() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val fromMs = cal.timeInMillis
        cal.set(2026, Calendar.DECEMBER, 26, 23, 59, 59)
        val toMs = cal.timeInMillis

        val buckets = AiDashboardDataUtils.buildChartBuckets(fromMs, toMs)
        assertFalse(buckets.isHourly)
        assertEquals(7, buckets.labels.size)
        assertEquals("20/12", buckets.labels.first())
        assertEquals("26/12", buckets.labels.last())

        val raw = listOf(
            VmsEventStatisticalOverTimeModel(date = "2026-12-20", value = "4"),
            VmsEventStatisticalOverTimeModel(date = "2026-12-20T10:00:00Z", value = "6"),
            VmsEventStatisticalOverTimeModel(date = "2026-12-26", value = "19")
        )
        val trend = AiDashboardDataUtils.aggregateTrendSeries(raw, buckets)
        assertEquals(10, trend[0])
        assertEquals(19, trend[6])
    }

    @Test
    fun vehicleAndProvinceStats_matchLprDashboardLogic() {
        val quick = listOf(
            VehicleQuickCountModel(label = "all", count = 120.0),
            VehicleQuickCountModel(label = "car", count = 45.0),
            VehicleQuickCountModel(label = "truck", count = 15.0),
            VehicleQuickCountModel(label = "motorbike", count = 35.0),
            VehicleQuickCountModel(label = "person-motorbike", count = 25.0)
        )
        val breakdown = AiDashboardDataUtils.buildVehicleBreakdown(quick)
        assertEquals(120L, breakdown.total)
        assertEquals(45L, breakdown.cars)
        assertEquals(15L, breakdown.trucks)
        assertEquals(60L, breakdown.motorbikes)

        val prefixes = listOf(
            VehicleCountByPrefixModel(platePrefix = "29", count = 20.0),
            VehicleCountByPrefixModel(platePrefix = "30", count = 15.0),
            VehicleCountByPrefixModel(platePrefix = "51", count = 28.0),
            VehicleCountByPrefixModel(platePrefix = "999", count = 3.0)
        )
        val bars = AiDashboardDataUtils.buildProvinceBars(prefixes, Color.Blue, "Không rõ")
        assertEquals(3, bars.size)
        assertEquals("Hà Nội", bars[0].label)
        assertEquals(35L, bars[0].value)
        assertEquals("TP. Hồ Chí Minh", bars[1].label)
        assertEquals(28L, bars[1].value)
        assertEquals("Không rõ", bars[2].label)
        assertEquals(3L, bars[2].value)
    }

    @Test
    fun cameraBars_respectPermissionsAndSortDescending() {
        val rawCams = listOf(
            VmsEventCountByCameraModel("cam-a", 12.0),
            VmsEventCountByCameraModel("cam-b", 30.0),
            VmsEventCountByCameraModel("cam-c", 5.0)
        )
        val names = mapOf("cam-a" to "Cổng chính", "cam-b" to "Bãi xe", "cam-c" to "Kho")
        val restricted = AiDashboardDataUtils.buildCameraBars(
            rawCounts = rawCams,
            cameraNameMap = names,
            allowedCameraUuidsLower = setOf("cam-a", "cam-c"),
            barColor = Color.Red,
            unknownLabel = "Camera"
        )
        assertEquals(2, restricted.size)
        assertEquals("Cổng chính", restricted[0].label)
        assertEquals(12L, restricted[0].value)
        assertEquals("Kho", restricted[1].label)

        val dual = AiDashboardDataUtils.buildDualCameraBars(
            inCounts = listOf(VmsEventCountByCameraModel("cam-a", 14.0)),
            outCounts = listOf(VmsEventCountByCameraModel("cam-a", 11.0)),
            cameraNameMap = names,
            allowedCameraUuidsLower = null,
            inColor = Color.Green,
            outColor = Color.Yellow,
            unknownLabel = "Camera"
        )
        assertEquals(1, dual.size)
        assertEquals(14L, dual[0].value)
        assertEquals(11L, dual[0].secondaryValue)
    }

    @Test
    fun vehicleTypeBarsAndNumericBreakdown_matchTenliOneViewVehicleEvent() {
        val raw = listOf(
            VehicleQuickCountModel(label = "all", count = 100.0),
            VehicleQuickCountModel(label = "total", count = 100.0),
            VehicleQuickCountModel(label = "2", count = 30.0), // car
            VehicleQuickCountModel(label = "car", count = 10.0), // merged into car => 40
            VehicleQuickCountModel(label = "3", count = 20.0), // motorbike
            VehicleQuickCountModel(label = "4", count = 15.0), // person-motorbike -> motorbike
            VehicleQuickCountModel(label = "motobike", count = 5.0), // alias -> motorbike => 40
            VehicleQuickCountModel(label = "7", count = 12.0), // truck
            VehicleQuickCountModel(label = "5", count = 3.0), // bus
            VehicleQuickCountModel(label = "xe buýt", count = 2.0), // bus => 5
            VehicleQuickCountModel(label = "6", count = 4.0), // person-bicycle -> bicycle
            VehicleQuickCountModel(label = "8", count = 2.0), // excavator
            VehicleQuickCountModel(label = "unknown", count = 1.0),
            VehicleQuickCountModel(label = "", count = 1.0), // merged into __unknown__ => 2
            VehicleQuickCountModel(label = "1", count = 0.0) // ignored (<= 0)
        )

        val bars = AiDashboardDataUtils.buildVehicleTypeBars(raw)
        assertEquals(7, bars.size)

        // Tie on count=40 broken by labelId: car (2) before motorbike (3)
        assertEquals("car", bars[0].key)
        assertEquals("Ô tô", bars[0].label)
        assertEquals("Car", bars[0].labelEn)
        assertEquals(40L, bars[0].value)
        assertEquals(Color(0xFF9333EA), bars[0].color)

        assertEquals("motorbike", bars[1].key)
        assertEquals("Xe máy", bars[1].label)
        assertEquals("Motorbike", bars[1].labelEn)
        assertEquals(40L, bars[1].value)
        assertEquals(Color(0xFFC84B11), bars[1].color)

        assertEquals("truck", bars[2].key)
        assertEquals(12L, bars[2].value)
        assertEquals(Color(0xFFC81E3A), bars[2].color)

        assertEquals("bus", bars[3].key)
        assertEquals(5L, bars[3].value)
        assertEquals(Color(0xFFDB2777), bars[3].color)

        assertEquals("bicycle", bars[4].key)
        assertEquals(4L, bars[4].value)
        assertEquals(Color(0xFF15803D), bars[4].color)

        // Tie on count=2: known excavator (labelId=8) before unknown (labelId=null)
        assertEquals("excavator", bars[5].key)
        assertEquals(2L, bars[5].value)
        assertEquals(Color(0xFFA16207), bars[5].color)

        assertEquals("__unknown__", bars[6].key)
        assertEquals("Không xác định", bars[6].label)
        assertEquals("Unknown", bars[6].labelEn)
        assertEquals(2L, bars[6].value)

        // Numeric labels also counted in buildVehicleBreakdown
        val breakdown = AiDashboardDataUtils.buildVehicleBreakdown(
            listOf(
                VehicleQuickCountModel(label = "2", count = 18.0),
                VehicleQuickCountModel(label = "3", count = 22.0),
                VehicleQuickCountModel(label = "4", count = 8.0),
                VehicleQuickCountModel(label = "7", count = 5.0)
            )
        )
        assertEquals(53L, breakdown.total)
        assertEquals(18L, breakdown.cars)
        assertEquals(30L, breakdown.motorbikes)
        assertEquals(5L, breakdown.trucks)
    }

    @Test
    fun faceGroupRecognitionEntries_drillDownSingleEmptyRootAndClampIdentified() {
        val defaultGroup = BsProfileGroupModel(id = 0, uuid = "g-default", name = "default")
        val rootGroup = BsProfileGroupModel(
            id = 1,
            uuid = "g-root",
            name = "Công ty",
            config = BsProfileGroupConfig(ui = BsProfileGroupConfigUi(color = "#10B981"))
        )
        val childA = BsProfileGroupModel(
            id = 2,
            uuid = "g-a",
            name = "Phòng Kỹ thuật",
            parentUuid = "g-root",
            config = BsProfileGroupConfig(ui = BsProfileGroupConfigUi(color = "#3B82F6"))
        )
        val childB = BsProfileGroupModel(
            id = 3,
            uuid = "g-b",
            name = "Phòng Kinh doanh",
            parentUuid = "g-root" // inherits parent color #10B981
        )
        val grandChildB = BsProfileGroupModel(
            id = 4,
            uuid = "g-b-sub",
            name = "Team Bắc",
            parentUuid = "g-b"
        )

        val profiles = listOf(
            BsProfileModel(id = 101, name = "A1", groups = listOf(childA)),
            BsProfileModel(id = 102, name = "A2", groups = listOf(childA)),
            BsProfileModel(id = 103, name = "A3", groupIds = listOf(2)),
            BsProfileModel(id = 104, name = "B1", groups = listOf(childB)),
            BsProfileModel(id = 105, name = "B2", groups = listOf(grandChildB))
        )

        val groupCounts = listOf(
            EventProfileGroupCountModel(
                groupId = 2,
                groupUuid = "g-a",
                count = 10.0,
                recursive = EventProfileGroupRecursiveCount(count = 10.0, pcount = 2.0)
            ),
            EventProfileGroupCountModel(
                groupId = 3,
                groupUuid = "g-b",
                count = 5.0,
                recursive = EventProfileGroupRecursiveCount(count = 5.0, pcount = 5.0) // exceeds total=2, must clamp
            )
        )

        val entries = AiDashboardDataUtils.buildFaceGroupRecognitionEntries(
            groupCounts = groupCounts,
            profileGroups = listOf(defaultGroup, rootGroup, childA, childB, grandChildB),
            profiles = profiles,
            fallbackColor = Color.Gray
        )

        // Single empty root drills down to childA and childB (excludes default)
        assertEquals(2, entries.size)
        assertEquals("Phòng Kỹ thuật", entries[0].name)
        assertEquals(3, entries[0].total)
        assertEquals(2, entries[0].identified)
        assertEquals(1, entries[0].unidentified)
        assertEquals(Color(0xFF3B82F6), entries[0].color)

        assertEquals("Phòng Kinh doanh", entries[1].name)
        assertEquals(2, entries[1].total) // includes grandChildB profile
        assertEquals(2, entries[1].identified) // clamped to total
        assertEquals(0, entries[1].unidentified)
        assertEquals(Color(0xFF10B981), entries[1].color) // inherited from rootGroup

        // If root itself has a direct profile, do NOT drill down
        val profilesWithDirectRoot = profiles + BsProfileModel(id = 106, name = "CEO", groups = listOf(rootGroup))
        val nonDrilled = AiDashboardDataUtils.buildFaceGroupRecognitionEntries(
            groupCounts = listOf(
                EventProfileGroupCountModel(
                    groupId = 1,
                    groupUuid = "g-root",
                    recursive = EventProfileGroupRecursiveCount(count = 20.0, pcount = 4.0)
                )
            ),
            profileGroups = listOf(defaultGroup, rootGroup, childA, childB, grandChildB),
            profiles = profilesWithDirectRoot,
            fallbackColor = Color.Gray
        )
        assertEquals(1, nonDrilled.size)
        assertEquals("Công ty", nonDrilled[0].name)
        assertEquals(6, nonDrilled[0].total)
        assertEquals(4, nonDrilled[0].identified)
        assertEquals(2, nonDrilled[0].unidentified)
    }

    @Test
    fun uniformKpiCounts_parsesAndAccumulatesDuplicateVariantLabels() {
        val counts = AiDashboardDataUtils.buildUniformKpiCounts(
            listOf(
                UniformCountByLabelModel(label = "all", count = 88.0),
                UniformCountByLabelModel(label = "noUniform", count = 12.0),
                UniformCountByLabelModel(label = "no_uniform", count = 3.0),
                UniformCountByLabelModel(label = "no_mask", count = 7.0),
                UniformCountByLabelModel(label = "noMask", count = 2.0)
            )
        )
        assertEquals(88L, counts.total)
        assertEquals(15L, counts.noUniform)
        assertEquals(9L, counts.noMask)
    }

    @Test
    fun formatCompactAxisTick_usesUsDecimalEvenUnderVietnameseLocale() {
        val prevLocale = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("vi-VN"))
            assertEquals("1k", formatCompactAxisTick(1000))
            assertEquals("1.5k", formatCompactAxisTick(1500))
            assertEquals("2M", formatCompactAxisTick(2_000_000))
            assertEquals("1.2M", formatCompactAxisTick(1_200_000))
            assertEquals("950", formatCompactAxisTick(950))
        } finally {
            java.util.Locale.setDefault(prevLocale)
        }
    }

    @Test
    fun niceAxisCeiling_returnsCleanUpperBounds() {
        assertEquals(4, niceAxisCeiling(0))
        assertEquals(4, niceAxisCeiling(3))
        assertEquals(8, niceAxisCeiling(7))
        assertEquals(25, niceAxisCeiling(23))
        assertEquals(150, niceAxisCeiling(134))
    }
}
