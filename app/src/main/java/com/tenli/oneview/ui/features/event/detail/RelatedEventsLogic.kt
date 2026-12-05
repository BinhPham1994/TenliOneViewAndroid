package com.tenli.oneview.ui.features.event.detail

import com.tenli.oneview.model.network.BsProfileModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.ui.features.event.EventDescendingComparator
import com.tenli.oneview.ui.features.event.cameraUuidOrNull
import com.tenli.oneview.ui.features.event.directProfileId
import com.tenli.oneview.ui.features.event.directProfileUuid
import com.tenli.oneview.ui.features.event.moveToStartOfDay
import com.tenli.oneview.ui.features.event.uniqueKey
import com.tenli.oneview.ui.features.home.TimeFilter
import com.tenli.oneview.ui.utils.AiTypeHelper
import java.util.Calendar

/**
 * Khoảng thời gian lọc cho danh sách "Sự kiện liên quan" (khớp `journeyFilters.period` trên OneView).
 */
enum class JourneyPeriod(val code: String, val timeFilter: TimeFilter) {
    TODAY("1d", TimeFilter.TODAY),
    YESTERDAY("2d", TimeFilter.YESTERDAY),
    LAST_7_DAYS("7d", TimeFilter.LAST_7_DAYS),
    CUSTOM_DATE("date", TimeFilter.CUSTOM_DATE),
    CUSTOM_RANGE("custom", TimeFilter.CUSTOM_RANGE);

    fun label(isEn: Boolean): String = if (isEn) timeFilter.titleEn else timeFilter.title

    fun formatDisplayLabel(
        isEn: Boolean,
        customDateStartMs: Long,
        customRangeFromMs: Long,
        customRangeToMs: Long
    ): String = TimeFilter.formatDisplayLabel(
        filter = timeFilter,
        isEn = isEn,
        customDateStartMs = customDateStartMs,
        customRangeFromMs = customRangeFromMs,
        customRangeToMs = customRangeToMs
    )

    fun cacheCode(
        customDateStartMs: Long,
        customRangeFromMs: Long,
        customRangeToMs: Long
    ): String = when (this) {
        CUSTOM_DATE -> "${code}_$customDateStartMs"
        CUSTOM_RANGE -> "${code}_${customRangeFromMs}_$customRangeToMs"
        else -> code
    }
}

/**
 * Chiến lược gọi API lấy danh sách Sự kiện liên quan khớp 100% với `useRelatedEvents.ts` trên OneView:
 * 1. Biển số (LPR) -> `POST Data/api/DataSearch` (`PlateSearch`)
 * 2. Đồng phục (Uniform, ưu tiên trước Face vì có thể kèm `data.face`) -> `GET ts/api/v1/e/uniform/get-data` (`Uniform`)
 * 3. Khuôn mặt (Face, loại trừ `face-masked` / `no-mask`) -> `GET Data/api/FaceData/{profileUUID}` (`FaceByProfile`)
 *    hoặc `GET Data/api/Data` theo camera & type nếu là người lạ chưa có `profileUUID` (`FaceStranger`)
 * 4. Các bài AI còn lại (Generic AI, bao gồm `face-masked` / `no-mask`) -> `GET Data/api/Data` (`Generic`)
 */
internal sealed interface RelatedEventsQuery {
    data class PlateSearch(
        val plate: String,
        val serviceId: Int?
    ) : RelatedEventsQuery

    data class Uniform(
        val profileUuid: String?
    ) : RelatedEventsQuery

    data class FaceByProfile(
        val profileUuid: String
    ) : RelatedEventsQuery

    data class FaceStranger(
        val serviceId: Int?,
        val eventType: String,
        val cameraUuid: String?
    ) : RelatedEventsQuery

    data class Generic(
        val serviceId: Int?,
        val eventType: String,
        val cameraUuid: String?
    ) : RelatedEventsQuery

    data object Empty : RelatedEventsQuery
}

