package com.tenli.oneview.ui.features.dashboard

import androidx.compose.ui.graphics.Color
import com.tenli.oneview.model.network.BsProfileGroupConfig
import com.tenli.oneview.model.network.BsProfileGroupConfigUi
import com.tenli.oneview.model.network.BsProfileGroupModel
import com.tenli.oneview.model.network.EventProfileGroupCountModel
import com.tenli.oneview.model.network.EventProfileGroupRecursiveCount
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
    fun cameraBarsAndFaceGroupBars_respectPermissionsAndSortDescending() {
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

        val groups = listOf(
            BsProfileGroupModel(
                id = 1,
                uuid = "g-vip",
                name = "VIP",
                config = BsProfileGroupConfig(ui = BsProfileGroupConfigUi(color = "#10B981"))
            )
        )
        val groupCounts = listOf(
            EventProfileGroupCountModel(
                groupId = 1,
                groupUuid = "g-vip",
                count = 4.0,
                recursive = EventProfileGroupRecursiveCount(count = 18.0, pcount = 6.0)
            )
        )
        val faceBars = AiDashboardDataUtils.buildFaceGroupBars(
            groupCounts = groupCounts,
            profileGroups = groups,
            strangerCount = 25L,
            isEn = false
        )
        assertEquals(2, faceBars.size)
        assertEquals("Người lạ", faceBars[0].label)
        assertEquals(25L, faceBars[0].value)
        assertEquals("VIP", faceBars[1].label)
        assertEquals(18L, faceBars[1].value)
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
