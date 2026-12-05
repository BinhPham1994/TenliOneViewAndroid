package com.tenli.oneview.ui.features.monitor

import com.tenli.oneview.model.network.VideoModel
import java.util.Calendar

/** Khoảng thời gian đóng mở theo epoch ms phục vụ theo dõi vùng đã quét và vùng trống trên Timeline. */
internal data class PlaybackTimeInterval(
    val startMs: Long,
    val endMs: Long
)

/** Trạng thái Timeline 24h của 1 ngày sau khi gộp linh hoạt luồng main (ưu tiên) và luồng sub (bù khoảng trống). */
internal data class PlaybackTimelineDayState(
    val dateMs: Long,
    val clips: List<PlaybackClipInterval>,
    val mainClips: List<PlaybackClipInterval>,
    val subClips: List<PlaybackClipInterval>,
    val segments: List<PlaybackTimelineSegment>,
    val hourBuckets: List<PlaybackHourBucket>,
    val scannedRanges: List<PlaybackTimeInterval>,
    val mainScannedRanges: List<PlaybackTimeInterval>,
    val subScannedRanges: List<PlaybackTimeInterval>,
    val hasOlderClips: Boolean,
    val updatedAt: Long
)

internal data class SingleChannelFetchResult(
    val videos: List<VideoModel>,
    val rawCount: Int,
    val isSuccess: Boolean,
    val isNetworkError: Boolean,
    val error: Throwable? = null
)

internal data class FlexibleBatchFetchResult(
    val videos: List<VideoModel>,
    val scannedRange: PlaybackTimeInterval,
    val mainScannedRange: PlaybackTimeInterval?,
    val subScannedRange: PlaybackTimeInterval?,
    val isSuccess: Boolean,
    val error: Throwable? = null
)

/**
 * Engine xử lý Playback VMS linh hoạt đồng bộ với `PlaybackPage.vue` của `tenli-oneview`:
 * 1. Luôn ưu tiên tải luồng `main` trước trong khoảng `[fromMs, toMs]` (bỏ qua nếu đã quét xong `main`).
 * 2. Nếu `main` không phủ kín khoảng vừa quét (thiếu cả ngày hoặc có khoảng trống >= 90s),
 *    tự động gọi luồng `sub` để lấp đầy các khoảng chưa có `main`.
 * 3. Khi gộp vào Timeline: giữ toàn bộ clip `main`, chỉ nhận clip `sub` ở các đoạn không chồng lấn `main`.
 */
internal object PlaybackTimelineEngine {
    const val CHANNEL_MAIN = "main"
    const val CHANNEL_SUB = "sub"

    const val DEFAULT_CLIP_DURATION_MS = 60_000L
    const val SEGMENT_MERGE_GAP_MS = 5_000L
    const val MAIN_COVER_MERGE_TOLERANCE_MS = 30_000L
    const val SUB_FALLBACK_MIN_GAP_MS = 90_000L
    const val MAIN_PRIORITY_MERGE_TOLERANCE_MS = 15_000L
    const val SUB_MAX_OVERLAP_MS = 25_000L
    const val SCANNED_MERGE_TOLERANCE_MS = 10_000L
    const val UNLOADED_GAP_TOLERANCE_MS = 15_000L

    private val VIDEO_FILENAME_CHANNEL_REGEX = Regex(
        """\d{4}-\d{2}-\d{2}-\d{2}-\d{2}-\d{2}-\d+-(\d+)\.[a-zA-Z0-9]+"""
    )

    fun inferClipChannel(video: VideoModel): String {
        val explicit = video.streamChannel
        if (explicit == CHANNEL_MAIN || explicit == CHANNEL_SUB) return explicit
        val match = VIDEO_FILENAME_CHANNEL_REGEX.find(video.videoLink)
        if (match != null) {
            return if (match.groupValues[1] == "1") CHANNEL_SUB else CHANNEL_MAIN
        }
        return CHANNEL_MAIN
    }

