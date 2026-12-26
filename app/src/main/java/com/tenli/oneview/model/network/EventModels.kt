package com.tenli.oneview.model.network

import androidx.compose.runtime.Immutable
import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

// ==================== AI Service ====================

@Immutable
data class AIServiceModel(
    val id: Int = 0,
    val name: String = "",
    val type: String = "",
    val privateHost: String = "",
    val publicHost: String = "",
    val mediaSyncType: String = "",
    val sharedMediaDirectory: String = "",
    val apiKey: String = "",
    val extra: Map<String, Any>? = null
)

// ==================== Event Data ====================

@Immutable
data class FaceData(
    val cropImage: String? = null,
    val similarity: Double = 0.0,
    val cropBox: List<Double>? = null,
    val hasMask: Boolean? = null,
    val profileId: Int? = null,
    val profileName: String? = null,
    val profileUUID: String? = null,
    @SerializedName("ProfileUUID")
    val profileUUIDUpper: String? = null,
    @SerializedName("profile_uuid")
    val profileUUIDSnake: String? = null,
    val name: String? = null,
    val isStranger: Boolean? = null,
    val groupId: String? = null,
    val groupName: String? = null,
    val groupColor: String? = null,
    @SerializedName("group_color")
    val groupColorSnake: String? = null
)

@Immutable
data class PlateData(
    val plate: String? = null,
    val number: String? = null,
    val cropImage: String? = null,
    val deblurCropImage: String? = null,
    val similarity: Double = 0.0,
    val cropBox: List<Double>? = null,
    @SerializedName("is_blacklist")
    val isBlacklistSnake: Boolean? = null,
    val isBlacklist: Boolean? = null,
    @SerializedName("vehicle_type")
    val vehicleType: String? = null
)

@Immutable
data class AttributeData(
    val label: Int = 0,
    val cropImage: String? = null,
    val similarity: Double = 0.0,
    val cropBox: List<Double>? = null
)

@Immutable
data class BoxData(
    val box: List<Double>? = null,
    val time: Double = 0.0
)

@Immutable
data class UniformData(
    val image: String? = null,
    val cropBox: List<Double>? = null,
    val cropImage: String? = null,
    val uniformLabel: String? = null,
    val code: String? = null,
    val label: String? = null,
    val name: String? = null,
    val isViolation: Boolean? = null
)

@Immutable
data class ObjectData(
    val image: String? = null,
    val cropBox: List<Double>? = null,
    val cropImage: String? = null,
    val type: String? = null,
    val color: String? = null,
    val brand: String? = null,
    val speed: Any? = null,
    val plate: String? = null
)

@Immutable
data class WeaponData(
    val image: String? = null,
    val label: String? = null,
    val cropImage: String? = null,
    val cropBox: List<Double>? = null
)

