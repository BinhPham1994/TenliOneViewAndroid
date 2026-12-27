package com.tenli.oneview.ui.component

import android.graphics.Bitmap
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.PixelCopy
import android.view.Surface
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import com.tenli.oneview.ui.theme.LucideIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.ui.PlayerView
import com.tenli.oneview.BuildConfig
import com.tenli.oneview.data.local.MonitorCacheManager
import com.tenli.oneview.data.network.retrofit.LoginAuthClient
import com.tenli.oneview.ui.theme.spacing
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient

/** Handler nền dùng chung cho [PixelCopy] chụp frame live mà không chặn Main thread. */
private val liveFrameCopyHandler: Handler by lazy {
    val thread = HandlerThread("LiveFramePixelCopy").apply {
        isDaemon = true
        start()
    }
    Handler(thread.looper)
}

/**
 * Shared OkHttpClient for WebSocket live video streams derived from [LoginAuthClient.baseClient]
 * so opening/closing camera streams reuses the app-wide Dispatcher and ConnectionPool.
 */
private val sharedWsStreamClient: OkHttpClient by lazy {
    LoginAuthClient.baseClient.newBuilder()
        .protocols(listOf(okhttp3.Protocol.HTTP_1_1))
        .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(0, java.util.concurrent.TimeUnit.SECONDS)
        .pingInterval(20, java.util.concurrent.TimeUnit.SECONDS)
        .build()
}

/**
 * Wrapper around FragmentedMp4Extractor that skips format sniffing.
 *
 * WebSocket fMP4 streams often don't start with a standard 'ftyp' box,
 * causing ExoPlayer's normal sniffing to fail with "NoDeclaredBrand".
 * This wrapper forces the use of FragmentedMp4Extractor regardless.
 */
@UnstableApi
private class NoSniffFragmentedMp4Extractor : Extractor {
    private val delegate = FragmentedMp4Extractor()

    override fun sniff(input: ExtractorInput): Boolean = true
    override fun init(output: ExtractorOutput) = delegate.init(output)
    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int =
        delegate.read(input, seekPosition)
    override fun seek(position: Long, timeUs: Long) = delegate.seek(position, timeUs)
    override fun release() = delegate.release()
}

private class LivePlayerResource(
    val value: ExoPlayer,
    private val onRelease: (captureCameraId: Int) -> Unit,
    private val defaultCameraId: Int
) : RememberObserver {
    private var released = false

    fun releaseOnce(captureCameraId: Int = defaultCameraId) {
        if (released) return
        released = true
        onRelease(captureCameraId)
    }

    override fun onRemembered() = Unit
    override fun onForgotten() = releaseOnce(defaultCameraId)
    override fun onAbandoned() = releaseOnce(0)
}

/**
 * Native live stream player for WebSocket fMP4 streams (H.264 / H.265).
 *
 * Uses ExoPlayer with a custom [WebSocketDataSource] for transport
 * and a forced [FragmentedMp4Extractor] (no sniff) for demuxing.
 * Android's hardware HEVC decoder handles H.265 natively.
 */
