package com.tenli.oneview

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Bundle
import android.util.Log
import androidx.work.Configuration
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.tenli.oneview.data.local.EventCacheManager
import com.tenli.oneview.data.local.GlobalData
import com.tenli.oneview.data.local.HomeCacheManager
import com.tenli.oneview.data.local.MonitorCacheManager
import com.tenli.oneview.data.local.UserSession
import com.tenli.oneview.data.network.KeepAliveWorker
import com.tenli.oneview.data.network.retrofit.LoginAuthClient
import com.tenli.oneview.di.AppContainer
import com.tenli.oneview.di.DefaultAppContainer
import com.tenli.oneview.firebase.CallComingActivity
import com.tenli.oneview.firebase.FcmTokenManager
import com.tenli.oneview.service.NotificationChannels
import com.tenli.oneview.ui.component.VideoFrameCache
import com.tenli.oneview.ui.theme.ThemeManager
import com.tenli.oneview.ui.utils.AppKeys
import com.tenli.oneview.ui.utils.LocaleManager
import com.tenli.oneview.util.NetworkMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class TenliApp : Application(), ImageLoaderFactory, Configuration.Provider {

    lateinit var container: AppContainer

    /** Scope sống cùng tiến trình cho các tác vụ nền ngắn (preload cache, tải ảnh thông báo...) */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val homeCachePreloaded = AtomicBoolean(false)
    private val postFirstFrameStarted = AtomicBoolean(false)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) Log.INFO else Log.ERROR)
            .build()

    override fun newImageLoader(): ImageLoader {
        val activityManager = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryCachePercent = if (activityManager?.isLowRamDevice == true) {
            IMAGE_MEMORY_CACHE_PERCENT_LOW_RAM
        } else {
            IMAGE_MEMORY_CACHE_PERCENT
        }
        return ImageLoader.Builder(this)
            // Dùng chung connection pool/thread pool với API (xem LoginAuthClient.imageClient)
            .okHttpClient(LoginAuthClient.imageClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(memoryCachePercent)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizePercent(IMAGE_DISK_CACHE_PERCENT)
                    .maximumMaxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                    .build()
            }
            // Luôn ưu tiên đọc ảnh ngay từ DiskCache khi mở app (0ms network wait), không phụ thuộc Cache-Control của server
            .respectCacheHeaders(false)
            // Tắt crossfade mặc định & cho phép RGB_565 với ảnh không có kênh alpha để cuộn danh sách mượt 60/120fps, giảm 50% RAM bitmap
            .allowRgb565(true)
            .crossfade(false)
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        // Kích hoạt đọc song song cả 3 file SharedPreferences ở luồng nền của hệ điều hành ngay từ đầu
        // để giảm thời gian chờ đọc đĩa tuần tự trên Main Thread trước Frame 1.
        val homePrefs = getSharedPreferences(AppKeys.KEY_HOME_APP, MODE_PRIVATE)
        ThemeManager.prefetch(this)
        LocaleManager.prefetch(this)

        NetworkMonitor.init(this)
        container = DefaultAppContainer(this)
        ThemeManager.init(this)
        LocaleManager.getLocale(this)

        GlobalData.preferences = homePrefs
        // Khôi phục ngay phiên đăng nhập vào RAM bằng sessionGson gọn nhẹ (không nạp OkHttp/Retrofit/LoginAuthClient)
        runCatching { UserSession.ensureRestored(homePrefs) }

        FcmTokenManager.init(this)
        registerActivityLifecycleCallbacks(ForegroundTracker())
    }

    /**
     * Chỉ nạp sẵn cache của tab Trang chủ (màn hình hiển thị ngay ở Frame 1) khi mở [com.tenli.oneview.main.MainActivity]
     * để tránh tranh chấp CPU/I/O đĩa với quá trình dựng Frame 1; các cache tab phụ và tác vụ nền
     * sẽ chạy ngay sau khi Frame 1 đã hiển thị trong [runPostFirstFrameStartup].
     */
    fun preloadHomeCacheIfNeeded() {
        if (UserSession.accessToken.isEmpty() || UserSession.userData == null) return
        if (!homeCachePreloaded.compareAndSet(false, true)) return
        appScope.launch { runCatching { HomeCacheManager.preloadDefaultCache(this@TenliApp) } }
    }

    /**
     * Chạy 1 lần sau khi Frame 1 của [com.tenli.oneview.main.MainActivity] đã vẽ xong:
     * tạo kênh thông báo, đồng bộ KeepAliveWorker (khởi tạo WorkManager on-demand trên IO thread)
     * và nạp sẵn cache đĩa cho các tab phụ (Sự kiện / Trực tiếp).
     */
    fun runPostFirstFrameStartup() {
        if (!postFirstFrameStarted.compareAndSet(false, true)) return
        ThemeManager.syncSystemNightModeIfNeeded(this)
        val hasSession = UserSession.accessToken.isNotEmpty() && UserSession.userData != null
        val shouldRunKeepAlive = hasSession &&
            runCatching { GlobalData.preferences.getBoolean(PREF_PUSH_NOTIFICATIONS_ENABLED, true) }
                .getOrDefault(true)

        appScope.launch {
            runCatching { NotificationChannels.createAll(this@TenliApp) }
            TenliApp.syncKeepAliveWorker(this@TenliApp, shouldRunKeepAlive)
        }
        if (hasSession) {
            appScope.launch { runCatching { EventCacheManager.preloadDefaultCache(this@TenliApp) } }
            appScope.launch { runCatching { MonitorCacheManager.preloadDefaultCache(this@TenliApp) } }
        }
    }

    fun syncKeepAliveWorker(context: Context, enabled: Boolean) {
        Companion.syncKeepAliveWorker(context, enabled)
    }

    /**
     * Theo dõi app foreground/background (đếm số Activity đang started) để WebSocket chỉ chạy khi người dùng
     * đang mở app → giảm đáng kể pin/nhiệt khi app ở nền.
     * Lần cold-start đầu tiên hoãn sang sau Frame 1 (`decorView.post`) để không khởi tạo WebSocketManager
     * trong `onStart()` trước khi Splash đóng.
     * Bỏ qua [CallComingActivity] để màn cuộc gọi cảnh báo không vô tình đánh thức toàn bộ WebSocket nền.
     */
    private inner class ForegroundTracker : ActivityLifecycleCallbacks {
        private var startedCount = 0
        private var hasNotifiedFirstForeground = false

        override fun onActivityStarted(activity: Activity) {
            if (activity is CallComingActivity) return
            if (startedCount++ == 0) {
                if (!hasNotifiedFirstForeground) {
                    hasNotifiedFirstForeground = true
                    val decorView = activity.window?.decorView
                    if (decorView != null) {
                        decorView.post {
                            if (startedCount > 0) {
                                container.webSocketManager.onAppForegroundChanged(true)
                            }
                        }
                        return
                    }
                }
                container.webSocketManager.onAppForegroundChanged(true)
            }
        }

        override fun onActivityStopped(activity: Activity) {
            if (activity is CallComingActivity) return
            startedCount = (startedCount - 1).coerceAtLeast(0)
            if (startedCount == 0 && !activity.isChangingConfigurations) {
                container.webSocketManager.onAppForegroundChanged(false)
            }
        }

        override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
        override fun onActivityResumed(activity: Activity) = Unit
        override fun onActivityPaused(activity: Activity) = Unit
        override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
        override fun onActivityDestroyed(activity: Activity) = Unit
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        VideoFrameCache.trimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
        ) {
            HomeCacheManager.trimMemory()
            EventCacheManager.trimMemory()
        }
    }

    companion object {
        private const val IMAGE_MEMORY_CACHE_PERCENT = 0.25
        private const val IMAGE_MEMORY_CACHE_PERCENT_LOW_RAM = 0.15
        private const val IMAGE_DISK_CACHE_PERCENT = 0.02
        private const val IMAGE_DISK_CACHE_BYTES = 150L * 1024 * 1024
        private const val KEEP_ALIVE_WORK_NAME = "ping_firebase"
        private const val KEEP_ALIVE_WORK_INTERVAL_HOURS = 6L
        private const val PREF_PUSH_NOTIFICATIONS_ENABLED = "push_notifications_enabled"

        fun syncKeepAliveWorker(context: Context, enabled: Boolean) {
            runCatching {
                val wm = WorkManager.getInstance(context.applicationContext)
                if (enabled) {
                    val constraints = Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED) // Chỉ chạy khi có mạng
                        .setRequiresBatteryNotLow(true) // Không đánh thức máy khi pin yếu
                        .build()
                    val workRequest = PeriodicWorkRequestBuilder<KeepAliveWorker>(
                        KEEP_ALIVE_WORK_INTERVAL_HOURS,
                        TimeUnit.HOURS
                    )
                        .setConstraints(constraints)
                        .build()

                    wm.enqueueUniquePeriodicWork(
                        KEEP_ALIVE_WORK_NAME,
                        ExistingPeriodicWorkPolicy.UPDATE,
                        workRequest
                    )
                } else {
                    wm.cancelUniqueWork(KEEP_ALIVE_WORK_NAME)
                }
            }
        }
    }
}