    fun mergeTimeIntervals(
        intervals: List<PlaybackTimeInterval>,
        toleranceMs: Long = SEGMENT_MERGE_GAP_MS
    ): List<PlaybackTimeInterval> {
        val valid = intervals
            .filter { it.endMs > it.startMs }
            .sortedBy { it.startMs }
        if (valid.isEmpty()) return emptyList()
        val merged = ArrayList<PlaybackTimeInterval>(valid.size)
        var curStart = valid[0].startMs
        var curEnd = valid[0].endMs
        for (i in 1 until valid.size) {
            val next = valid[i]
            if (next.startMs <= curEnd + toleranceMs) {
                if (next.endMs > curEnd) curEnd = next.endMs
            } else {
                merged.add(PlaybackTimeInterval(curStart, curEnd))
                curStart = next.startMs
                curEnd = next.endMs
            }
        }
        merged.add(PlaybackTimeInterval(curStart, curEnd))
        return merged
    }

    fun computeIntervalOverlapMs(
        startMs: Long,
        endMs: Long,
        covered: List<PlaybackTimeInterval>
    ): Long {
        var overlap = 0L
        for (r in covered) {
            if (r.endMs <= startMs) continue
            if (r.startMs >= endMs) break
            val s = maxOf(startMs, r.startMs)
            val e = minOf(endMs, r.endMs)
            if (e > s) overlap += (e - s)
        }
        return overlap
    }

    fun isIntervalCovered(
        ranges: List<PlaybackTimeInterval>,
        startMs: Long,
        endMs: Long,
        toleranceMs: Long = UNLOADED_GAP_TOLERANCE_MS
    ): Boolean {
        if (endMs <= startMs + toleranceMs) return true
        val merged = mergeTimeIntervals(ranges, toleranceMs = SCANNED_MERGE_TOLERANCE_MS)
        var cursor = startMs
        for (r in merged) {
            if (r.endMs <= cursor) continue
            if (r.startMs > cursor + toleranceMs) return false
            cursor = maxOf(cursor, r.endMs)
            if (cursor >= endMs - toleranceMs) return true
        }
        return cursor >= endMs - toleranceMs
    }

    fun subtractIntervals(
        window: PlaybackTimeInterval,
        covered: List<PlaybackTimeInterval>,
        minGapMs: Long = SUB_FALLBACK_MIN_GAP_MS
    ): List<PlaybackTimeInterval> {
        if (window.endMs <= window.startMs + minGapMs) return emptyList()
        val clamped = covered.map { r ->
            PlaybackTimeInterval(
                startMs = r.startMs.coerceIn(window.startMs, window.endMs),
                endMs = r.endMs.coerceIn(window.startMs, window.endMs)
            )
        }
        val merged = mergeTimeIntervals(clamped, toleranceMs = SCANNED_MERGE_TOLERANCE_MS)
        val gaps = ArrayList<PlaybackTimeInterval>()
        var cursor = window.startMs
        for (r in merged) {
            if (r.startMs - cursor >= minGapMs) {
                gaps.add(PlaybackTimeInterval(cursor, r.startMs))
            }
            cursor = maxOf(cursor, r.endMs)
        }
        if (window.endMs - cursor >= minGapMs) {
            gaps.add(PlaybackTimeInterval(cursor, window.endMs))
        }
        return gaps
    }

    fun findNextUnloadedGap(
        scannedRanges: List<PlaybackTimeInterval>,
        minMs: Long,
        maxMs: Long
    ): PlaybackTimeInterval? {
        if (maxMs <= minMs + UNLOADED_GAP_TOLERANCE_MS) return null
        val clamped = scannedRanges.map { r ->
            PlaybackTimeInterval(
                startMs = r.startMs.coerceIn(minMs, maxMs),
                endMs = r.endMs.coerceIn(minMs, maxMs)
            )
        }
        val merged = mergeTimeIntervals(clamped, toleranceMs = SCANNED_MERGE_TOLERANCE_MS)
        if (merged.isEmpty()) return PlaybackTimeInterval(minMs, maxMs)
        val gaps = ArrayList<PlaybackTimeInterval>()
        var cursor = minMs
        for (r in merged) {
            if (r.startMs > cursor + UNLOADED_GAP_TOLERANCE_MS) {
                gaps.add(PlaybackTimeInterval(cursor, r.startMs))
            }
            cursor = maxOf(cursor, r.endMs)
        }
        if (cursor < maxMs - UNLOADED_GAP_TOLERANCE_MS) {
            gaps.add(PlaybackTimeInterval(cursor, maxMs))
        }
        return gaps.lastOrNull()
    }

