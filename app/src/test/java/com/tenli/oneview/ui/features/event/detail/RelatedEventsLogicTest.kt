package com.tenli.oneview.ui.features.event.detail

import com.tenli.oneview.model.network.BsProfileModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.EventDataDetail
import com.tenli.oneview.model.network.FaceData
import com.tenli.oneview.model.network.PlateData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class RelatedEventsLogicTest {

    @Test
    fun plateEvent_usesDataSearchPlateQuery() {
        val event = EventData(
            id = 10,
            serviceId = 3,
            type = "sensor-license-plate",
            data = EventDataDetail(
                plate = PlateData(plate = " 30A-12345 ")
            )
        )

        val query = resolveRelatedEventsQuery(event, emptyList())
        assertEquals(
            RelatedEventsQuery.PlateSearch(plate = "30A-12345", serviceId = 3),
            query
        )
    }

    @Test
    fun plateEventWithoutPlateValue_returnsEmptyQuery() {
        val event = EventData(
            id = 11,
            serviceId = 3,
            type = "sensor-license-plate",
            data = EventDataDetail(plate = PlateData(plate = "  "))
        )

        val query = resolveRelatedEventsQuery(event, emptyList())
        assertEquals(RelatedEventsQuery.Empty, query)
    }

    @Test
    fun uniformEventWithFacePayload_takesUniformBranchBeforeFace() {
        val event = EventData(
            id = 20,
            serviceId = 2,
            type = "sensor-uniform-camera",
            data = EventDataDetail(
                face = FaceData(profileUUID = "prof-uniform-1", name = "Nguyen Van A")
            )
        )

        val query = resolveRelatedEventsQuery(event, emptyList())
        assertEquals(RelatedEventsQuery.Uniform(profileUuid = "prof-uniform-1"), query)
    }

    @Test
    fun faceEventWithDirectUuid_usesFaceDataApi() {
        val event = EventData(
            id = 30,
            serviceId = 5,
            type = "logic-face",
            data = EventDataDetail(
                face = FaceData(profileUUIDSnake = "uuid-face-001")
            )
        )

        val query = resolveRelatedEventsQuery(event, emptyList())
        assertEquals(RelatedEventsQuery.FaceByProfile(profileUuid = "uuid-face-001"), query)
    }

    @Test
    fun faceEventResolvesProfileUuidByProfileIdOrName() {
        val profiles = listOf(
            BsProfileModel(id = 7, uuid = "uuid-by-id", name = "Tran B"),
            BsProfileModel(id = 8, uuid = "uuid-by-name", name = "Le C")
        )
        val byIdEvent = EventData(
            id = 31,
            serviceId = 5,
            type = "sensor-face",
            data = EventDataDetail(face = FaceData(profileId = 7))
        )
        val byNameEvent = EventData(
            id = 32,
            serviceId = 5,
            type = "logic-face",
            data = EventDataDetail(face = FaceData(name = " le c "))
        )

        assertEquals(
            RelatedEventsQuery.FaceByProfile("uuid-by-id"),
            resolveRelatedEventsQuery(byIdEvent, profiles)
        )
        assertEquals(
            RelatedEventsQuery.FaceByProfile("uuid-by-name"),
            resolveRelatedEventsQuery(byNameEvent, profiles)
        )
    }

    @Test
    fun faceStrangerEvent_fallsBackToDataListByCameraAndType() {
        val event = EventData(
            id = 33,
            serviceId = 5,
            type = "sensor-face-unknown-camera",
            data = EventDataDetail(cameraUUID = "cam-uuid-9", isStranger = true)
        )

        val query = resolveRelatedEventsQuery(event, emptyList())
        assertEquals(
            RelatedEventsQuery.FaceStranger(
                serviceId = 5,
                eventType = "sensor-face-unknown-camera",
                cameraUuid = "cam-uuid-9"
            ),
            query
        )
    }

    @Test
    fun maskedFaceEvent_usesGenericBranchNotFaceDataApi() {
        val event = EventData(
            id = 40,
            serviceId = 4,
            type = "sensor-face-masked-camera",
            data = EventDataDetail(
                cameraUUID = "cam-mask-1",
                face = FaceData(profileUUID = "should-not-use-face-api")
            )
        )

        val query = resolveRelatedEventsQuery(event, emptyList())
        assertEquals(
            RelatedEventsQuery.Generic(
                serviceId = 4,
                eventType = "sensor-face-masked-camera",
                cameraUuid = "cam-mask-1"
            ),
            query
        )
    }

    @Test
    fun genericPostProcess_filtersByCameraBackfillsServiceIdDeduplicatesAndSortsDesc() {
        val target = EventData(
            id = 100,
            serviceId = 9,
            type = "sensor-helmet-camera",
            time = 1_700_000_200.0,
            data = EventDataDetail(cameraUUID = "cam-A")
        )
        val query = resolveRelatedEventsQuery(target, emptyList())
        val raw = listOf(
            // Older event on same camera without serviceId -> should get serviceId=9 backfilled
            EventData(
                id = 98,
                serviceId = 0,
                type = "sensor-helmet-camera",
                time = 1_700_000_100.0,
                data = EventDataDetail(cameraUUID = "cam-A")
            ),
            // Different camera -> filtered out for generic AI
            EventData(
                id = 99,
                serviceId = 9,
                type = "sensor-helmet-camera",
                time = 1_700_000_150.0,
                data = EventDataDetail(cameraUUID = "cam-B")
            ),
            // Target event + duplicate entry
            target,
            target.copy()
        )

        val result = postProcessRelatedEvents(
            rawEvents = raw,
            targetEvent = target,
            query = query,
            isPermitted = { true }
        )

        assertEquals(listOf(100, 98), result.map { it.id })
        assertEquals(9, result[1].serviceId)
    }

    @Test
    fun computeJourneyTimeRangeSec_matchesOneViewPeriods() {
        val fixedNow = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 5, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val (todayFrom, todayTo) = computeJourneyTimeRangeSec(
            period = JourneyPeriod.TODAY,
            customDateStartMs = 0L,
            customDateEndMs = 0L,
            customRangeFromMs = 0L,
            customRangeToMs = 0L,
            nowMillis = fixedNow
        )
        assertEquals(86_399L, todayTo - todayFrom)

        val (sevenFrom, sevenTo) = computeJourneyTimeRangeSec(
            period = JourneyPeriod.LAST_7_DAYS,
            customDateStartMs = 0L,
            customDateEndMs = 0L,
            customRangeFromMs = 0L,
            customRangeToMs = 0L,
            nowMillis = fixedNow
        )
        // 7 inclusive days: 6 * 86400 + 86399 (or DST-adjusted +/- 3600)
        assertTrue((sevenTo - sevenFrom) in (7 * 86_400L - 3601L)..(7 * 86_400L + 3601L))
        assertEquals(todayTo, sevenTo)
    }
}
