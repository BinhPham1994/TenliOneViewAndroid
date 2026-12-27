package com.tenli.oneview.firebase

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Điều khiển nhạc chuông, AudioFocus và chế độ rung của màn hình cuộc gọi cảnh báo.
 */
internal class CallRingtoneController(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var ringtoneLoopJob: Job? = null

    val isPlaying: Boolean
        get() = ringtone?.isPlaying == true

    fun start(shouldKeepLooping: () -> Boolean) {
        stop()
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val ringerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL

        val ringAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        if (ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            runCatching {
                val focusReq = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(ringAttrs)
                    .build()
                audioManager?.requestAudioFocus(focusReq)
                audioFocusRequest = focusReq
            }
            ringtone = try {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                RingtoneManager.getRingtone(appContext, uri)?.apply {
                    audioAttributes = ringAttrs
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isLooping = true
                    play()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Cannot play ringtone", e)
                null
            }
            // Android 8.0/8.1 (API 26-27) chưa hỗ trợ Ringtone.isLooping -> lặp lại chuông đến khi người dùng tương tác
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P && ringtone != null) {
                ringtoneLoopJob = scope.launch {
                    while (shouldKeepLooping() && ringtone != null) {
                        delay(1500L)
                        val r = ringtone ?: break
                        if (!r.isPlaying) {
                            runCatching { r.play() }
                        }
                    }
                }
            }
        }

        // Chỉ bật rung lặp theo nhịp cuộc gọi khi thiết bị không ở chế độ Im lặng (RINGER_MODE_SILENT)
        if (ringerMode != AudioManager.RINGER_MODE_SILENT) {
            runCatching {
                val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val vm = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
                if (vib?.hasVibrator() == true) {
                    vibrator = vib
                    val pattern = longArrayOf(0L, 1000L, 800L)
                    val effect = VibrationEffect.createWaveform(pattern, 0)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val vibAttrs = VibrationAttributes.Builder()
                            .setUsage(VibrationAttributes.USAGE_RINGTONE)
                            .build()
                        vib.vibrate(effect, vibAttrs)
                    } else {
                        @Suppress("DEPRECATION")
                        vib.vibrate(effect, ringAttrs)
                    }
                }
            }
        }
    }

    fun stop() {
        ringtoneLoopJob?.cancel()
        ringtoneLoopJob = null
        ringtone?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                Log.w(TAG, "Cannot stop ringtone", e)
            }
        }
        ringtone = null
        audioFocusRequest?.let { req ->
            runCatching {
                val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                am?.abandonAudioFocusRequest(req)
            }
        }
        audioFocusRequest = null
        vibrator?.let {
            runCatching { it.cancel() }
        }
        vibrator = null
    }

    private companion object {
        const val TAG = "CallRingtoneController"
    }
}
