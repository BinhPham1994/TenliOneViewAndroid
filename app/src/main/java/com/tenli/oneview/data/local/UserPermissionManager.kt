package com.tenli.oneview.data.local

import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import com.tenli.oneview.data.network.ApiProvider
import com.tenli.oneview.data.network.retrofit.LoginAuthClient
import com.tenli.oneview.model.network.CameraModel
import com.tenli.oneview.model.network.EventData
import com.tenli.oneview.model.network.ModulesConfigModel
import com.tenli.oneview.model.network.UserData
import com.tenli.oneview.model.network.UserPermissions
import com.tenli.oneview.model.network.VmsUserModel
import com.tenli.oneview.ui.features.event.cameraUuidOrNull
import com.tenli.oneview.ui.utils.AiModuleOption
import com.tenli.oneview.ui.utils.AiTypeHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

@Immutable
data class UserPermissionState(
    val isAdmin: Boolean = false,
    val permissions: UserPermissions? = null,
    val canAccessLiveStream: Boolean = false,
    val canAccessPlayback: Boolean = false,
    val canAccessEvents: Boolean = false,
    val canAccessSettings: Boolean = false,
    val activeAiModules: List<AiModuleOption> = emptyList(),
    val version: Long = 0L
)

object UserPermissionManager {
    private const val TAG = "UserPermissionManager"
    private val versionCounter = AtomicLong(0L)

    private val _permissionState = MutableStateFlow(UserPermissionState())
    val permissionState: StateFlow<UserPermissionState> = _permissionState.asStateFlow()

    /**
     * Checks if the current session is an older persisted session where neither isAdmin nor permissions
     * has been resolved from `/VMS/api/User/{id}` yet.
     */
    private fun isUnresolvedLegacySession(userData: UserData?): Boolean {
        if (userData == null) return false
        return userData.isAdmin == null && userData.permissions == null
    }

    private fun resolveUsername(userData: UserData?): String {
        if (userData == null) return ""
        return (userData.username?.takeIf { it.isNotBlank() }
            ?: (userData.email as String?)?.takeIf { it.isNotBlank() }
            ?: (userData.name as String?).orEmpty()).trim()
    }

    fun isAdmin(userData: UserData? = UserSession.userData): Boolean {
        if (userData == null) return false
        val uname = resolveUsername(userData)
        if (isUnresolvedLegacySession(userData)) {
            return uname == "admin"
        }
        return userData.isAdmin == true && uname == "admin"
    }

    fun currentPermissions(userData: UserData? = UserSession.userData): UserPermissions? {
        return userData?.permissions
    }

    fun canAccessLiveStream(userData: UserData? = UserSession.userData): Boolean {
        if (isAdmin(userData)) return true
        val perms = currentPermissions(userData) ?: return false
        if (perms.visualMonitoring?.enabled == false) return false
        if (perms.visualMonitoring?.features?.monitoring == false) return false
        if (perms.cameras?.mode == "custom") {
            return !perms.cameras.list.isNullOrEmpty()
        }
        return true
    }

    fun canAccessPlayback(userData: UserData? = UserSession.userData): Boolean {
        if (isAdmin(userData)) return true
        val perms = currentPermissions(userData) ?: return false
        if (perms.visualMonitoring?.enabled == false) return false
        val playbackFlag = perms.visualMonitoring?.features?.playback
        if (playbackFlag != null) {
            return playbackFlag
        }
        return true
    }

    fun canAccessEvents(userData: UserData? = UserSession.userData): Boolean {
        if (AiTypeHelper.activeModules.isEmpty()) return false
        if (isAdmin(userData)) return true
        val perms = currentPermissions(userData) ?: return false
        if (perms.aiEvents?.mode == "custom" || perms.events?.mode == "custom") {
            val list = perms.aiEvents?.list ?: perms.events?.list
            return !list.isNullOrEmpty()
        }
        return true
    }

    fun canAccessSettings(userData: UserData? = UserSession.userData): Boolean {
        if (isAdmin(userData)) return true
        val perms = currentPermissions(userData) ?: return false
        return perms.allowSettings == true
    }

    fun isCustomCameraPermission(userData: UserData? = UserSession.userData): Boolean {
        if (isAdmin(userData)) return false
        val perms = currentPermissions(userData) ?: return false
        return perms.cameras?.mode == "custom" || perms.visualMonitoring?.enabled == false
    }

    fun isCustomAiEventPermission(userData: UserData? = UserSession.userData): Boolean {
        if (isAdmin(userData)) return false
        val perms = currentPermissions(userData) ?: return false
        return perms.aiEvents?.mode == "custom" || perms.events?.mode == "custom"
    }