internal fun isMaskedFaceEventType(typeLower: String): Boolean =
    typeLower.contains("face-masked") || typeLower.contains("no-mask") || typeLower.contains("no_mask")

internal fun isUniformEventType(typeLower: String): Boolean =
    typeLower.contains("uniform") || typeLower.contains("clothing")

internal fun isPlateRelatedEvent(event: EventData): Boolean {
    val typeLower = event.type.lowercase()
    return typeLower == "sensor-license-plate" ||
        typeLower.contains("plate") ||
        typeLower.contains("lpr") ||
        !event.data?.plate?.plate.isNullOrBlank()
}

internal fun isFaceRelatedEvent(event: EventData): Boolean {
    val typeLower = event.type.lowercase()
    if (isPlateRelatedEvent(event) || isUniformEventType(typeLower) || isMaskedFaceEventType(typeLower)) {
        return false
    }
    val d = event.data
    return typeLower == "logic-face" ||
        typeLower == "sensor-face" ||
        typeLower == "sensor-face-unknown-camera" ||
        typeLower.contains("face") ||
        d?.face != null ||
        !d?.profileUUID.isNullOrBlank() ||
        !d?.profileUUIDUpper.isNullOrBlank() ||
        !d?.profileUUIDSnake.isNullOrBlank() ||
        !event.profileUUID.isNullOrBlank() ||
        !event.profileUUIDUpper.isNullOrBlank() ||
        !event.profileUUIDSnake.isNullOrBlank()
}

internal fun resolveRelatedProfileUuid(
    event: EventData,
    profiles: List<BsProfileModel>,
    allowNameFallback: Boolean
): String {
    val direct = event.directProfileUuid()
    if (direct.isNotEmpty()) return direct

    val profileId = event.directProfileId
    if (profileId != null) {
        val byId = profiles.find { it.id == profileId }?.uuid?.trim().orEmpty()
        if (byId.isNotEmpty()) return byId
    }

    if (allowNameFallback && !AiTypeHelper.isStranger(event)) {
        val d = event.data
        val rawName = listOf(
            d?.face?.name,
            d?.face?.profileName,
            d?.name,
            event.name
        ).firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
        if (rawName.isNotEmpty()) {
            val byName = profiles.find {
                it.name.trim().equals(rawName, ignoreCase = true)
            }?.uuid?.trim().orEmpty()
            if (byName.isNotEmpty()) return byName
        }
    }

    return ""
}

internal fun resolveRelatedEventsQuery(
    event: EventData,
    profiles: List<BsProfileModel>
): RelatedEventsQuery {
    val typeLower = event.type.lowercase()
    val evData = event.data
    val serviceId = event.serviceId.takeIf { it > 0 }
    val cameraUuid = event.cameraUuidOrNull

    // 1. Biển số / LPR -> POST Data/api/DataSearch
    if (isPlateRelatedEvent(event)) {
        val plate = listOf(
            evData?.plate?.plate,
            evData?.plate?.number,
            event.plate
        ).firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
        return if (plate.isNotEmpty()) {
            RelatedEventsQuery.PlateSearch(plate = plate, serviceId = serviceId)
        } else {
            RelatedEventsQuery.Empty
        }
    }

    // 2. Đồng phục (Uniform) — đứng trước nhánh Face vì sự kiện Đồng phục có thể kèm data.face/profileUUID
    if (isUniformEventType(typeLower)) {
        val profileUuid = resolveRelatedProfileUuid(event, profiles, allowNameFallback = false)
        return RelatedEventsQuery.Uniform(profileUuid = profileUuid.ifEmpty { null })
    }

    // 3. Nhận diện khuôn mặt (loại trừ face-masked / no-mask) -> GET Data/api/FaceData/{profileUUID}
    if (isFaceRelatedEvent(event)) {
        val profileUuid = resolveRelatedProfileUuid(event, profiles, allowNameFallback = true)
        return if (profileUuid.isNotEmpty()) {
            RelatedEventsQuery.FaceByProfile(profileUuid = profileUuid)
        } else {
            RelatedEventsQuery.FaceStranger(
                serviceId = serviceId,
                eventType = event.type.ifBlank { "sensor-face-unknown-camera" },
                cameraUuid = cameraUuid
            )
        }
    }

    // 4. Các bài AI còn lại (bao gồm face-masked / no-mask) -> GET Data/api/Data
    return RelatedEventsQuery.Generic(
        serviceId = serviceId,
        eventType = event.type,
        cameraUuid = cameraUuid
    )
}