    fun computeSingleChannelScannedRange(
        videos: List<VideoModel>,
        rawCount: Int,
        dayStartMs: Long,
        dayEndMs: Long,
        fromMs: Long,
        toMs: Long,
        batchCount: Int
    ): PlaybackTimeInterval {
        var oldestMs = toMs
        for (v in videos) {
            if (v.epochMillis in dayStartMs..dayEndMs && v.epochMillis < oldestMs) {
                oldestMs = v.epochMillis
            }
        }
        val hitPageCap = rawCount > 0 && (
            rawCount >= batchCount ||
                (rawCount >= 50 && rawCount % 50 == 0 && oldestMs > fromMs + 5 * 60_000L)
            )
        val scannedStartMs = if (hitPageCap) {
            maxOf(fromMs, minOf(oldestMs, (toMs - 60_000L).coerceAtLeast(fromMs)))
        } else {
            fromMs
        }
        return PlaybackTimeInterval(
            startMs = scannedStartMs,
            endMs = maxOf(scannedStartMs + 1000L, toMs)
        )
    }

    fun buildNormalizedChannelClips(
        videos: List<VideoModel>,
        channel: String,
        dayStartMs: Long,
        dayEndMs: Long,
        nowMs: Long
    ): List<PlaybackClipInterval> {
        val validSorted = videos
            .asSequence()
            .filter { it.epochMillis in dayStartMs..dayEndMs }
            .distinctBy { it.videoLink.ifEmpty { it.time } }
            .sortedBy { it.epochMillis }
            .toList()

        if (validSorted.isEmpty()) return emptyList()

        val clips = ArrayList<PlaybackClipInterval>(validSorted.size)
        for (i in validSorted.indices) {
            val raw = validSorted[i]
            val v = if (raw.streamChannel == channel) raw else raw.copy(streamChannel = channel)
            val start = v.epochMillis
            val explicitMs = v.duration?.takeIf { it > 0.5 && it < 7200.0 }?.times(1000.0)?.toLong()
            val inferredDur = when {
                explicitMs != null -> explicitMs
                i + 1 < validSorted.size -> {
                    val gap = validSorted[i + 1].epochMillis - start
                    if (gap in 5_000L..180_000L) gap else DEFAULT_CLIP_DURATION_MS
                }
                i > 0 -> {
                    val prevGap = start - validSorted[i - 1].epochMillis
                    val base = if (prevGap in 5_000L..180_000L) prevGap else DEFAULT_CLIP_DURATION_MS
                    if (nowMs in start..(dayEndMs + 60_000L)) {
                        (nowMs - start).coerceIn(10_000L, base)
                    } else {
                        base
                    }
                }
                else -> DEFAULT_CLIP_DURATION_MS
            }
            val end = (start + inferredDur).coerceAtMost(dayEndMs)
            clips.add(
                PlaybackClipInterval(
                    video = v,
                    startMs = start,
                    endMs = maxOf(end, start + 1000L),
                    channel = channel
                )
            )
        }
        return clips
    }

