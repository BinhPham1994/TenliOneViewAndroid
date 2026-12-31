package com.tenli.oneview.ui.features.dashboard

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.tenli.oneview.model.network.AIServiceModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.theme.BrandAccent
import com.tenli.oneview.ui.theme.OrangeDeep
import com.tenli.oneview.ui.utils.AiModuleOption

enum class DashboardKpiIcon {
    TOTAL,
    MORNING_PEAK,
    AFTERNOON_PEAK,
    EVENING_PEAK,
    ACTIVE_CAMERAS,
    CAR,
    TRUCK,
    MOTORBIKE,
    USERS,
    STRANGER,
    PERSON_IN,
    PERSON_OUT,
    BALANCE,
    ALERT,
    FLAME,
    SHIELD_CHECK,
    SHIELD_ALERT
}

@Immutable
data class DashboardKpiCardModel(
    val id: String,
    val labelVi: String,
    val labelEn: String,
    val valueVi: String,
    val valueEn: String = valueVi,
    val accentColor: Color,
    val icon: DashboardKpiIcon
)

enum class DashboardTrendMode {
    SINGLE_AREA_LINE,
    DUAL_IN_OUT_BAR
}

enum class DashboardSecondaryChartType {
    NONE,
    HORIZONTAL_BAR,
    GROUP_RECOGNITION
}

enum class DashboardSecondaryChartPlacement {
    BEFORE_CAMERA,
    AFTER_CAMERA
}

@Immutable
data class AiDashboardUiState(
    val isLoading: Boolean = true,
    val isKpiLoading: Boolean = true,
    val isTrendLoading: Boolean = true,
    val isSecondaryChartLoading: Boolean = false,
    val isCameraChartLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val availableModules: List<AiModuleOption> = emptyList(),
    val selectedModule: AiModuleOption? = null,
    val selectedTimeFilter: TimeFilter = TimeFilter.TODAY,
    val customDateStartMs: Long = TimeFilter.customDateStartMs,
    val customDateEndMs: Long = TimeFilter.customDateEndMs,
    val customRangeFromMs: Long = TimeFilter.customRangeFromMs,
    val customRangeToMs: Long = TimeFilter.customRangeToMs,
    val selectedServiceId: Int? = null,
    val aiServices: List<AIServiceModel> = emptyList(),
    val cameraNameMap: Map<String, String> = emptyMap(),
    val moduleEventCountsToday: Map<String, Long> = emptyMap(),
    val kpiCards: List<DashboardKpiCardModel> = emptyList(),
    val trendMode: DashboardTrendMode = DashboardTrendMode.SINGLE_AREA_LINE,
    val trendLabels: List<String> = emptyList(),
    val isHourlyTrend: Boolean = true,
    val primaryTrendValues: List<Int> = emptyList(),
    val secondaryTrendValues: List<Int> = emptyList(),
    val primaryTrendColor: Color = BrandAccent,
    val secondaryTrendColor: Color = OrangeDeep,
    val trendTitleVi: String = "",
    val trendTitleEn: String = "",
    val secondaryChartType: DashboardSecondaryChartType = DashboardSecondaryChartType.NONE,
    val secondaryChartPlacement: DashboardSecondaryChartPlacement = DashboardSecondaryChartPlacement.BEFORE_CAMERA,
    val secondaryChartTitleVi: String = "",
    val secondaryChartTitleEn: String = "",
    val secondaryChartBars: List<DashboardBarEntry> = emptyList(),
    val faceGroupRecognitionEntries: List<DashboardGroupRecognitionEntry> = emptyList(),
    val cameraChartTitleVi: String = "",
    val cameraChartTitleEn: String = "",
    val cameraChartIsDual: Boolean = false,
    val cameraChartBars: List<DashboardBarEntry> = emptyList(),
    val recentEvents: List<EventData> = emptyList()
)
