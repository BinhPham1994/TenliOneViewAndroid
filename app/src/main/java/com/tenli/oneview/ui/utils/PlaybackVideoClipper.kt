package com.tenli.oneview.ui.utils

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import com.tenli.oneview.ui.features.monitor.PlaybackClipInterval
import java.io.File
import java.nio.ByteBuffer
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Thông số cắt cho 1 đoạn clip MP4 nguồn khi xuất đoạn video ghi hình trực tiếp trên Playback.
 */
data class PlaybackClipSegmentSpec(
    val videoUrl: String,
    val startOffsetMs: Long? = null,
    val endOffsetMs: Long? = null
)

/**
 * Kết quả cắt & nối lossless các đoạn MP4.
 */
data class PlaybackClipMuxResult(
    val outputFile: File,
    val durationMs: Long,
    val skippedIncompatibleCount: Int
)

/**
 * Tiện ích cắt chính xác theo keyframe và nối nhiều đoạn MP4 (lossless stream-copy) bằng
 * [MediaExtractor] + [MediaMuxer] gốc của Android (H.264 / H.265 + giữ âm thanh AAC tương thích).
 * Đồng bộ quy tắc nghiệp vụ của `PlaybackPage.vue` & `videoRemuxer.ts` trên `tenli-oneview`.
 */
object PlaybackVideoClipper {

    const val MAX_RECORD_DURATION_MS = 30L * 60L * 1000L
    const val MAX_RECORD_CLIPS = 30
    const val MIN_RECORD_DURATION_MS = 500L
    private const val TRIM_EDGE_TOLERANCE_MS = 250L
    private const val MIN_BUFFER_CAPACITY_BYTES = 2 * 1024 * 1024
    private const val MAX_BUFFER_CAPACITY_BYTES = 8 * 1024 * 1024
    private const val DEFAULT_FRAME_DURATION_US = 40_000L // ~25 fps fallback

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val NON_SAFE_FILENAME_REGEX = Regex("[^a-zA-Z0-9_-]+")
    private val EDGE_UNDERSCORE_REGEX = Regex("^_+|_+$")

    private val COMPATIBLE_MP4_AUDIO_MIMES = setOf(
        MediaFormat.MIMETYPE_AUDIO_AAC,
        MediaFormat.MIMETYPE_AUDIO_MPEG,
        MediaFormat.MIMETYPE_AUDIO_AMR_NB,
        MediaFormat.MIMETYPE_AUDIO_AMR_WB
    )