    /**
     * Tải danh sách video VMS linh hoạt trong khoảng `[fromMs, toMs]`:
     * - Ưu tiên lấy luồng `main` trước (bỏ qua nếu `[fromMs, toMs]` đã nằm trong `existingState.mainScannedRanges`).
     * - Nếu `main` để trống khoảng >= 90s trong `mainRange`, tự động gọi luồng `sub` cho vùng còn thiếu.
     */
    suspend fun fetchFlexibleBatch(
        dayStartMs: Long,
        dayEndMs: Long,
        fromMs: Long,
        toMs: Long,
        batchCount: Int,
        existingState: PlaybackTimelineDayState?,
        nowMs: Long = System.currentTimeMillis(),
        fetchChannel: suspend (fromMs: Long, toMs: Long, channel: String, count: Int) -> SingleChannelFetchResult
    ): FlexibleBatchFetchResult {
        val mainVideos: List<VideoModel>
        val mainRange: PlaybackTimeInterval
        val mainScannedToRecord: PlaybackTimeInterval?
        val mainSucceeded: Boolean
        var mainError: Throwable? = null

        if (existingState != null && isIntervalCovered(existingState.mainScannedRanges, fromMs, toMs)) {
            mainVideos = emptyList()
            mainRange = PlaybackTimeInterval(fromMs, maxOf(fromMs + 1000L, toMs))
            mainScannedToRecord = null
            mainSucceeded = true
        } else {
            val mainRes = fetchChannel(fromMs, toMs, CHANNEL_MAIN, batchCount)
            if (!mainRes.isSuccess && mainRes.isNetworkError) {
                return FlexibleBatchFetchResult(
                    videos = emptyList(),
                    scannedRange = PlaybackTimeInterval(fromMs, fromMs),
                    mainScannedRange = null,
                    subScannedRange = null,
                    isSuccess = false,
                    error = mainRes.error
                )
            }
            if (mainRes.isSuccess) {
                mainVideos = mainRes.videos
                mainRange = computeSingleChannelScannedRange(
                    videos = mainVideos,
                    rawCount = mainRes.rawCount,
                    dayStartMs = dayStartMs,
                    dayEndMs = dayEndMs,
                    fromMs = fromMs,
                    toMs = toMs,
                    batchCount = batchCount
                )
                mainScannedToRecord = mainRange
                mainSucceeded = true
            } else {
                // Lỗi HTTP riêng trên luồng main (vd. 404 do chưa từng ghi luồng chính) -> fallback sang sub
                mainVideos = emptyList()
                mainRange = PlaybackTimeInterval(fromMs, maxOf(fromMs + 1000L, toMs))
                mainScannedToRecord = null
                mainSucceeded = false
                mainError = mainRes.error
            }
        }

        // Tính vùng đã có luồng main trong khoảng mainRange vừa quét
        val mainIntervals = ArrayList<PlaybackTimeInterval>()
        if (existingState != null && existingState.mainClips.isNotEmpty()) {
            for (c in existingState.mainClips) {
                if (c.endMs > mainRange.startMs && c.startMs < mainRange.endMs) {
                    mainIntervals.add(PlaybackTimeInterval(c.startMs, c.endMs))
                }
            }
        }
        if (mainVideos.isNotEmpty()) {
            val normalizedNewMain = buildNormalizedChannelClips(
                videos = mainVideos,
                channel = CHANNEL_MAIN,
                dayStartMs = dayStartMs,
                dayEndMs = dayEndMs,
                nowMs = nowMs
            )
            for (c in normalizedNewMain) {
                mainIntervals.add(PlaybackTimeInterval(c.startMs, c.endMs))
            }
        }
        val mainCovered = mergeTimeIntervals(mainIntervals, toleranceMs = MAIN_COVER_MERGE_TOLERANCE_MS)
        val uncoveredGaps = subtractIntervals(
            window = mainRange,
            covered = mainCovered,
            minGapMs = SUB_FALLBACK_MIN_GAP_MS
        )

        if (uncoveredGaps.isEmpty()) {
            return FlexibleBatchFetchResult(
                videos = mainVideos,
                scannedRange = mainRange,
                mainScannedRange = mainScannedToRecord,
                subScannedRange = null,
                isSuccess = true
            )
        }

        val subFromMs = uncoveredGaps.first().startMs
        val subToMs = uncoveredGaps.last().endMs

        if (existingState != null && isIntervalCovered(existingState.subScannedRanges, subFromMs, subToMs)) {
            return FlexibleBatchFetchResult(
                videos = mainVideos,
                scannedRange = mainRange,
                mainScannedRange = mainScannedToRecord,
                subScannedRange = null,
                isSuccess = mainSucceeded,
                error = if (mainSucceeded) null else mainError
            )
        }

        val subRes = fetchChannel(subFromMs, subToMs, CHANNEL_SUB, batchCount)
        if (!subRes.isSuccess) {
            if (!mainSucceeded) {
                return FlexibleBatchFetchResult(
                    videos = emptyList(),
                    scannedRange = PlaybackTimeInterval(fromMs, fromMs),
                    mainScannedRange = null,
                    subScannedRange = null,
                    isSuccess = false,
                    error = subRes.error ?: mainError
                )
            }
            if (subRes.isNetworkError && mainVideos.isEmpty() && existingState?.clips.isNullOrEmpty()) {
                return FlexibleBatchFetchResult(
                    videos = emptyList(),
                    scannedRange = PlaybackTimeInterval(fromMs, fromMs),
                    mainScannedRange = mainScannedToRecord,
                    subScannedRange = null,
                    isSuccess = false,
                    error = subRes.error
                )
            }
            return FlexibleBatchFetchResult(
                videos = mainVideos,
                scannedRange = mainRange,
                mainScannedRange = mainScannedToRecord,
                subScannedRange = null,
                isSuccess = true
            )
        }

        val subRange = computeSingleChannelScannedRange(
            videos = subRes.videos,
            rawCount = subRes.rawCount,
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            fromMs = subFromMs,
            toMs = subToMs,
            batchCount = batchCount
        )

        val combinedStartMs = if (subRange.startMs <= subFromMs) {
            mainRange.startMs
        } else {
            maxOf(mainRange.startMs, subRange.startMs)
        }

        return FlexibleBatchFetchResult(
            videos = mainVideos + subRes.videos,
            scannedRange = PlaybackTimeInterval(
                startMs = combinedStartMs,
                endMs = maxOf(combinedStartMs + 1000L, mainRange.endMs)
            ),
            mainScannedRange = mainScannedToRecord,
            subScannedRange = subRange,
            isSuccess = true
        )
    }