    @Synchronized
    fun syncFromUserSession() {
        val user = UserSession.userData
        val admin = isAdmin(user)
        val perms = currentPermissions(user)
        val modulesConfig = AiTypeHelper.currentModulesConfig
            ?: restoreModulesConfigFromPrefs(UserSession.domain)

        AiTypeHelper.applyPermissions(
            isAdmin = admin,
            permissions = perms,
            modulesConfig = modulesConfig
        )

        val liveStream = canAccessLiveStream(user)
        val playback = canAccessPlayback(user)
        val events = canAccessEvents(user)
        val settings = canAccessSettings(user)
        val modules = AiTypeHelper.activeModules

        val prev = _permissionState.value
        val unchanged = prev.isAdmin == admin &&
            prev.permissions == perms &&
            prev.canAccessLiveStream == liveStream &&
            prev.canAccessPlayback == playback &&
            prev.canAccessEvents == events &&
            prev.canAccessSettings == settings &&
            prev.activeAiModules == modules

        if (unchanged && prev.version > 0L) {
            return
        }

        _permissionState.value = UserPermissionState(
            isAdmin = admin,
            permissions = perms,
            canAccessLiveStream = liveStream,
            canAccessPlayback = playback,
            canAccessEvents = events,
            canAccessSettings = settings,
            activeAiModules = modules,
            version = versionCounter.incrementAndGet()
        )
    }

    fun restoreModulesConfigFromPrefs(domain: String = UserSession.domain): ModulesConfigModel? {
        val cleanDomain = domain.trim().trimEnd('/')
        if (cleanDomain.isEmpty()) return null
        val prefs = runCatching { GlobalData.preferences }.getOrNull() ?: return AiTypeHelper.currentModulesConfig
        val savedDomain = prefs.getString(AiTypeHelper.PREF_MODULES_CONFIG_DOMAIN, null)?.trim()?.trimEnd('/')
        if (savedDomain == null || !savedDomain.equals(cleanDomain, ignoreCase = true)) {
            return null
        }
        val rawJson = prefs.getString(AiTypeHelper.PREF_MODULES_CONFIG_JSON, null)?.trim()
        if (rawJson.isNullOrEmpty() || !rawJson.startsWith("{")) return null
        val parsed = runCatching {
            GlobalData.sessionGson.fromJson(rawJson, ModulesConfigModel::class.java)
        }.getOrNull()?.takeIf { it.isValidConfig() }
        if (parsed != null) {
            AiTypeHelper.updateModulesConfig(parsed)
        }
        return parsed
    }

    private fun saveModulesConfigToPrefs(domain: String, rawJson: String, config: ModulesConfigModel) {
        AiTypeHelper.updateModulesConfig(config)
        runCatching {
            GlobalData.preferences.edit {
                putString(AiTypeHelper.PREF_MODULES_CONFIG_DOMAIN, domain.trim().trimEnd('/'))
                putString(AiTypeHelper.PREF_MODULES_CONFIG_JSON, rawJson)
            }
        }
    }

    private fun clearModulesConfigFromPrefs() {
        AiTypeHelper.updateModulesConfig(null)
        runCatching {
            GlobalData.preferences.edit {
                remove(AiTypeHelper.PREF_MODULES_CONFIG_DOMAIN)
                remove(AiTypeHelper.PREF_MODULES_CONFIG_JSON)
            }
        }
    }

    private fun isSessionMatchingForModulesConfig(
        cleanDomain: String,
        expectedToken: String?,
        expectedUserId: Int?
    ): Boolean {
        if (expectedToken != null && UserSession.accessToken != expectedToken) return false
        if (expectedUserId != null && UserSession.userData?.id != expectedUserId) return false
        val currentDomain = UserSession.domain.trim().trimEnd('/')
        if (expectedToken != null || expectedUserId != null) {
            return currentDomain.equals(cleanDomain, ignoreCase = true)
        }
        return currentDomain.isEmpty() || currentDomain.equals(cleanDomain, ignoreCase = true)
    }

