package com.tenli.oneview.ui.utils

import androidx.compose.ui.graphics.Color
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.tenli.oneview.model.network.AiModuleConfigItem
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.EventDataDetail
import com.tenli.oneview.model.network.FaceData
import com.tenli.oneview.model.network.ModulesConfigModel
import com.tenli.oneview.ui.features.event.detail.buildEventDetailDisplay
import com.tenli.oneview.ui.features.event.detail.resolvePwaAiTaskTitle
import com.tenli.oneview.ui.features.home.findAllBoxes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AiTypeHelperTest {

    private val gson = Gson()

    @Before
    fun setUp() {
        AiTypeHelper.applyPermissions(isAdmin = true, permissions = null, modulesConfig = null)
    }

    @After
    fun tearDown() {
        AiTypeHelper.applyPermissions(isAdmin = true, permissions = null, modulesConfig = null)
    }

    @Test
    fun all28AiModules_matchTenliOneViewNames100Percent() {
        // Danh sách chuẩn 28 bài AI từ tenli-oneview (modules.ts + aiData.ts + vi.json + en.json)
        val expectedModules = listOf(
            Triple("FaceID", "logic-face", "Nhận diện khuôn mặt" to "Face Recognition"),
            Triple("Uniform", "sensor-uniform-camera", "Nhận diện trang phục" to "Uniform Detection"),
            Triple("Crowd", "sensor-crowd-camera", "Phát hiện đông người" to "Crowd Detection"),
            Triple("Heatmap", "sensor-heatmap-camera", "Phân tích mật độ người" to "People Density Analysis"),
            Triple("LPR", "sensor-license-plate", "Nhận dạng biển số" to "License Plate Recognition"),
            Triple("FireSmoke", "sensor-fire-camera", "Phát hiện Cháy & Khói" to "Fire & Smoke Detection"),
            Triple("Helmet", "sensor-helmet-camera", "Không đội mũ bảo hiểm" to "Helmet Detection"),
            Triple("Parking", "sensor-parking-camera", "Dừng đỗ sai quy định" to "Illegal Parking Detection"),
            Triple("Garbage", "sensor-littering-camera", "Phát hiện đổ rác" to "Garbage Detection"),
            Triple("Intrusion", "sensor-person-camera", "Phát hiện xâm nhập" to "Intrusion Detection"),
            Triple("VehicleRecognition", "sensor-vehicle-camera", "Nhận diện phương tiện" to "Vehicle Recognition"),
            Triple("SidewalkEncroachment", "sensor-encroachment-camera", "Lấn chiếm vỉa hè" to "Sidewalk Encroachment"),
            Triple("ConstructionDetection", "sensor-construction-camera", "Xây dựng trái phép" to "Construction Detection"),
            Triple("WrongWayDetection", "sensor-crossing-tracking", "Phát hiện đi ngược chiều" to "Wrong Way Detection"),
            Triple("Violence", "sensor-violence", "Phát hiện đánh nhau" to "Violence Detection"),
            Triple("Smoking", "sensor-smoking", "Phát hiện hút thuốc" to "Smoking Detection"),
            Triple("Phone", "sensor-phone-usage", "Phát hiện dùng điện thoại" to "Phone Usage Detection"),
            Triple("FallDetection", "sensor-fall-person-camera", "Phát hiện người ngã" to "Person Fall Detection"),
            Triple("ObjectTracking", "sensor-object-tracking", "Nhận diện đối tượng" to "Object Detection"),
            Triple("GlovesDetection", "sensor-gloves", "Không đeo găng tay" to "No Gloves Detection"),
            Triple("HairnetDetection", "sensor-hairnet", "Không đội mũ bảo hộ" to "No Hairnet Detection"),
            Triple("NoMaskDetection", "sensor-face-masked", "Không đeo khẩu trang" to "No Mask Detection"),
            Triple("FloodingDetection", "sensor-flood", "Phát hiện ngập lụt" to "Flooding Detection"),
            Triple("PersonInOut", "sensor-person-in-out", "Đếm người vào ra" to "People Counting (In/Out)"),
            Triple("GestureRecognition", "sensor-gesture-camera", "Nhận diện cử chỉ" to "Gesture Recognition"),
            Triple("AbsenceDetection", "sensor-absence-tracking-camera", "Phát hiện rời vị trí" to "Off-post Detection"),
            Triple("OrderRecognition", "sensor-qrcode", "Nhận diện đơn hàng" to "Order Recognition"),
            Triple("ContainerManagement", "sensor-container", "Nhận diện Container" to "Container Recognition")
        )

        assertEquals(28, expectedModules.size)

        for ((key, sensorType, labels) in expectedModules) {
            val (expectedVi, expectedEn) = labels
            val mod = AiTypeHelper.findModuleByKey(key)
            assertNotNull("Missing module $key", mod)
            assertEquals("SensorType mismatch for $key", sensorType, mod!!.sensorType)
            assertEquals("VI label mismatch for $key", expectedVi, mod.labelVi)
            assertEquals("EN label mismatch for $key", expectedEn, mod.labelEn)
            assertEquals("getTypeName VI mismatch for $sensorType", expectedVi, AiTypeHelper.getTypeName(sensorType, isEn = false))
            assertEquals("getTypeName EN mismatch for $sensorType", expectedEn, AiTypeHelper.getTypeName(sensorType, isEn = true))

            val ev = EventData(id = 1, type = sensorType)
            assertEquals("Detail title VI mismatch for $sensorType", expectedVi, resolvePwaAiTaskTitle(ev, isEn = false))
            assertEquals("Detail title EN mismatch for $sensorType", expectedEn, resolvePwaAiTaskTitle(ev, isEn = true))
            assertEquals("Badge VI mismatch for $sensorType", expectedVi, AiTypeHelper.getEventBadgeLabel(ev, isEn = false))
            assertEquals("Badge EN mismatch for $sensorType", expectedEn, AiTypeHelper.getEventBadgeLabel(ev, isEn = true))
            assertEquals(
                "Sentence subject VI mismatch for $sensorType",
                expectedVi,
                AiTypeHelper.getEventSentenceParts(ev, "Cam 01", isEn = false).subject
            )
            assertEquals(
                "Sentence subject EN mismatch for $sensorType",
                expectedEn,
                AiTypeHelper.getEventSentenceParts(ev, "Cam 01", isEn = true).subject
            )
        }
    }

    @Test
    fun intrusionAndEntityEvents_preserveExactTenliOneViewBadgesAndCleanListPrefixes() {
        // Xâm nhập: phải hiện đúng "Phát hiện xâm nhập", KHÔNG rút gọn thành "Xâm nhập", và không lặp tiền tố "Phát hiện"
        val intrusionEv = EventData(id = 10, type = "sensor-person-camera")
        assertEquals("Phát hiện xâm nhập", AiTypeHelper.getEventBadgeLabel(intrusionEv, isEn = false))
        assertEquals("Intrusion Detection", AiTypeHelper.getEventBadgeLabel(intrusionEv, isEn = true))
        val intrusionViParts = AiTypeHelper.getEventSentenceParts(intrusionEv, "Cam Cổng", isEn = false)
        assertEquals("", intrusionViParts.prefix)
        assertEquals("Phát hiện xâm nhập", intrusionViParts.subject)
        val intrusionEnParts = AiTypeHelper.getEventSentenceParts(intrusionEv, "Gate Cam", isEn = true)
        assertEquals("", intrusionEnParts.prefix)
        assertEquals("Intrusion Detection", intrusionEnParts.subject)

        val logicPersonEv = EventData(id = 11, type = "logic-person")
        assertEquals("Phát hiện xâm nhập", AiTypeHelper.getEventBadgeLabel(logicPersonEv, isEn = false))

        // Smoke event vẫn hiển thị tên chuẩn bài AI "Phát hiện Cháy & Khói"
        val smokeEv = EventData(id = 12, type = "sensor-smoke-camera")
        assertEquals("Phát hiện Cháy & Khói", AiTypeHelper.getEventBadgeLabel(smokeEv, isEn = false))
        assertEquals("", AiTypeHelper.getEventSentenceParts(smokeEv, "Cam Kho", isEn = false).prefix)

        // Sự kiện có thực thể cụ thể (khuôn mặt / biển số / mật độ) vẫn giữ nhãn định danh + prefix rõ ràng
        val faceKnownEv = EventData(id = 13, type = "logic-face", name = "Nguyễn Văn A")
        val faceKnownParts = AiTypeHelper.getEventSentenceParts(faceKnownEv, "Cam 1", isEn = false)
        assertEquals("Phát hiện khuôn mặt", faceKnownParts.prefix)
        assertEquals("Nguyễn Văn A", faceKnownParts.subject)

        val faceStrangerEv = EventData(id = 14, type = "sensor-face-unknown-camera")
        val faceStrangerParts = AiTypeHelper.getEventSentenceParts(faceStrangerEv, "Cam 1", isEn = false)
        assertEquals("Phát hiện khuôn mặt", faceStrangerParts.prefix)
        assertEquals("Người lạ", faceStrangerParts.subject)

        val lprEv = EventData(id = 15, type = "sensor-license-plate", plate = "30A-12345")
        val lprParts = AiTypeHelper.getEventSentenceParts(lprEv, "Cam 2", isEn = false)
        assertEquals("Phát hiện biển số xe", lprParts.prefix)
        assertEquals("30A-12345", lprParts.subject)

        val heatmapEv = EventData(id = 16, type = "sensor-heatmap-camera", data = EventDataDetail(count = 12))
        val heatmapParts = AiTypeHelper.getEventSentenceParts(heatmapEv, "Cam 3", isEn = false)
        assertEquals("Phân tích mật độ người", heatmapParts.prefix)
        assertEquals("Mật độ: 12 người", heatmapParts.subject)

        // Vi phạm không có tiền tố "Phát hiện " giữ prefix "Phát hiện vi phạm" + tên chuẩn
        val helmetEv = EventData(id = 17, type = "sensor-helmet-violation-camera")
        val helmetParts = AiTypeHelper.getEventSentenceParts(helmetEv, "Cam 4", isEn = false)
        assertEquals("Phát hiện vi phạm", helmetParts.prefix)
        assertEquals("Không đội mũ bảo hiểm", helmetParts.subject)
    }

    @Test
    fun orderRecognition_parsesQrPayloadAndFormatsUiFields() {
        val json = """
            {
              "id": 101,
              "serviceId": 7,
              "type": "sensor-qrcode",
              "time": 1735000000,
              "data": {
                "containerId": "2026-12-26",
                "image": "order_full.jpg",
                "qrcode": {
                  "code": "SPXVN06454981725A",
                  "codes": ["SPXVN06454981725A", { "code": "SPXVN99999999999B" }],
                  "cropBox": [0.1, 0.2, 0.5, 0.6],
                  "cropImage": "qr_crop.jpg",
                  "deblurCropImage": "qr_deblur.jpg"
                }
              }
            }
        """.trimIndent()

        val event = gson.fromJson(json, EventData::class.java)
        assertTrue(AiTypeHelper.isQrOrderEvent(event))
        assertFalse(AiTypeHelper.isContainerEvent(event))
        assertEquals(listOf("SPXVN06454981725A", "SPXVN99999999999B"), AiTypeHelper.extractQrCodes(event))
        assertEquals("SPXVN06454981725A", AiTypeHelper.extractPrimaryQrCode(event))
        assertEquals("SPXVN06454981725A (+1)", AiTypeHelper.formatQrOrderBadgeLabel(event, isEn = false))
        assertEquals(listOf(0.1f, 0.2f, 0.5f, 0.6f), AiTypeHelper.extractQrCropBox(event))
        assertEquals(listOf(listOf(0.1f, 0.2f, 0.5f, 0.6f)), findAllBoxes(event))
        assertEquals(
            "https://demo.tenli.ai/Data/api/Data/Media/7/2026-12-26/qr_deblur.jpg",
            AiTypeHelper.getSnapshotUrl(event, "https://demo.tenli.ai")
        )
        assertEquals(
            "https://demo.tenli.ai/Data/api/Data/Media/7/2026-12-26/order_full.jpg",
            AiTypeHelper.getFullImageUrl(event, "https://demo.tenli.ai")
        )

        val partsVi = AiTypeHelper.getEventSentenceParts(event, "Cam Kho 1", isEn = false)
        assertEquals("Phát hiện đơn hàng", partsVi.prefix)
        assertEquals("SPXVN06454981725A (+1)", partsVi.subject)
        assertEquals(Color(0xFFC84B11), partsVi.color)

        val detail = buildEventDetailDisplay(
            event = event,
            camera = null,
            aiService = null,
            profiles = emptyList(),
            groups = emptyList(),
            isEn = false
        )
        assertEquals("Nhận diện đơn hàng", detail.aiTaskTitle)
        assertTrue(detail.isQrOrder)
        assertEquals("SPXVN06454981725A, SPXVN99999999999B", detail.qrCodeText)
        assertFalse(detail.canShowRelatedPlates)
    }

    @Test
    fun containerManagement_parsesContainerAndIsoPayload() {
        val json = """
            {
              "id": 202,
              "serviceId": 9,
              "type": "sensor-container",
              "time": 1735000100,
              "data": {
                "containerId": "2026-12-26",
                "image": "cont_full.jpg",
                "container": {
                  "code": "OTPU6037991",
                  "codes": ["OTPU6037991"],
                  "isoCode": "45G1",
                  "cropBox": [0.15, 0.25, 0.75, 0.85],
                  "cropImage": "cont_crop.jpg"
                }
              }
            }
        """.trimIndent()

        val event = gson.fromJson(json, EventData::class.java)
        assertTrue(AiTypeHelper.isContainerEvent(event))
        assertFalse(AiTypeHelper.isQrOrderEvent(event))
        assertEquals(listOf("OTPU6037991"), AiTypeHelper.extractContainerCodes(event))
        assertEquals("OTPU6037991", AiTypeHelper.extractPrimaryContainerCode(event))
        assertEquals("45G1", AiTypeHelper.extractContainerIsoCode(event))
        assertEquals("OTPU6037991 · 45G1", AiTypeHelper.formatContainerBadgeLabel(event, isEn = false))
        assertEquals(listOf(listOf(0.15f, 0.25f, 0.75f, 0.85f)), findAllBoxes(event))
        assertEquals(
            "https://demo.tenli.ai/Data/api/Data/Media/9/2026-12-26/cont_crop.jpg",
            AiTypeHelper.getSnapshotUrl(event, "https://demo.tenli.ai")
        )

        val partsVi = AiTypeHelper.getEventSentenceParts(event, "Cam Cổng", isEn = false)
        assertEquals("Phát hiện container", partsVi.prefix)
        assertEquals("OTPU6037991 · 45G1", partsVi.subject)
        assertEquals(Color(0xFF0369A1), partsVi.color)

        val detail = buildEventDetailDisplay(
            event = event,
            camera = null,
            aiService = null,
            profiles = emptyList(),
            groups = emptyList(),
            isEn = false
        )
        assertEquals("Nhận diện Container", detail.aiTaskTitle)
        assertTrue(detail.isContainer)
        assertEquals("OTPU6037991", detail.containerCodeText)
        assertEquals("45G1", detail.containerIsoCode)
        assertFalse(detail.canShowRelatedPlates)
    }

    @Test
    fun modulesConfig_resolvesNewModulesAndPersonInOutEventTypesCorrectly() {
        val config = ModulesConfigModel(
            aiModules = mapOf(
                "OrderRecognition" to AiModuleConfigItem(enabled = true, sensorType = "sensor-qrcode"),
                "ContainerManagement" to AiModuleConfigItem(enabled = true, sensorType = "sensor-container"),
                "PersonInOut" to AiModuleConfigItem(
                    enabled = true,
                    sensorType = "sensor-person-in-out",
                    eventTypes = listOf("sensor-person-in", "sensor-person-out")
                ),
                "GestureRecognition" to AiModuleConfigItem(enabled = true, sensorType = "sensor-gesture-camera"),
                "AbsenceDetection" to AiModuleConfigItem(enabled = true, sensorType = "sensor-absence-tracking-camera"),
                "FloodingDetection" to AiModuleConfigItem(enabled = true, sensorType = "sensor-flood")
            ),
            enabledAiModules = listOf("order", "container", "person_in_out", "gesture", "absence", "flooding")
        )

        AiTypeHelper.applyPermissions(isAdmin = true, permissions = null, modulesConfig = config)

        val activeKeys = AiTypeHelper.activeModules.map { it.key }.toSet()
        assertEquals(
            setOf(
                "OrderRecognition",
                "ContainerManagement",
                "PersonInOut",
                "GestureRecognition",
                "AbsenceDetection",
                "FloodingDetection"
            ),
            activeKeys
        )

        // PersonInOut sensorType is enabled for monitor counting, while eventTypes only contains in/out events
        assertTrue(AiTypeHelper.isAiTypeEnabled("sensor-person-in-out"))
        assertTrue(AiTypeHelper.isAiTypeEnabled("sensor-person-in"))
        assertTrue(AiTypeHelper.isAiTypeEnabled("sensor-person-out"))
        assertEquals(
            listOf("sensor-person-in", "sensor-person-out"),
            AiTypeHelper.getAiEventTypes("sensor-person-in-out")
        )
        assertTrue(AiTypeHelper.isAiTypeEnabled("sensor-qrcode"))
        assertTrue(AiTypeHelper.isAiTypeEnabled("sensor-container"))
        assertTrue(AiTypeHelper.isAiTypeEnabled("sensor-flood"))
        assertTrue(AiTypeHelper.isAiTypeEnabled("sensor-gesture-camera"))
        assertTrue(AiTypeHelper.isAiTypeEnabled("sensor-absence-tracking-camera"))
    }

    @Test
    fun maskedFaceEvent_isNotClassifiedAsFaceEvent() {
        val masked = EventData(
            id = 55,
            type = "sensor-face-masked",
            data = EventDataDetail(face = FaceData(profileUUID = "ignored"))
        )
        assertFalse(AiTypeHelper.isFaceEvent(masked))
        assertEquals("Không đeo khẩu trang", resolvePwaAiTaskTitle(masked, isEn = false))
        assertEquals("No Mask Detection", resolvePwaAiTaskTitle(masked, isEn = true))
    }

    @Test
    fun qrPlainStringFallback_andInferEventTypeFromText() {
        val event = EventData(
            id = 303,
            type = "sensor-qrcode",
            data = EventDataDetail(qrcode = JsonParser.parseString("\"GHN123456\""))
        )
        assertEquals(listOf("GHN123456"), AiTypeHelper.extractQrCodes(event))
        assertEquals("sensor-qrcode", AiTypeHelper.inferEventTypeFromText("Nhận diện đơn hàng", "Mã SPXVN123"))
        assertEquals("sensor-container", AiTypeHelper.inferEventTypeFromText("Nhận diện Container", "OTPU6037991"))
        assertEquals("sensor-flood", AiTypeHelper.inferEventTypeFromText("Phát hiện ngập lụt", "Cam 01"))
        assertEquals("sensor-gesture-camera", AiTypeHelper.inferEventTypeFromText("Nhận diện cử chỉ", "Cam 02"))
    }
}