    /**
     * Gộp video mới vào trạng thái Timeline trong ngày:
     * - Ưu tiên toàn bộ đoạn thời gian có luồng `main`.
     * - Luồng `sub` chỉ lấp các khoảng thời gian chưa có `main` (chồng lấn < min(50% thời lượng, 25s)).
     */
    fun mergeVideosIntoDayState(
        existing: PlaybackTimelineDayState?,
        incoming: List<VideoModel>,
        dayStartMs: Long,
        dayEndMs: Long,
        nowMs: Long,
        dayBoundEndMs: Long = minOf(dayEndMs, nowMs),
        newScannedRange: PlaybackTimeInterval? = null,
        mainScannedRange: PlaybackTimeInterval? = null,
        subScannedRange: PlaybackTimeInterval? = null
    ): PlaybackTimelineDayState {
        val mainByKey = LinkedHashMap<String, VideoModel>()
        val subByKey = LinkedHashMap<String, VideoModel>()

        if (existing != null) {
            for (c in existing.mainClips) {
                val key = c.video.videoLink.ifEmpty { "${CHANNEL_MAIN}_${c.video.time}" }
                mainByKey[key] = c.video
            }
            for (c in existing.subClips) {
                val key = c.video.videoLink.ifEmpty { "${CHANNEL_SUB}_${c.video.time}" }
                subByKey[key] = c.video
            }
        }

        for (v in incoming) {
            val ch = inferClipChannel(v)
            val tagged = if (v.streamChannel == ch) v else v.copy(streamChannel = ch)
            val key = tagged.videoLink.ifEmpty { "${ch}_${tagged.time}" }
            if (ch == CHANNEL_SUB) {
                subByKey.putIfAbsent(key, tagged)
            } else {
                mainByKey.putIfAbsent(key, tagged)
            }
        }

        val normalizedMain = buildNormalizedChannelClips(
            videos = mainByKey.values.toList(),
            channel = CHANNEL_MAIN,
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            nowMs = nowMs
        )
        val normalizedSub = buildNormalizedChannelClips(
            videos = subByKey.values.toList(),
            channel = CHANNEL_SUB,
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            nowMs = nowMs
        )

        val mainCovered = mergeTimeIntervals(
            normalizedMain.map { PlaybackTimeInterval(it.startMs, it.endMs) },
            toleranceMs = MAIN_PRIORITY_MERGE_TOLERANCE_MS
        )
        val keptSub = normalizedSub.filter { sub ->
            val overlap = computeIntervalOverlapMs(sub.startMs, sub.endMs, mainCovered)
            overlap < minOf((sub.durationMs * 0.5).toLong(), SUB_MAX_OVERLAP_MS)
        }

        val combined = (normalizedMain + keptSub).sortedWith(
            compareBy<PlaybackClipInterval> { it.startMs }
                .thenBy { if (it.channel == CHANNEL_MAIN) 0 else 1 }
        ).toMutableList()

        for (i in 0 until combined.size - 1) {
            val curr = combined[i]
            val next = combined[i + 1]
            if (curr.endMs > next.startMs) {
                val trimmedEnd = maxOf(curr.startMs + 1000L, next.startMs)
                combined[i] = curr.copy(endMs = trimmedEnd)
            }
        }

        val segments = buildSegments(combined)
        val hourBuckets = buildHourBuckets(combined, dayStartMs)

        val nextScanned = ArrayList<PlaybackTimeInterval>(existing?.scannedRanges.orEmpty())
        if (newScannedRange != null && newScannedRange.endMs > newScannedRange.startMs) {
            nextScanned.add(newScannedRange)
        }
        val nextMainScanned = ArrayList<PlaybackTimeInterval>(existing?.mainScannedRanges.orEmpty())
        if (mainScannedRange != null && mainScannedRange.endMs > mainScannedRange.startMs) {
            nextMainScanned.add(mainScannedRange)
        }
        val nextSubScanned = ArrayList<PlaybackTimeInterval>(existing?.subScannedRanges.orEmpty())
        if (subScannedRange != null && subScannedRange.endMs > subScannedRange.startMs) {
            nextSubScanned.add(subScannedRange)
        }

        val mergedScanned = mergeTimeIntervals(nextScanned, toleranceMs = SCANNED_MERGE_TOLERANCE_MS)
        val mergedMainScanned = mergeTimeIntervals(nextMainScanned, toleranceMs = SCANNED_MERGE_TOLERANCE_MS)
        val mergedSubScanned = mergeTimeIntervals(nextSubScanned, toleranceMs = SCANNED_MERGE_TOLERANCE_MS)
        val hasOlder = findNextUnloadedGap(mergedScanned, dayStartMs, dayBoundEndMs) != null

        return PlaybackTimelineDayState(
            dateMs = dayStartMs,
            clips = combined,
            mainClips = normalizedMain,
            subClips = normalizedSub,
            segments = segments,
            hourBuckets = hourBuckets,
            scannedRanges = mergedScanned,
            mainScannedRanges = mergedMainScanned,
            subScannedRanges = mergedSubScanned,
            hasOlderClips = hasOlder,
            updatedAt = nowMs
        )
    }