@OptIn(UnstableApi::class)
@Composable
fun LiveStreamPlayer(
    wsUrl: String,
    videoCodecTag: String = "",
    cameraId: Int = 0,
    isOriginalRatio: Boolean = false,
    isPaused: Boolean = false,
    showInternalOverlay: Boolean = false,
    onPlayingChange: (Boolean) -> Unit = {},
    onErrorChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val appContext = remember(context) { context.applicationContext }
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isLifecycleResumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isLifecycleResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val effectivePaused = isPaused || !isLifecycleResumed
    var isPlaying by remember(cameraId, wsUrl) { mutableStateOf(false) }
    var isError by remember(cameraId, wsUrl) { mutableStateOf(false) }
    var hasCapturedFrame by remember(cameraId, wsUrl) { mutableStateOf(false) }
    val isCaptureInFlight = remember(cameraId, wsUrl) { java.util.concurrent.atomic.AtomicBoolean(false) }
    val mainHandler = remember { Handler(android.os.Looper.getMainLooper()) }
    val hasPreparedOnce = remember(cameraId, wsUrl) { booleanArrayOf(false) }
    val playerViewHolder = remember(cameraId, wsUrl) { arrayOfNulls<PlayerView>(1) }
    val currentOnPlayingChange by rememberUpdatedState(onPlayingChange)
    val currentOnErrorChange by rememberUpdatedState(onErrorChange)
    val currentIsPaused by rememberUpdatedState(effectivePaused)

    fun captureCurrentFrameToCache(
        targetCameraId: Int,
        targetPlayerView: PlayerView?,
        onCompleted: ((Boolean) -> Unit)? = null
    ): Boolean {
        if (targetCameraId <= 0) return false
        if (!isCaptureInFlight.compareAndSet(false, true)) return false
        try {
            val textureView = targetPlayerView?.videoSurfaceView as? TextureView
            val surfaceTexture = textureView?.surfaceTexture
            if (textureView == null || surfaceTexture == null || surfaceTexture.isReleased) {
                isCaptureInFlight.set(false)
                return false
            }
            val w = textureView.width
            val h = textureView.height
            if (textureView.isAvailable && w > 0 && h > 0) {
                val targetW = minOf(w, 640)
                val targetH = (h * (targetW.toFloat() / w)).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val surface = Surface(surfaceTexture)
                try {
                    PixelCopy.request(
                        surface,
                        bmp,
                        { copyResult ->
                            isCaptureInFlight.set(false)
                            runCatching { surface.release() }
                            val ok = copyResult == PixelCopy.SUCCESS
                            if (ok) {
                                MonitorCacheManager.saveCapturedCameraFrame(appContext, targetCameraId, bmp)
                            } else {
                                bmp.recycle()
                            }
                            if (onCompleted != null) {
                                mainHandler.post { onCompleted(ok) }
                            }
                        },
                        liveFrameCopyHandler
                    )
                    return true
                } catch (_: Exception) {
                    isCaptureInFlight.set(false)
                    runCatching { surface.release() }
                    bmp.recycle()
                }
            } else {
                isCaptureInFlight.set(false)
            }
        } catch (_: Exception) {
            isCaptureInFlight.set(false)
        }
        return false
    }

    // Đồng bộ LivePlayer.vue: chụp 1 frame sau 900ms khi luồng live bắt đầu phát.
    // Chỉ đánh dấu hasCapturedFrame = true khi PixelCopy.SUCCESS để lỗi nhất thời không chặn vĩnh viễn.
    LaunchedEffect(isPlaying, effectivePaused, cameraId, wsUrl) {
        val boundCameraId = cameraId
        if (isPlaying && !effectivePaused && !hasCapturedFrame && boundCameraId > 0) {
            delay(900L)
            captureCurrentFrameToCache(boundCameraId, playerViewHolder[0]) { ok ->
                if (ok) hasCapturedFrame = true
            }
        }
    }

    val playerListener = remember(cameraId, wsUrl) {
        object : Player.Listener {
            override fun onRenderedFirstFrame() {
                isPlaying = true
                isError = false
                currentOnPlayingChange(true)
                currentOnErrorChange(false)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED && !currentIsPaused) {
                    isError = true
                    isPlaying = false
                    currentOnPlayingChange(false)
                    currentOnErrorChange(true)
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (currentIsPaused) return
                Log.e("LiveStreamPlayer", "ExoPlayer error: ${error.message}", error)
                isError = true
                isPlaying = false
                currentOnPlayingChange(false)
                currentOnErrorChange(true)
            }
        }
    }

    val analyticsListener = remember(cameraId, wsUrl) {
        object : AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: AnalyticsListener.EventTime,
                decoderName: String,
                initializedTimestampMs: Long,
                initializationDurationMs: Long
            ) {
                val isSoftwareDecoder = decoderName.startsWith("c2.android.", ignoreCase = true) ||
                    decoderName.startsWith("OMX.google.", ignoreCase = true)
                if (isSoftwareDecoder) {
                    Log.w("LiveStreamPlayer", "Software video decoder fallback active: $decoderName (camId=$cameraId)")
                } else if (BuildConfig.DEBUG) {
                    Log.d("LiveStreamPlayer", "Video decoder initialized: $decoderName (camId=$cameraId)")
                }
            }
        }
    }

    val exoPlayerResource = remember(cameraId, wsUrl) {
        val dataSourceFactory = DataSource.Factory {
            WebSocketDataSource(sharedWsStreamClient)
        }

        val extractorsFactory = ExtractorsFactory {
            arrayOf(NoSniffFragmentedMp4Extractor())
        }

        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory, extractorsFactory)
            .setLoadErrorHandlingPolicy(object : androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy {
                override fun getRetryDelayMsFor(loadErrorInfo: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                    return C.TIME_UNSET // Fail fast: do not retry internally with the same burned token
                }
                override fun getMinimumLoadableRetryCount(dataType: Int): Int = 0
                override fun getFallbackSelectionFor(
                    fallbackOptions: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackOptions,
                    loadErrorInfo: androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
                ): androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackSelection? = null
            })
            .createMediaSource(MediaItem.fromUri(wsUrl))

        // Vô hiệu hoá track Audio vì live view luôn tắt tiếng (volume = 0f) và nhiều camera CCTV
        // có track audio rỗng/lệch PTS trong moov khiến MediaCodecAudioRenderer chặn việc render frame video.
        val trackSelector = DefaultTrackSelector(appContext).apply {
            setParameters(
                buildUponParameters()
                    .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
            )
        }

        // Giảm buffer khởi động xuống 100ms để hiển thị frame đầu tiên ngay lập tức như MSE trên web
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 1500,
                /* maxBufferMs = */ 12000,
                /* bufferForPlaybackMs = */ 100,
                /* bufferForPlaybackAfterRebufferMs = */ 300
            )
            .setTargetBufferBytes(8 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(true)
            .setBackBuffer(0, false)
            .build()

        val renderersFactory = androidx.media3.exoplayer.DefaultRenderersFactory(appContext)
            .setEnableDecoderFallback(true)

        val player = ExoPlayer.Builder(appContext, renderersFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                volume = 0f // Muted – same as web player
                addListener(playerListener)
                addAnalyticsListener(analyticsListener)
                setMediaSource(mediaSource)
                playWhenReady = false
            }

        LivePlayerResource(
            value = player,
            defaultCameraId = cameraId,
            onRelease = { captureCameraId ->
                val pv = playerViewHolder[0]
                if (pv?.player === player) {
                    if (isPlaying && !hasCapturedFrame && captureCameraId > 0) {
                        captureCurrentFrameToCache(captureCameraId, pv)
                    }
                    pv.player = null
                }
                playerViewHolder[0] = null
                player.removeListener(playerListener)
                player.removeAnalyticsListener(analyticsListener)
                player.clearVideoSurface()
                player.stop()
                player.release()
            }
        )
    }
    val exoPlayer = exoPlayerResource.value

    // Khi bắt đầu trượt đóng màn hình Live hoặc khi app xuống nền (effectivePaused = true): ngắt ngay WebSocket & giải mã video
    // nhưng giữ nguyên frame hình cuối cùng trên TextureView cho đến khi hiệu ứng trượt 240ms kết thúc.
    LaunchedEffect(effectivePaused, exoPlayer) {
        if (effectivePaused) {
            if (isPlaying && !hasCapturedFrame && cameraId > 0) {
                if (captureCurrentFrameToCache(cameraId, playerViewHolder[0])) {
                    hasCapturedFrame = true
                }
            }
            exoPlayer.playWhenReady = false
            if (exoPlayer.playbackState != Player.STATE_IDLE) {
                exoPlayer.stop()
            }
        } else if (exoPlayer.playbackState == Player.STATE_IDLE) {
            if (hasPreparedOnce[0]) {
                // Token WebSocket 1 lần đã được sử dụng trước khi pause/stop; báo lỗi để màn hình cha cấp token mới.
                isPlaying = false
                isError = true
                currentOnPlayingChange(false)
                currentOnErrorChange(true)
            } else {
                isError = false
                hasPreparedOnce[0] = true
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }
        } else {
            exoPlayer.playWhenReady = true
        }
    }

    DisposableEffect(exoPlayerResource, cameraId) {
        val boundCameraId = cameraId
        onDispose {
            exoPlayerResource.releaseOnce(boundCameraId)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val targetResizeMode = if (isOriginalRatio) {
            androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
        } else {
            androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
        }
        AndroidView(
            factory = { ctx ->
                android.view.LayoutInflater.from(ctx).inflate(com.tenli.oneview.R.layout.view_exo_texture, null).apply {
                    (this as PlayerView).apply {
                        playerViewHolder[0] = this
                        player = exoPlayer
                        useController = false
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        resizeMode = targetResizeMode
                    }
                }
            },
            update = { view ->
                (view as PlayerView).let {
                    playerViewHolder[0] = it
                    if (it.player !== exoPlayer) {
                        it.player = exoPlayer
                    }
                    if (it.resizeMode != targetResizeMode) {
                        it.resizeMode = targetResizeMode
                    }
                }
            },
            onRelease = { view ->
                if (playerViewHolder[0] === view) {
                    playerViewHolder[0] = null
                }
                (view as? PlayerView)?.player = null
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = if (isPlaying) 1f else 0f }
        )

        if (showInternalOverlay && !isPlaying) {
            val isEn = rememberIsEnglish()
            val spacing = MaterialTheme.spacing
            Box(Modifier.fillMaxSize(), Alignment.Center) {
                if (isError) {
                    androidx.compose.foundation.layout.Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                    ) {
                        Icon(
                            imageVector = LucideIcons.Video,
                            contentDescription = if (isEn) "Playback error" else "Lỗi phát",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(spacing.iconExtraLarge)
                        )
                        androidx.compose.foundation.layout.Spacer(Modifier.size(spacing.space8))
                        Text(
                            text = if (isEn) "Cannot play video" else "Không thể phát video",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    }
                } else {
                    WaveDotsLoading()
                }
            }
        }
    }
}