@Immutable
data class EventDataDetail(
    val type: String? = null,
    val image: String? = null,
    val fullImage: String? = null,
    val video: String? = null,
    val videoUrl: String? = null,
    val cropImage: String? = null,
    @SerializedName("crop_image")
    val cropImageSnake: String? = null,
    val name: String? = null,
    val box: List<Double>? = null,
    val cropBox: List<Double>? = null,
    @SerializedName("crop_box")
    val cropBoxSnake: List<Double>? = null,
    val value: String? = null,
    val code: String? = null,
    val qrcode: JsonElement? = null,
    val qrCode: JsonElement? = null,
    val orderCode: String? = null,
    @SerializedName("order_code")
    val orderCodeSnake: String? = null,
    val container: JsonElement? = null,
    val containerCode: String? = null,
    @SerializedName("container_code")
    val containerCodeSnake: String? = null,
    val isoCode: String? = null,
    @SerializedName("iso_code")
    val isoCodeSnake: String? = null,
    val face: FaceData? = null,
    val hat: ObjectData? = null,
    val card: ObjectData? = null,
    val vehicle: ObjectData? = null,
    val person: ObjectData? = null,
    val plate: PlateData? = null,
    val attribute: AttributeData? = null,
    val focusVideo: String? = null,
    val profileId: Int? = null,
    val profileUUID: String? = null,
    @SerializedName("ProfileUUID")
    val profileUUIDUpper: String? = null,
    @SerializedName("profile_uuid")
    val profileUUIDSnake: String? = null,
    val faceCrop: String? = null,
    @SerializedName("face_crop_image")
    val faceCropImageSnake: String? = null,
    val faceCropImage: String? = null,
    val faceId: Int? = null,
    val distance: Double? = null,
    val monitorId: Int? = null,
    val monitorType: String? = null,
    val uniform: UniformData? = null,
    val uniformLabel: String? = null,
    val isViolation: Boolean? = null,
    val isStranger: Boolean? = null,
    val groupId: String? = null,
    val groupName: String? = null,
    val groupColor: String? = null,
    @SerializedName("group_color")
    val groupColorSnake: String? = null,
    val idCode: String? = null,
    @SerializedName("id_code")
    val idCodeSnake: String? = null,
    @SerializedName("object")
    val objectData: ObjectData? = null,
    val weapon: WeaponData? = null,
    val similarity: Double = 0.0,
    val containerId: String? = null,
    @SerializedName("container_id")
    val containerIdSnake: String? = null,
    val cameraUUID: String? = null,
    @SerializedName("cameraUuid")
    val cameraUuidCamel: String? = null,
    @SerializedName("camerauuid")
    val cameraUuidLower: String? = null,
    val cameraName: String? = null,
    val boxes: List<BoxData>? = null,
    @SerializedName("vehicle_type")
    val vehicleTypeSnake: String? = null,
    val vehicleType: String? = null,
    val color: String? = null,
    val vehicleColor: String? = null,
    val brand: String? = null,
    val vehicleBrand: String? = null,
    val speed: Any? = null,
    val vehicleSpeed: Any? = null,
    val zoneName: String? = null,
    val zone: String? = null,
    val count: Int? = null,
    val peopleCount: Int? = null,
    @SerializedName("crowd_count")
    val crowdCount: Int? = null,
    val threshold: Int? = null,
    val crowdThreshold: Int? = null,
    val violation: String? = null,
    val violationName: String? = null,
    @SerializedName("violation_name")
    val violationNameSnake: String? = null,
    val reason: String? = null,
    val note: String? = null,
    val behavior: String? = null
)

@Immutable
data class EventData(
    val id: Int = 0,
    val serviceId: Int = 0,
    val originId: Int = 0,
    val cameraId: Any? = null,
    val type: String = "",
    val time: Double = 0.0,
    val isConfirmed: Boolean = true,
    val name: String? = null,
    val cameraName: String? = null,
    val plate: String? = null,
    val isStranger: Boolean? = null,
    val isViolation: Boolean? = null,
    val groupId: String? = null,
    val groupColor: String? = null,
    val profileId: Int? = null,
    val profileUUID: String? = null,
    @SerializedName("ProfileUUID")
    val profileUUIDUpper: String? = null,
    @SerializedName("profile_uuid")
    val profileUUIDSnake: String? = null,
    val data: EventDataDetail? = null
)

// ==================== Search ====================

@Immutable
data class ParamPlateModel(
    val value: String = ""
)

@Immutable
data class DataSearchPlateModel(
    val type: String = "",
    val confidence: Double = 0.0,
    val param: ParamPlateModel = ParamPlateModel()
)

// ==================== Confirm ====================

@Immutable
data class Confirm(
    val isConfirmed: Boolean = true
)

// ==================== Face ====================

@Immutable
data class Face(
    val id: Int = 0,
    val profileId: Int = 0
)

// ==================== Rule ====================

@Immutable
data class TargetModel(
    val type: String = "",
    val value: String = "",
    val enabled: Boolean? = null
)

@Immutable
data class ParamActionModel(
    val targets: List<TargetModel> = emptyList(),
    val variables: ActionVariables = ActionVariables(),
    val imageBase64: String? = null
)

@Immutable
data class ActionVariables(
    val publicDomain: String = "",
    val faceName: String? = null,
    val scenarioName: String? = null
)

@Immutable
data class ActionModel(
    val action: String = "",
    val param: ParamActionModel = ParamActionModel()
)

@Immutable
data class ConditionModel(
    val type: String = "",
    val op: String = "",
    val expected: Any = "",  // String hoặc List<Int> trong TS
    val similarity: Double = 0.0
)

@Immutable
data class RuleObjectModel(
    val conditions: List<ConditionModel> = emptyList(),
    val actions: List<ActionModel> = emptyList()
)
