package com.tenli.oneview.ui.theme

import android.app.UiModeManager
import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Build
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object ThemeManager {
    private const val PREFS_NAME = "theme_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_OS_SYNCED_THEME_MODE = "os_synced_theme_mode"
    private const val MODE_UNSYNCED = -1

    const val MODE_LIGHT = 0
    const val MODE_DARK = 1
    const val MODE_SYSTEM = 2

    @Volatile
    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null

    private val _themeModeFlow = MutableStateFlow(MODE_SYSTEM)
    val themeModeFlow: StateFlow<Int> = _themeModeFlow.asStateFlow()

    fun prefetch(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (prefs == null) {
            prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    fun init(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val p = prefs ?: ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .also { prefs = it }
        _themeModeFlow.value = p.getInt(KEY_THEME_MODE, MODE_SYSTEM)
    }

    fun setThemeMode(mode: Int) {
        prefs?.edit {
            putInt(KEY_THEME_MODE, mode)
            putInt(KEY_OS_SYNCED_THEME_MODE, mode)
        }
        _themeModeFlow.value = mode
        appContext?.let { applySystemNightMode(it, mode) }
    }

    /**
     * Đồng bộ chế độ giao diện đã lưu với `UiModeManager` của hệ điều hành (Android 12+) tối đa 1 lần
     * sau khi nâng cấp (chạy sau Frame 1 để không tốn Binder IPC khi mở app), giúp màn hình Splash tĩnh
     * ở các lần mở sau luôn khớp đúng theme người dùng chọn trong app (Sáng / Tối / Hệ thống).
     */
    fun syncSystemNightModeIfNeeded(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val p = prefs ?: ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also { prefs = it }
        val currentMode = _themeModeFlow.value
        val syncedMode = p.getInt(KEY_OS_SYNCED_THEME_MODE, MODE_UNSYNCED)
        if (syncedMode == currentMode) return

        // Cài mới ở chế độ Hệ thống thì OS vốn đã mặc định theo hệ thống, không cần gọi IPC thừa
        if (syncedMode != MODE_UNSYNCED || currentMode != MODE_SYSTEM) {
            applySystemNightMode(ctx, currentMode)
        }
        p.edit { putInt(KEY_OS_SYNCED_THEME_MODE, currentMode) }
    }

    /**
     * Fallback cho Android 8–11 (API < 31, trước khi có `UiModeManager.setApplicationNightMode`):
     * áp `uiMode` theo theme app vào base context trước `installSplashScreen()` để Splash chọn đúng `values` / `values-night`.
     */
    fun applyToBaseContext(context: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return context
        val nightBits = when (_themeModeFlow.value) {
            MODE_LIGHT -> Configuration.UI_MODE_NIGHT_NO
            MODE_DARK -> Configuration.UI_MODE_NIGHT_YES
            else -> return context
        }
        val config = Configuration(context.resources.configuration)
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightBits
        return context.createConfigurationContext(config)
    }

    private fun applySystemNightMode(context: Context, mode: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager ?: return
        val targetNightMode = when (mode) {
            MODE_LIGHT -> UiModeManager.MODE_NIGHT_NO
            MODE_DARK -> UiModeManager.MODE_NIGHT_YES
            // Trên API 31+, MODE_NIGHT_AUTO (0 -> UI_MODE_NIGHT_UNDEFINED) xóa override riêng của app để theo hệ thống
            else -> UiModeManager.MODE_NIGHT_AUTO
        }
        runCatching { uiModeManager.setApplicationNightMode(targetNightMode) }
    }
}
