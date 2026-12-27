package com.tenli.oneview.data.local

import android.content.SharedPreferences
import androidx.core.content.edit
import com.google.gson.Gson
import com.tenli.oneview.model.network.UserData
import com.tenli.oneview.model.network.UserPermissions
import com.tenli.oneview.ui.utils.AppKeys
import java.util.concurrent.atomic.AtomicLong

/**
 * Phiên đăng nhập hiện tại (in-memory).
 * Các field được đọc từ nhiều thread (OkHttp interceptor/authenticator, WebSocket, UI) nên đánh dấu @Volatile
 * để mọi thread luôn thấy giá trị mới nhất (vd. token vừa được re-login).
 */
object UserSession {
    @Volatile var userData: UserData? = null
    @Volatile var accessToken: String = ""
    @Volatile var refreshToken: String = ""
    @Volatile var domain: String = ""
    @Volatile var savedUsername: String = ""
    @Volatile var savedPassword: String = ""

    /**
     * Thế hệ phiên tăng đơn điệu mỗi lần thiết lập hoặc xoá phiên đăng nhập,
     * dùng để chặn các tác vụ nền (cache/network/bitmap) của phiên cũ ghi đè sang phiên mới.
     */
    private val _sessionGeneration = AtomicLong(0L)
    val sessionGeneration: Long
        get() = _sessionGeneration.get()

    private val gson: Gson
        get() = GlobalData.sessionGson

    private const val DOMAIN_KEY = "DOMAIN_KEY"

    @Synchronized
    fun setSession(
        userData: UserData?,
        accessToken: String,
        refreshToken: String,
        domain: String,
        savedUsername: String = this.savedUsername,
        savedPassword: String = this.savedPassword
    ) {
        _sessionGeneration.incrementAndGet()
        this.userData = userData
        this.accessToken = accessToken
        this.refreshToken = refreshToken
        this.domain = domain
        this.savedUsername = savedUsername
        this.savedPassword = savedPassword
    }

    @Synchronized
    fun hasSavedCredentials(): Boolean =
        savedUsername.isNotEmpty() && savedPassword.isNotEmpty() && domain.isNotEmpty()

    /**
     * Khôi phục phiên đăng nhập từ [SharedPreferences] nếu RAM đang trống
     * (vd. khi tiến trình được hệ thống khởi chạy ngầm để nhận FCM push hoặc chạy Worker).
     */
    @Synchronized
    fun ensureRestored(prefs: SharedPreferences? = runCatching { GlobalData.preferences }.getOrNull()) {
        val sp = prefs ?: return
        if (accessToken.isNotEmpty() || refreshToken.isNotEmpty()) return
        accessToken = LocalSecretCipher.decrypt(sp.getString(AppKeys.ACCESS_TOKEN_KEY, ""))
        refreshToken = LocalSecretCipher.decrypt(sp.getString(AppKeys.REFRESH_TOKEN_KEY, ""))
        val rawDomain = sp.getString(DOMAIN_KEY, "").orEmpty().trim()
        domain = if (rawDomain.isNotEmpty() &&
            !rawDomain.startsWith("http://", ignoreCase = true) &&
            !rawDomain.startsWith("https://", ignoreCase = true)
        ) {
            "https://$rawDomain"
        } else {
            rawDomain
        }
        savedUsername = sp.getString(AppKeys.USERNAME_KEY, "").orEmpty()
        savedPassword = LocalSecretCipher.decrypt(sp.getString(AppKeys.PASSWORD_KEY, ""))
        if (accessToken.isNotEmpty() || refreshToken.isNotEmpty()) {
            _sessionGeneration.incrementAndGet()
        }
        val userDataJson = sp.getString(AppKeys.USER_DATA_KEY, null)
        if (!userDataJson.isNullOrEmpty() && userData == null) {
            userData = runCatching {
                gson.fromJson(userDataJson, UserData::class.java)?.sanitized()
            }.getOrNull()
        }
        UserPermissionManager.syncFromUserSession()
    }

    private fun UserData.sanitized(): UserData {
        val safeUuid = (uuid as String?).orEmpty()
        val safeName = (name as String?).orEmpty()
        val safeEmail = (email as String?).orEmpty()
        val safePhone = (phoneNumber as String?).orEmpty()
        return if (safeUuid === uuid && safeName === name && safeEmail === email && safePhone === phoneNumber) {
            this
        } else {
            copy(uuid = safeUuid, name = safeName, email = safeEmail, phoneNumber = safePhone)
        }
    }

    @Synchronized
    fun updateUserPermissions(
        username: String,
        fullName: String?,
        isAdmin: Boolean,
        permissions: UserPermissions?
    ) {
        val current = userData ?: return
        val currentEmail = (current.email as String?).orEmpty()
        val currentName = (current.name as String?).orEmpty()
        val resolvedUsername = username.ifBlank { current.username ?: currentEmail.ifBlank { currentName } }
        val updated = current.copy(
            name = fullName ?: currentName,
            email = resolvedUsername.ifBlank { currentEmail },
            username = resolvedUsername,
            isAdmin = isAdmin,
            permissions = permissions
        )
        userData = updated
        val prefs = runCatching { GlobalData.preferences }.getOrNull()
        saveSession(prefs)
    }

    @Synchronized
    fun clear() {
        _sessionGeneration.incrementAndGet()
        userData = null
        accessToken = ""
        refreshToken = ""
        domain = ""
        savedUsername = ""
        savedPassword = ""
        UserPermissionManager.reset()
    }

    @Synchronized
    fun saveSession(prefs: SharedPreferences?) {
        val userDataJson = gson.toJson(this.userData)
        prefs?.edit { putString(AppKeys.USER_DATA_KEY, userDataJson) }
        UserPermissionManager.syncFromUserSession()
    }
}