internal fun postProcessRelatedEvents(
    rawEvents: List<EventData>,
    targetEvent: EventData,
    query: RelatedEventsQuery,
    isPermitted: (EventData) -> Boolean
): List<EventData> {
    val filterCameraUuid = (query as? RelatedEventsQuery.Generic)?.cameraUuid
    return rawEvents
        .asSequence()
        .map { item ->
            if (item.serviceId <= 0 && targetEvent.serviceId > 0) {
                item.copy(serviceId = targetEvent.serviceId)
            } else {
                item
            }
        }
        .filter { item ->
            item.id == targetEvent.id || isPermitted(item)
        }
        .filter { item ->
            if (filterCameraUuid.isNullOrBlank()) return@filter true
            val cId = item.cameraUuidOrNull
            cId.isNullOrBlank() || cId.equals(filterCameraUuid, ignoreCase = true)
        }
        .distinctBy { it.uniqueKey() }
        .sortedWith(EventDescendingComparator)
        .toList()
}

/** Tính cặp `[fromSec, toSec]` khớp `getJourneyTimeRange` trong `useTimeRange.ts` của OneView. */
internal fun computeJourneyTimeRangeSec(
    period: JourneyPeriod,
    customDateStartMs: Long,
    customDateEndMs: Long,
    customRangeFromMs: Long,
    customRangeToMs: Long,
    nowMillis: Long = System.currentTimeMillis()
): Pair<Long, Long> {
    val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    fun endOfCurrentDaySec(): Long {
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        return cal.timeInMillis / 1000L
    }
    return when (period) {
        JourneyPeriod.TODAY -> {
            val fromSec = cal.moveToStartOfDay() / 1000L
            val toSec = endOfCurrentDaySec()
            Pair(fromSec, toSec)
        }
        JourneyPeriod.YESTERDAY -> {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val fromSec = cal.moveToStartOfDay() / 1000L
            val toSec = endOfCurrentDaySec()
            Pair(fromSec, toSec)
        }
        JourneyPeriod.LAST_7_DAYS -> {
            val toSec = endOfCurrentDaySec()
            cal.add(Calendar.DAY_OF_YEAR, -6)
            val fromSec = cal.moveToStartOfDay() / 1000L
            Pair(fromSec, toSec)
        }
        JourneyPeriod.CUSTOM_DATE -> Pair(customDateStartMs / 1000L, customDateEndMs / 1000L)
        JourneyPeriod.CUSTOM_RANGE -> Pair(customRangeFromMs / 1000L, customRangeToMs / 1000L)
    }
}

internal fun defaultStartOfDayMs(nowMillis: Long = System.currentTimeMillis()): Long =
    Calendar.getInstance().apply { timeInMillis = nowMillis }.moveToStartOfDay()

internal fun defaultEndOfDayMs(nowMillis: Long = System.currentTimeMillis()): Long =
    Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

internal fun normalizeCustomRangeMs(fromMillis: Long, toMillis: Long): Pair<Long, Long> {
    val rawFrom = minOf(fromMillis, toMillis)
    val rawTo = maxOf(fromMillis, toMillis)
    val normalizedFrom = Calendar.getInstance().apply {
        timeInMillis = rawFrom
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val normalizedTo = Calendar.getInstance().apply {
        timeInMillis = rawTo
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis
    return Pair(normalizedFrom, normalizedTo)
}
