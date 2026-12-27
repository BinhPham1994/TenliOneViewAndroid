package com.tenli.oneview.data.network.api

import com.tenli.oneview.model.network.BsProfileGroupModel
import com.tenli.oneview.model.network.BsProfileModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.EventProfileGroupCountModel
import com.tenli.oneview.model.network.NotificationTokenRegisterModel
import com.tenli.oneview.model.network.PublicConfigModel
import com.tenli.oneview.model.network.UniformCountByLabelModel
import com.tenli.oneview.model.network.UserNotificationSettingsModel
import com.tenli.oneview.model.network.VehicleCountByPrefixModel
import com.tenli.oneview.model.network.VehicleQuickCountModel
import com.tenli.oneview.model.network.VmsCountOverviewModel
import com.tenli.oneview.model.network.VmsEventCountByCameraModel
import com.tenli.oneview.model.network.VmsEventCountByTypeModel
import com.tenli.oneview.model.network.VmsEventStatisticalOverTimeModel
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.QueryMap
import retrofit2.http.Url

interface BsApi {

    // ==================== Profile Group ====================

    @GET("ts/api/v1/profile-groups")
    suspend fun getProfileGroupList(@Query("mode") mode: String = "detail"): Response<List<BsProfileGroupModel>>

    // ==================== Profile ====================

    @GET("ts/api/v1/profiles")
    suspend fun getProfileList(
        @Query("mode") mode: String = "detail",
        @Query("limit") limit: Int? = null,
        @Query("offset") offset: Int? = null
    ): Response<List<BsProfileModel>>

    // ==================== Statistics & Counts ====================

    @GET("ts/api/v1/e/vms-core/count-overview")
    suspend fun getVmsCountOverview(
        @Query("serviceId") serviceId: String = "-1",
        @Query("fromTime") fromTime: Long? = null,
        @Query("toTime") toTime: Long? = null,
        @Query("eventType") eventType: String? = null,
        @Query("dataEventType") dataEventType: String? = null
    ): Response<List<VmsCountOverviewModel>>

    @GET("ts/api/v1/e/vms-event/count-by-type")
    suspend fun getVmsEventCountByType(
        @Query("fromTime") fromTime: Long,
        @Query("toTime") toTime: Long,
        @Query("serviceId") serviceId: String? = null
    ): Response<List<VmsEventCountByTypeModel>>

    @GET("ts/api/v1/e/vms-event/summary-by-time")
    suspend fun getVmsEventSummaryByTime(
        @Query("fromTime") fromTime: Long,
        @Query("toTime") toTime: Long,
        @Query("eventType") eventType: String? = null,
        @Query("dataEventType") dataEventType: String? = null,
        @Query("serviceId") serviceId: String? = null
    ): Response<List<VmsEventStatisticalOverTimeModel>>

    @GET("ts/api/v1/e/vms-event/count-by-camera")
    suspend fun getVmsEventCountByCamera(
        @Query("fromTime") fromTime: Long,
        @Query("toTime") toTime: Long,
        @Query("eventType") eventType: String? = null,
        @Query("dataEventType") dataEventType: String? = null,
        @Query("serviceId") serviceId: String? = null
    ): Response<List<VmsEventCountByCameraModel>>

    @GET("ts/api/v1/e/vehical/summary-by-time")
    suspend fun getVehicleSummaryByTime(
        @Query("fromTime") fromTime: Long,
        @Query("toTime") toTime: Long,
        @Query("serviceId") serviceId: String? = null
    ): Response<List<VmsEventStatisticalOverTimeModel>>

    @GET("ts/api/v1/e/vehical/count-by-label")
    suspend fun getVehicleCountByLabel(
        @Query("fromTime") fromTime: Long,
        @Query("toTime") toTime: Long,
        @Query("serviceId") serviceId: String? = null,
        @Query("eventType") eventType: String? = null
    ): Response<List<VehicleQuickCountModel>>

    @GET("ts/api/v1/e/vehical/count-by-prefix")
    suspend fun getVehicleCountByPrefix(
        @Query("fromTime") fromTime: Long,
        @Query("toTime") toTime: Long,
        @Query("serviceId") serviceId: String? = null
    ): Response<List<VehicleCountByPrefixModel>>

    @GET("ts/api/v1/e/uniform/count-by-label")
    suspend fun getUniformCountByLabel(
        @Query("fromTime") fromTime: Long,
        @Query("toTime") toTime: Long,
        @Query("serviceId") serviceId: String? = null
    ): Response<List<UniformCountByLabelModel>>

    @GET("ts/api/v1/e/attendance/eventProfileGroupCount")
    suspend fun getEventProfileGroupCount(
        @Query("eventType") eventType: String = "logic-face",
        @Query("recursive") recursive: Boolean = true,
        @Query("fromTime") fromTime: Long,
        @Query("toTime") toTime: Long,
        @Query("serviceId") serviceId: String? = null
    ): Response<List<EventProfileGroupCountModel>>

    // ==================== Uniform Data & Config ====================

    @GET("ts/api/v1/e/uniform/get-data")
    suspend fun getUniformData(
        @QueryMap params: Map<String, String> = emptyMap(),
        @Query("excludeUniformLabel") excludeUniformLabel: List<String>? = null
    ): Response<List<EventData>>

    // ==================== Event Config & Notification Settings ====================

    @GET("ts/api/v1/user/settings/notification_settings")
    suspend fun getUserNotificationSettings(): Response<UserNotificationSettingsModel>

    @PUT("ts/api/v1/user/settings/notification_settings")
    suspend fun updateUserNotificationSettings(@Body model: UserNotificationSettingsModel): Response<UserNotificationSettingsModel>

    @POST("ts/api/v1/notification-tokens")
    suspend fun registerNotificationToken(@Body payload: NotificationTokenRegisterModel): Response<Any>

    @DELETE("ts/api/v1/notification-tokens/{token}")
    suspend fun unregisterNotificationToken(@Path("token") token: String): Response<Any>

    @DELETE
    suspend fun unregisterNotificationTokenExt(
        @Url url: String,
        @Header("Authorization") authHeader: String
    ): Response<Any>

    @GET("ts/api/v1/config/public")
    suspend fun getPublicConfig(@Query("client_id") clientId: String = "oneview-android"): Response<PublicConfigModel>
}