    private val compactDateFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyyMMdd", Locale.US)
    }

    private val compactClockFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HHmmss", Locale.US)
    }

    /**
     * Tính danh sách đoạn clip nguồn và mốc cắt tương đối `[startOffsetMs, endOffsetMs]`
     * cho khoảng ghi hình `[startEpochMs, endEpochMs]` (giới hạn tối đa [maxClips] đoạn).
     */
    fun computeClipSegmentSpecs(
        clips: List<PlaybackClipInterval>,
        startEpochMs: Long,
        endEpochMs: Long,
        maxClips: Int = MAX_RECORD_CLIPS
    ): List<PlaybackClipSegmentSpec> {
        if (clips.isEmpty() || endEpochMs <= startEpochMs) return emptyList()
        val spanned = clips
            .filter { it.endMs > startEpochMs && it.startMs < endEpochMs && it.video.videoLink.isNotBlank() }
            .take(maxClips)
        if (spanned.isEmpty()) return emptyList()

        return spanned.mapIndexed { idx, clip ->
            val isFirst = idx == 0
            val isLast = idx == spanned.lastIndex
            val segStartMs = if (isFirst && startEpochMs > clip.startMs + TRIM_EDGE_TOLERANCE_MS) {
                (startEpochMs - clip.startMs).coerceAtLeast(0L)
            } else {
                null
            }
            val segEndMs = if (isLast && endEpochMs < clip.endMs - TRIM_EDGE_TOLERANCE_MS) {
                (endEpochMs - clip.startMs).coerceAtLeast(100L)
            } else {
                null
            }
            PlaybackClipSegmentSpec(
                videoUrl = clip.video.videoLink,
                startOffsetMs = segStartMs,
                endOffsetMs = segEndMs
            )
        }
    }

    fun sanitizeFilenamePart(raw: String): String {
        if (raw.isBlank()) return "camera"
        val stripped = Normalizer.normalize(raw, Normalizer.Form.NFD)
            .replace(DIACRITICS_REGEX, "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .replace(NON_SAFE_FILENAME_REGEX, "_")
            .replace(EDGE_UNDERSCORE_REGEX, "")
            .take(40)
        return stripped.ifBlank { "camera" }
    }

    fun buildClipFileName(
        cameraName: String,
        startEpochMs: Long,
        endEpochMs: Long
    ): String {
        val safeCam = sanitizeFilenamePart(cameraName)
        val dateStamp = compactDateFormat.get()?.format(Date(startEpochMs)).orEmpty()
        val startStamp = compactClockFormat.get()?.format(Date(startEpochMs)).orEmpty()
        val endStamp = compactClockFormat.get()?.format(Date(endEpochMs.coerceAtLeast(startEpochMs))).orEmpty()
        return "clip_${safeCam}_${dateStamp}_${startStamp}-${endStamp}.mp4"
    }

    fun formatRecordingDuration(durationMs: Long): String {
        val totalSec = (durationMs.coerceAtLeast(0L) / 1000L)
        val minutes = totalSec / 60L
        val seconds = totalSec % 60L
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    private data class TrackSignature(
        val mime: String,
        val width: Int,
        val height: Int
    )

    private data class AudioSignature(
        val mime: String,
        val sampleRate: Int,
        val channelCount: Int
    )

    private fun MediaFormat.intOrDefault(key: String, default: Int = 0): Int =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(default) else default

    private fun readSampleSafe(
        extractor: MediaExtractor,
        bufferHolder: Array<ByteBuffer>
    ): Int {
        while (true) {
            val buf = bufferHolder[0]
            buf.clear()
            try {
                return extractor.readSampleData(buf, 0)
            } catch (e: IllegalArgumentException) {
                val nextCap = (buf.capacity() * 2).coerceAtMost(MAX_BUFFER_CAPACITY_BYTES)
                if (nextCap <= buf.capacity()) throw e
                bufferHolder[0] = ByteBuffer.allocateDirect(nextCap)
            }
        }
    }

    /**
     * Cắt theo keyframe và nối tuần tự nhiều tệp MP4 cục bộ sang [outputFile] không giải mã lại (lossless).
     * Bỏ qua các đoạn chuyển đổi codec/độ phân giải (vd. main ↔ sub) để đảm bảo tệp xuất luôn phát ổn định.
     */
    fun clipAndConcatMp4Files(
        segmentFiles: List<Pair<File, PlaybackClipSegmentSpec>>,
        outputFile: File,
        isCancelled: () -> Boolean = { false }
    ): PlaybackClipMuxResult {
        require(segmentFiles.isNotEmpty()) { "No video segments provided for clipping" }

        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var muxVideoTrack = -1
        var muxAudioTrack = -1
        var masterVideoSig: TrackSignature? = null
        var masterAudioSig: AudioSignature? = null

        var runningOffsetUs = 0L
        var lastWrittenVideoPtsUs = Long.MIN_VALUE
        var lastWrittenAudioPtsUs = Long.MIN_VALUE
        var writtenVideoSamples = 0
        var skippedIncompatibleCount = 0

        val bufferHolder = arrayOf(ByteBuffer.allocateDirect(MIN_BUFFER_CAPACITY_BYTES))
        val bufferInfo = MediaCodec.BufferInfo()

        try {
            for ((file, spec) in segmentFiles) {
                if (isCancelled()) throw InterruptedException("Clip export cancelled")
                if (!file.exists() || file.length() <= 0L) continue

                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(file.absolutePath)
                    var srcVideoTrack = -1
                    var srcAudioTrack = -1
                    var videoFormat: MediaFormat? = null
                    var audioFormat: MediaFormat? = null

                    for (i in 0 until extractor.trackCount) {
                        val fmt = extractor.getTrackFormat(i)
                        val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                        if (srcVideoTrack < 0 && mime.startsWith("video/")) {
                            srcVideoTrack = i
                            videoFormat = fmt
                        } else if (srcAudioTrack < 0 && mime.startsWith("audio/")) {
                            srcAudioTrack = i
                            audioFormat = fmt
                        }
                    }

                    if (srcVideoTrack < 0 || videoFormat == null) continue

                    val videoSig = TrackSignature(
                        mime = videoFormat.getString(MediaFormat.KEY_MIME).orEmpty(),
                        width = videoFormat.intOrDefault(MediaFormat.KEY_WIDTH),
                        height = videoFormat.intOrDefault(MediaFormat.KEY_HEIGHT)
                    )

                    val maxInputSize = videoFormat.intOrDefault(MediaFormat.KEY_MAX_INPUT_SIZE)
                    if (maxInputSize > bufferHolder[0].capacity() && maxInputSize <= MAX_BUFFER_CAPACITY_BYTES) {
                        bufferHolder[0] = ByteBuffer.allocateDirect(maxInputSize)
                    }

                    if (muxer == null) {
                        outputFile.parentFile?.mkdirs()
                        muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                        val rotation = videoFormat.intOrDefault(MediaFormat.KEY_ROTATION)
                        if (rotation != 0) {
                            runCatching { muxer.setOrientationHint(rotation) }
                        }
                        muxVideoTrack = muxer.addTrack(videoFormat)
                        masterVideoSig = videoSig

                        if (srcAudioTrack >= 0 && audioFormat != null) {
                            val aMime = audioFormat.getString(MediaFormat.KEY_MIME).orEmpty()
                            if (aMime in COMPATIBLE_MP4_AUDIO_MIMES) {
                                val addedAudio = runCatching { muxer.addTrack(audioFormat) }.getOrDefault(-1)
                                if (addedAudio >= 0) {
                                    muxAudioTrack = addedAudio
                                    masterAudioSig = AudioSignature(
                                        mime = aMime,
                                        sampleRate = audioFormat.intOrDefault(MediaFormat.KEY_SAMPLE_RATE),
                                        channelCount = audioFormat.intOrDefault(MediaFormat.KEY_CHANNEL_COUNT)
                                    )
                                }
                            }
                        }

                        muxer.start()
                        muxerStarted = true
                    } else {
                        val expected = masterVideoSig
                        if (expected != null && (
                                videoSig.mime != expected.mime ||
                                    (expected.width > 0 && videoSig.width > 0 && videoSig.width != expected.width) ||
                                    (expected.height > 0 && videoSig.height > 0 && videoSig.height != expected.height)
                                )
                        ) {
                            skippedIncompatibleCount++
                            continue
                        }
                    }

                    val includeAudioForSeg = muxAudioTrack >= 0 &&
                        srcAudioTrack >= 0 &&
                        audioFormat != null &&
                        masterAudioSig != null &&
                        audioFormat.getString(MediaFormat.KEY_MIME).orEmpty() == masterAudioSig.mime &&
                        audioFormat.intOrDefault(MediaFormat.KEY_SAMPLE_RATE) == masterAudioSig.sampleRate &&
                        audioFormat.intOrDefault(MediaFormat.KEY_CHANNEL_COUNT) == masterAudioSig.channelCount

                    // 1. Trích và ghi track Video theo ranh giới keyframe
                    extractor.selectTrack(srcVideoTrack)
                    val startUs = spec.startOffsetMs?.takeIf { it > 0L }?.times(1000L)
                    val endUs = spec.endOffsetMs?.takeIf { it >= 0L }?.times(1000L)
                    if (startUs != null) {
                        extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                    } else {
                        extractor.seekTo(0L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                    }

                    var segBaseUs = -1L
                    var segMaxRelVideoPtsUs = 0L
                    var prevRawVideoPtsUs = -1L
                    var estimatedFrameDurUs = DEFAULT_FRAME_DURATION_US
                    var segVideoCount = 0

                    while (true) {
                        if (isCancelled()) throw InterruptedException("Clip export cancelled")
                        val sampleSize = readSampleSafe(extractor, bufferHolder)
                        if (sampleSize < 0) break

                        val samplePtsUs = extractor.sampleTime
                        if (samplePtsUs < 0L) {
                            extractor.advance()
                            continue
                        }
                        val sampleFlags = extractor.sampleFlags
                        val isSync = (sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0

                        // Đảm bảo MỌI đoạn (kể cả đoạn thứ 2 trở đi) đều bắt đầu từ một keyframe hợp lệ
                        // để không tạo macroblock rác và không gán nhầm cờ KEY_FRAME cho P/B-frame.
                        if (segBaseUs < 0L) {
                            if (!isSync) {
                                if (!extractor.advance()) break
                                continue
                            }
                            segBaseUs = samplePtsUs
                        }

                        if (endUs != null && samplePtsUs > endUs && segVideoCount > 0) {
                            break
                        }

                        val relPtsUs = (samplePtsUs - segBaseUs).coerceAtLeast(0L)
                        if (prevRawVideoPtsUs >= 0L) {
                            val delta = abs(samplePtsUs - prevRawVideoPtsUs)
                            if (delta in 8_000L..250_000L) {
                                estimatedFrameDurUs = delta
                            }
                        }
                        prevRawVideoPtsUs = samplePtsUs
                        if (relPtsUs > segMaxRelVideoPtsUs) {
                            segMaxRelVideoPtsUs = relPtsUs
                        }

                        var outPtsUs = runningOffsetUs + relPtsUs
                        if (segVideoCount == 0 && lastWrittenVideoPtsUs != Long.MIN_VALUE && outPtsUs <= lastWrittenVideoPtsUs) {
                            runningOffsetUs = lastWrittenVideoPtsUs + estimatedFrameDurUs
                            outPtsUs = runningOffsetUs + relPtsUs
                        } else if (outPtsUs == lastWrittenVideoPtsUs) {
                            outPtsUs += 1L
                        }
                        lastWrittenVideoPtsUs = outPtsUs

                        bufferInfo.offset = 0
                        bufferInfo.size = sampleSize
                        bufferInfo.presentationTimeUs = outPtsUs
                        bufferInfo.flags = if (isSync) {
                            MediaCodec.BUFFER_FLAG_KEY_FRAME
                        } else {
                            0
                        }
                        muxer.writeSampleData(muxVideoTrack, bufferHolder[0], bufferInfo)
                        segVideoCount++
                        writtenVideoSamples++

                        if (!extractor.advance()) break
                    }

                    extractor.unselectTrack(srcVideoTrack)

                    if (segVideoCount == 0 || segBaseUs < 0L) {
                        continue
                    }

                    val segDurationUs = (segMaxRelVideoPtsUs + estimatedFrameDurUs).coerceAtLeast(DEFAULT_FRAME_DURATION_US)

                    // 2. Trích và ghi track Audio tương ứng cùng mốc [segBaseUs .. segBaseUs + segDurationUs]
                    if (includeAudioForSeg) {
                        val isFirstAudioSeg = lastWrittenAudioPtsUs == Long.MIN_VALUE
                        // Đoạn đầu cho phép pre-roll 40ms; các đoạn nối tiếp siết chặt [segBaseUs, segBaseUs + segDurationUs)
                        // và bỏ qua frame trùng/lấn PTS thay vì nén sát +1µs gây tiếng "tách" ở điểm nối
                        val audioMinUs = if (isFirstAudioSeg) (segBaseUs - 40_000L).coerceAtLeast(0L) else segBaseUs
                        val audioMaxUs = segBaseUs + segDurationUs
                        extractor.selectTrack(srcAudioTrack)
                        extractor.seekTo(audioMinUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

                        while (true) {
                            if (isCancelled()) throw InterruptedException("Clip export cancelled")
                            val sampleSize = readSampleSafe(extractor, bufferHolder)
                            if (sampleSize < 0) break

                            val samplePtsUs = extractor.sampleTime
                            if (samplePtsUs < audioMinUs) {
                                if (!extractor.advance()) break
                                continue
                            }
                            if (samplePtsUs >= audioMaxUs) break

                            val outPtsUs = runningOffsetUs + (samplePtsUs - segBaseUs).coerceAtLeast(0L)
                            if (outPtsUs <= lastWrittenAudioPtsUs) {
                                if (!extractor.advance()) break
                                continue
                            }
                            lastWrittenAudioPtsUs = outPtsUs

                            bufferInfo.offset = 0
                            bufferInfo.size = sampleSize
                            bufferInfo.presentationTimeUs = outPtsUs
                            bufferInfo.flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                                MediaCodec.BUFFER_FLAG_KEY_FRAME
                            } else {
                                0
                            }
                            muxer.writeSampleData(muxAudioTrack, bufferHolder[0], bufferInfo)

                            if (!extractor.advance()) break
                        }
                        extractor.unselectTrack(srcAudioTrack)
                    }

                    runningOffsetUs = maxOf(
                        runningOffsetUs + segDurationUs,
                        if (lastWrittenVideoPtsUs != Long.MIN_VALUE) lastWrittenVideoPtsUs + estimatedFrameDurUs else 0L
                    )
                } finally {
                    runCatching { extractor.release() }
                }
            }

            check(muxerStarted && writtenVideoSamples > 0) {
                "No decodable video samples in selected recording range"
            }

            muxer?.stop()
            muxerStarted = false

            return PlaybackClipMuxResult(
                outputFile = outputFile,
                durationMs = (runningOffsetUs / 1000L).coerceAtLeast(1L),
                skippedIncompatibleCount = skippedIncompatibleCount
            )
        } catch (t: Throwable) {
            if (muxerStarted) {
                runCatching { muxer?.stop() }
            }
            runCatching { outputFile.delete() }
            throw t
        } finally {
            runCatching { muxer?.release() }
        }
    }
}