    /**
     * Tải cấu hình phân quyền bài AI của dự án từ `GET https://<domain-backend>/modules-config.json`.
     * - Nếu backend hỗ trợ và trả về JSON hợp lệ: lưu vào RAM (`AiTypeHelper`) và `SharedPreferences`.
     * - Nếu backend chưa hỗ trợ (HTTP 404/403, trả về HTML SPA fallback, hoặc JSON rỗng):
     *   xoá cache và dùng cơ chế mặc định hiện tại (toàn bộ `AiTypeHelper.defaultModules`).
     * - Nếu lỗi mạng tạm thời: khôi phục cấu hình đã cache của domain hiện tại (nếu có).
     */
    suspend fun fetchAndCacheModulesConfig(
        domain: String,
        expectedToken: String? = null,
        expectedUserId: Int? = null
    ): ModulesConfigModel? {
        val cleanDomain = domain.trim().trimEnd('/')
        if (cleanDomain.isEmpty()) return null
        val url = "$cleanDomain/modules-config.json"
        return try {
            withContext(Dispatchers.IO) {
                val response = ApiProvider.vmsApi.getModulesConfigExt(url = url)
                if (response.isSuccessful) {
                    val rawBody = response.body()?.string()?.trim().orEmpty()
                    val parsed = if (rawBody.startsWith("{")) {
                        runCatching {
                            LoginAuthClient.gson.fromJson(rawBody, ModulesConfigModel::class.java)
                        }.getOrNull()
                    } else {
                        null
                    }
                    synchronized(UserSession) {
                        if (!isSessionMatchingForModulesConfig(cleanDomain, expectedToken, expectedUserId)) {
                            return@withContext null
                        }
                        if (parsed != null && parsed.isValidConfig()) {
                            saveModulesConfigToPrefs(cleanDomain, rawBody, parsed)
                            parsed
                        } else {
                            clearModulesConfigFromPrefs()
                            null
                        }
                    }
                } else {
                    val code = response.code()
                    synchronized(UserSession) {
                        if (!isSessionMatchingForModulesConfig(cleanDomain, expectedToken, expectedUserId)) {
                            return@withContext null
                        }
                        if (code == 404 || code == 403 || code == 405 || code == 400) {
                            clearModulesConfigFromPrefs()
                            null
                        } else {
                            restoreModulesConfigFromPrefs(cleanDomain)
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "fetchAndCacheModulesConfig failed for domain=$cleanDomain: ${e.message}")
            synchronized(UserSession) {
                if (!isSessionMatchingForModulesConfig(cleanDomain, expectedToken, expectedUserId)) {
                    null
                } else {
                    restoreModulesConfigFromPrefs(cleanDomain)
                }
            }
        }
    }

    @Synchronized
    fun reset() {
        AiTypeHelper.resetPermissions()
        val prev = _permissionState.value
        val nextBase = UserPermissionState(version = prev.version)
        if (prev != nextBase) {
            _permissionState.value = nextBase.copy(version = versionCounter.incrementAndGet())
        }
    }

    fun isCameraPermitted(camera: CameraModel, userData: UserData? = UserSession.userData): Boolean {
        if (isAdmin(userData)) return true
        val perms = currentPermissions(userData) ?: return false
        if (perms.visualMonitoring?.enabled == false) return false
        if (perms.cameras?.mode == "custom") {
            val allowedList = perms.cameras.list ?: return false
            if (allowedList.isEmpty()) return false
            val vmsId = camera.vmsId
            return allowedList.any { item ->
                item.vmsId == vmsId && (item.cameraId == camera.id || item.cameraId == camera.cameraId)
            }
        }
        return true
    }

    fun filterPermittedCameras(
        cameras: List<CameraModel>,
        userData: UserData? = UserSession.userData
    ): List<CameraModel> {
        if (isAdmin(userData)) return cameras
        val perms = currentPermissions(userData) ?: return emptyList()
        if (perms.visualMonitoring?.enabled == false) return emptyList()
        if (perms.cameras?.mode == "custom") {
            val allowedList = perms.cameras.list ?: return emptyList()
            if (allowedList.isEmpty()) return emptyList()
            val allowedKeys = allowedList.map { "${it.vmsId}_${it.cameraId}" }.toSet()
            return cameras.filter { cam ->
                val vmsId = cam.vmsId
                allowedKeys.contains("${vmsId}_${cam.id}") ||
                    allowedKeys.contains("${vmsId}_${cam.cameraId}")
            }
        }
        return cameras
    }

    /**
     * Returns null when all cameras are allowed, or a Set of lowercase camera UUIDs when custom camera
     * permissions (or visualMonitoring disabled) are active.
     */
    fun buildAllowedCameraUuids(
        allCameras: List<CameraModel> = EventCacheManager.getCamerasInMemory(),
        userData: UserData? = UserSession.userData
    ): Set<String>? {
        if (isAdmin(userData)) return null
        val perms = currentPermissions(userData) ?: return emptySet()
        if (perms.visualMonitoring?.enabled == false) return emptySet()
        val camerasMode = perms.cameras?.mode ?: "all"
        if (camerasMode != "custom") return null

        val allowedCameras = perms.cameras?.list ?: emptyList()
        if (allowedCameras.isEmpty()) return emptySet()

        val uuidByVmsAndCameraId = HashMap<String, String>(allCameras.size * 2)
        for (cam in allCameras) {
            val uuid = cam.extra?.uuid?.trim()?.lowercase()
            if (!uuid.isNullOrEmpty()) {
                uuidByVmsAndCameraId["${cam.vmsId}_${cam.id}"] = uuid
                uuidByVmsAndCameraId["${cam.vmsId}_${cam.cameraId}"] = uuid
            }
        }

        val allowedUuids = HashSet<String>(allowedCameras.size)
        for (allowed in allowedCameras) {
            val uuid = uuidByVmsAndCameraId["${allowed.vmsId}_${allowed.cameraId}"]
            if (!uuid.isNullOrEmpty()) {
                allowedUuids.add(uuid)
            }
        }
        return allowedUuids
    }

    fun isEventPermitted(
        event: EventData,
        allCameras: List<CameraModel> = EventCacheManager.getCamerasInMemory(),
        userData: UserData? = UserSession.userData
    ): Boolean {
        val eventType = event.type.trim()
        if (!AiTypeHelper.isAiTypeEnabled(eventType)) return false
        if (isAdmin(userData)) return true

        val perms = currentPermissions(userData) ?: return false
        val camerasMode = perms.cameras?.mode ?: "all"
        val aiEventsMode = perms.aiEvents?.mode ?: perms.events?.mode ?: "all"

        val allowedAiEvents = perms.aiEvents?.list ?: perms.events?.list ?: emptyList()
        if (aiEventsMode == "custom") {
            if (allowedAiEvents.isEmpty()) return false
            val isTypeAllowed = allowedAiEvents.any { allowedType ->
                val cleanAllowed = allowedType.trim()
                eventType.equals(cleanAllowed, ignoreCase = true) ||
                    AiTypeHelper.getAiEventTypes(cleanAllowed).any { it.equals(eventType, ignoreCase = true) }
            }
            if (!isTypeAllowed) return false
        }

        if (camerasMode == "custom") {
            val allowedUuids = buildAllowedCameraUuids(allCameras, userData) ?: return true
            if (allowedUuids.isEmpty()) return false
            val evUuid = event.cameraUuidOrNull?.trim()?.lowercase()
            if (evUuid.isNullOrEmpty() || !allowedUuids.contains(evUuid)) return false
        }

        return true
    }

    fun filterEventsByPermissions(
        events: List<EventData>,
        allCameras: List<CameraModel> = EventCacheManager.getCamerasInMemory(),
        userData: UserData? = UserSession.userData
    ): List<EventData> {
        if (events.isEmpty()) return emptyList()
        if (isAdmin(userData)) {
            return events.filter { AiTypeHelper.isAiTypeEnabled(it.type) }
        }

        val perms = currentPermissions(userData) ?: return emptyList()

        val camerasMode = perms.cameras?.mode ?: "all"
        val aiEventsMode = perms.aiEvents?.mode ?: perms.events?.mode ?: "all"
        val allowedCameras = perms.cameras?.list ?: emptyList()
        val allowedAiEvents = perms.aiEvents?.list ?: perms.events?.list ?: emptyList()

        if (camerasMode == "custom" && allowedCameras.isEmpty()) return emptyList()
        if (aiEventsMode == "custom" && allowedAiEvents.isEmpty()) return emptyList()

        val allowedUuids: Set<String>? = if (camerasMode == "custom") {
            val set = buildAllowedCameraUuids(allCameras, userData) ?: emptySet()
            if (set.isEmpty()) return emptyList()
            set
        } else {
            null
        }

        val expandedAllowedTypesLower: Set<String>? = if (aiEventsMode == "custom") {
            val expanded = HashSet<String>(allowedAiEvents.size * 2)
            for (allowedType in allowedAiEvents) {
                val cleanAllowed = allowedType.trim()
                if (cleanAllowed.isEmpty()) continue
                expanded.add(cleanAllowed.lowercase())
                for (et in AiTypeHelper.getAiEventTypes(cleanAllowed)) {
                    val lower = et.trim().lowercase()
                    if (lower.isNotEmpty()) {
                        expanded.add(lower)
                    }
                }
            }
            if (expanded.isEmpty()) return emptyList()
            expanded
        } else {
            null
        }

        return events.filter { ev ->
            val eventType = ev.type.trim()
            if (!AiTypeHelper.isAiTypeEnabled(eventType)) return@filter false

            if (allowedUuids != null) {
                val evUuid = ev.cameraUuidOrNull?.trim()?.lowercase()
                if (evUuid.isNullOrEmpty() || !allowedUuids.contains(evUuid)) {
                    return@filter false
                }
            }

            if (expandedAllowedTypesLower != null) {
                if (!expandedAllowedTypesLower.contains(eventType.lowercase())) {
                    return@filter false
                }
            }

            true
        }
    }

    /**
     * Fetches `/VMS/api/User/{userId}` with 1 retry (1500ms) on 5xx or network error,
     * identical to `fetchAndApplyPermissions` in `tenli-oneview/src/store/auth.ts`.
     */
    suspend fun fetchVmsUserWithRetry(
        domain: String,
        token: String,
        userId: Int
    ): VmsUserModel? {
        val cleanDomain = domain.trimEnd('/')
        if (cleanDomain.isBlank() || token.isBlank() || userId <= 0) return null
        val url = "$cleanDomain/VMS/api/User/$userId"
        val authHeader = "Bearer $token"

        for (attempt in 0..1) {
            try {
                val response = ApiProvider.vmsApi.getUserByIdExt(url = url, authHeader = authHeader)
                if (response.isSuccessful) {
                    return response.body()
                }
                val code = response.code()
                if (attempt == 0 && code >= 500) {
                    delay(1500)
                    continue
                }
                Log.w(TAG, "fetchVmsUserWithRetry HTTP $code for userId=$userId")
                return null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (attempt == 0) {
                    delay(1500)
                    continue
                }
                Log.w(TAG, "fetchVmsUserWithRetry failed for userId=$userId: ${e.message}")
                return null
            }
        }
        return null
    }

    /**
     * Fetches user info & permissions from `/VMS/api/User/{userId}` and applies them to `UserSession`
     * and `AiTypeHelper`.
     */
    suspend fun fetchAndApplyPermissions(
        explicitDomain: String? = null,
        explicitToken: String? = null,
        explicitUserId: Int? = null,
        initialIsAdmin: Boolean? = null,
        fallbackUsername: String? = null
    ): UserPermissions? {
        val currentUser = UserSession.userData
        val domain = (explicitDomain ?: UserSession.domain).trimEnd('/')
        val token = explicitToken ?: UserSession.accessToken
        val userId = explicitUserId ?: currentUser?.id ?: 0

        if (domain.isBlank()) {
            syncFromUserSession()
            return currentUser?.permissions
        }

        if (token.isBlank() || userId <= 0) {
            fetchAndCacheModulesConfig(domain)
            syncFromUserSession()
            return currentUser?.permissions
        }

        val vmsUser = coroutineScope {
            val modulesDeferred = async {
                fetchAndCacheModulesConfig(
                    domain = domain,
                    expectedToken = token,
                    expectedUserId = userId
                )
            }
            val userDeferred = async { fetchVmsUserWithRetry(domain = domain, token = token, userId = userId) }
            modulesDeferred.await()
            userDeferred.await()
        }
        if (vmsUser != null) {
            val resolvedUsername = vmsUser.username?.trim()?.takeIf { it.isNotEmpty() }
                ?: fallbackUsername?.trim()?.takeIf { it.isNotEmpty() }
                ?: resolveUsername(currentUser)

            val rawAdminFlag = initialIsAdmin ?: currentUser?.isAdmin ?: (resolvedUsername == "admin")
            val effectiveIsAdmin = rawAdminFlag && resolvedUsername == "admin"
            val resolvedPerms = vmsUser.extra?.permissions

            val applied = synchronized(UserSession) {
                val stillSameSession = UserSession.accessToken == token &&
                    UserSession.userData?.id == userId &&
                    UserSession.domain.trim().trimEnd('/').equals(domain, ignoreCase = true)
                if (stillSameSession) {
                    // updateUserPermissions() -> saveSession() -> syncFromUserSession()
                    UserSession.updateUserPermissions(
                        username = resolvedUsername,
                        fullName = vmsUser.name?.takeIf { it.isNotBlank() },
                        isAdmin = effectiveIsAdmin,
                        permissions = resolvedPerms
                    )
                    true
                } else {
                    false
                }
            }
            return if (applied) resolvedPerms else UserSession.userData?.permissions
        } else {
            val stillSameSession = synchronized(UserSession) {
                UserSession.accessToken == token &&
                    UserSession.userData?.id == userId &&
                    UserSession.domain.trim().trimEnd('/').equals(domain, ignoreCase = true)
            }
            if (stillSameSession) {
                syncFromUserSession()
            }
            return UserSession.userData?.permissions
        }
    }
}