    private fun buildSegments(clips: List<PlaybackClipInterval>): List<PlaybackTimelineSegment> {
        if (clips.isEmpty()) return emptyList()
        val segments = ArrayList<PlaybackTimelineSegment>()
        var segStart = clips[0].startMs
        var segEnd = clips[0].endMs
        for (i in 1 until clips.size) {
            val c = clips[i]
            if (c.startMs <= segEnd + SEGMENT_MERGE_GAP_MS) {
                if (c.endMs > segEnd) segEnd = c.endMs
            } else {
                segments.add(PlaybackTimelineSegment(segStart, segEnd))
                segStart = c.startMs
                segEnd = c.endMs
            }
        }
        segments.add(PlaybackTimelineSegment(segStart, segEnd))
        return segments
    }

    private fun buildHourBuckets(
        clips: List<PlaybackClipInterval>,
        dayStartMs: Long
    ): List<PlaybackHourBucket> {
        if (clips.isEmpty()) return emptyList()
        val cal = Calendar.getInstance()
        val hourGroups = LinkedHashMap<Int, MutableList<PlaybackClipInterval>>()
        for (clip in clips) {
            cal.timeInMillis = clip.startMs
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            hourGroups.getOrPut(hour) { ArrayList() }.add(clip)
        }
        return hourGroups.entries
            .sortedByDescending { it.key }
            .map { (hour, list) ->
                cal.timeInMillis = dayStartMs
                cal.set(Calendar.HOUR_OF_DAY, hour)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                PlaybackHourBucket(
                    hour = hour,
                    startMs = cal.timeInMillis,
                    clipCount = list.size,
                    firstClip = list.first(),
                    latestClip = list.last()
                )
            }
    }
}
