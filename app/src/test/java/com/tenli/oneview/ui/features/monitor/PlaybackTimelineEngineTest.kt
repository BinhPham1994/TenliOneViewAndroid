package com.tenli.oneview.ui.features.monitor

import com.tenli.oneview.model.network.VideoModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PlaybackTimelineEngineTest {

    private val dayStartMs: Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 5, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private val dayEndMs: Long = dayStartMs + 24L * 60L * 60L * 1000L - 1L

    private fun atMinute(hour: Int, minute: Int, second: Int = 0): Long =
        dayStartMs + ((hour * 3600L + minute * 60L + second) * 1000L)

    private fun makeVideo(
        startMs: Long,
        channel: String,
        durationSec: Double = 60.0
    ): VideoModel {
        val chNum = if (channel == PlaybackTimelineEngine.CHANNEL_SUB) 1 else 0
        val offsetSec = (startMs - dayStartMs) / 1000L
        val hh = (offsetSec / 3600L).toInt()
        val mm = ((offsetSec % 3600L) / 60L).toInt()
        val ss = (offsetSec % 60L).toInt()
        val timeStr = String.format("2026-12-05-%02d-%02d-%02d", hh, mm, ss)
        return VideoModel(
            time = timeStr,
            videoLink = "https://vms.example.com/api/Video/1/$timeStr-12-$chNum.mp4",
            sourceType = "vms",
            duration = durationSec,
            epochMillis = startMs,
            streamChannel = channel
        )
    }

    @Test
    fun inferClipChannel_usesExplicitFieldOrFilenamePattern() {
        val explicitSub = VideoModel(
            videoLink = "https://vms.example.com/custom.mp4",
            streamChannel = PlaybackTimelineEngine.CHANNEL_SUB
        )
        assertEquals(PlaybackTimelineEngine.CHANNEL_SUB, PlaybackTimelineEngine.inferClipChannel(explicitSub))

        val fromNameSub = VideoModel(
            videoLink = "https://vms.example.com/api/Video/2026-12-05/2026-12-05-10-15-00-42-1.mp4",
            streamChannel = null
        )
        assertEquals(PlaybackTimelineEngine.CHANNEL_SUB, PlaybackTimelineEngine.inferClipChannel(fromNameSub))

        val fromNameMain = VideoModel(
            videoLink = "https://vms.example.com/api/Video/2026-12-05/2026-12-05-10-15-00-42-0.mp4",
            streamChannel = null
        )
        assertEquals(PlaybackTimelineEngine.CHANNEL_MAIN, PlaybackTimelineEngine.inferClipChannel(fromNameMain))

        val fallbackMain = VideoModel(videoLink = "https://vms.example.com/clip.mp4", streamChannel = null)
        assertEquals(PlaybackTimelineEngine.CHANNEL_MAIN, PlaybackTimelineEngine.inferClipChannel(fallbackMain))
    }

    @Test
    fun fetchFlexibleBatch_mainCoversWholeRange_skipsSubCall() = runBlocking {
        val fromMs = atMinute(8, 0)
        val toMs = atMinute(8, 5)
        val mainClips = (0 until 5).map { idx ->
            makeVideo(atMinute(8, idx), PlaybackTimelineEngine.CHANNEL_MAIN)
        }
        val calledChannels = mutableListOf<String>()

        val result = PlaybackTimelineEngine.fetchFlexibleBatch(
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            fromMs = fromMs,
            toMs = toMs,
            batchCount = 100,
            existingState = null,
            nowMs = atMinute(12, 0)
        ) { _, _, channel, _ ->
            calledChannels.add(channel)
            SingleChannelFetchResult(
                videos = mainClips,
                rawCount = mainClips.size,
                isSuccess = true,
                isNetworkError = false
            )
        }

        assertTrue(result.isSuccess)
        assertEquals(listOf(PlaybackTimelineEngine.CHANNEL_MAIN), calledChannels)
        assertEquals(5, result.videos.size)
        assertTrue(result.videos.all { it.streamChannel == PlaybackTimelineEngine.CHANNEL_MAIN })
        assertNull(result.subScannedRange)
    }

    @Test
    fun fetchFlexibleBatch_mainEmpty_automaticallyFallsBackToSub() = runBlocking {
        val fromMs = atMinute(8, 0)
        val toMs = atMinute(8, 5)
        val subClips = (0 until 5).map { idx ->
            makeVideo(atMinute(8, idx), PlaybackTimelineEngine.CHANNEL_SUB)
        }
        val calledChannels = mutableListOf<String>()

        val result = PlaybackTimelineEngine.fetchFlexibleBatch(
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            fromMs = fromMs,
            toMs = toMs,
            batchCount = 100,
            existingState = null,
            nowMs = atMinute(12, 0)
        ) { _, _, channel, _ ->
            calledChannels.add(channel)
            if (channel == PlaybackTimelineEngine.CHANNEL_MAIN) {
                SingleChannelFetchResult(emptyList(), 0, isSuccess = true, isNetworkError = false)
            } else {
                SingleChannelFetchResult(subClips, subClips.size, isSuccess = true, isNetworkError = false)
            }
        }

        assertTrue(result.isSuccess)
        assertEquals(listOf(PlaybackTimelineEngine.CHANNEL_MAIN, PlaybackTimelineEngine.CHANNEL_SUB), calledChannels)
        assertEquals(5, result.videos.size)
        assertTrue(result.videos.all { it.streamChannel == PlaybackTimelineEngine.CHANNEL_SUB })

        val state = PlaybackTimelineEngine.mergeVideosIntoDayState(
            existing = null,
            incoming = result.videos,
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            nowMs = atMinute(12, 0),
            dayBoundEndMs = toMs,
            newScannedRange = result.scannedRange,
            mainScannedRange = result.mainScannedRange,
            subScannedRange = result.subScannedRange
        )
        assertEquals(5, state.clips.size)
        assertTrue(state.clips.all { it.channel == PlaybackTimelineEngine.CHANNEL_SUB })
        assertTrue(state.mainClips.isEmpty())
        assertEquals(5, state.subClips.size)
    }

    @Test
    fun fetchFlexibleBatch_mainHasMidDayGap_subFillsOnlyGapAndDropsOverlaps() = runBlocking {
        val fromMs = atMinute(8, 0)
        val toMs = atMinute(8, 15)
        // Main có 08:00..08:05 và 08:10..08:15; trống 5 phút giữa (08:05..08:10)
        val mainClips = (0 until 5).map { makeVideo(atMinute(8, it), PlaybackTimelineEngine.CHANNEL_MAIN) } +
            (10 until 15).map { makeVideo(atMinute(8, it), PlaybackTimelineEngine.CHANNEL_MAIN) }
        // Sub có cả 15 phút (giả lập server trả dư 1 chút ở biên)
        val allSubClips = (0 until 15).map { makeVideo(atMinute(8, it), PlaybackTimelineEngine.CHANNEL_SUB) }

        var subRequestedRange: Pair<Long, Long>? = null
        val result = PlaybackTimelineEngine.fetchFlexibleBatch(
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            fromMs = fromMs,
            toMs = toMs,
            batchCount = 100,
            existingState = null,
            nowMs = atMinute(12, 0)
        ) { qFrom, qTo, channel, _ ->
            if (channel == PlaybackTimelineEngine.CHANNEL_MAIN) {
                SingleChannelFetchResult(mainClips, mainClips.size, isSuccess = true, isNetworkError = false)
            } else {
                subRequestedRange = qFrom to qTo
                val inRange = allSubClips.filter { it.epochMillis in (qFrom - 60_000L)..qTo }
                SingleChannelFetchResult(inRange, inRange.size, isSuccess = true, isNetworkError = false)
            }
        }

        assertTrue(result.isSuccess)
        assertNotNull(subRequestedRange)
        assertEquals(atMinute(8, 5), subRequestedRange!!.first)
        assertEquals(atMinute(8, 10), subRequestedRange!!.second)

        val state = PlaybackTimelineEngine.mergeVideosIntoDayState(
            existing = null,
            incoming = result.videos,
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            nowMs = atMinute(12, 0),
            dayBoundEndMs = toMs,
            newScannedRange = result.scannedRange,
            mainScannedRange = result.mainScannedRange,
            subScannedRange = result.subScannedRange
        )

        assertEquals(15, state.clips.size)
        for (minute in 0 until 15) {
            val expectedChannel = if (minute in 5 until 10) {
                PlaybackTimelineEngine.CHANNEL_SUB
            } else {
                PlaybackTimelineEngine.CHANNEL_MAIN
            }
            assertEquals("Minute $minute mismatch", expectedChannel, state.clips[minute].channel)
            assertEquals(atMinute(8, minute), state.clips[minute].startMs)
        }
    }

    @Test
    fun fetchFlexibleBatch_mainGapUnder90Seconds_doesNotCallSub() = runBlocking {
        val fromMs = atMinute(8, 0)
        val toMs = atMinute(8, 3, 10)
        val mainClips = listOf(
            makeVideo(atMinute(8, 0), PlaybackTimelineEngine.CHANNEL_MAIN, durationSec = 60.0),
            makeVideo(atMinute(8, 2, 10), PlaybackTimelineEngine.CHANNEL_MAIN, durationSec = 60.0)
        )
        val calledChannels = mutableListOf<String>()

        val result = PlaybackTimelineEngine.fetchFlexibleBatch(
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            fromMs = fromMs,
            toMs = toMs,
            batchCount = 100,
            existingState = null,
            nowMs = atMinute(12, 0)
        ) { _, _, channel, _ ->
            calledChannels.add(channel)
            SingleChannelFetchResult(mainClips, mainClips.size, isSuccess = true, isNetworkError = false)
        }

        assertTrue(result.isSuccess)
        assertEquals(listOf(PlaybackTimelineEngine.CHANNEL_MAIN), calledChannels)
    }

    @Test
    fun fetchFlexibleBatch_progressiveBackfill_skipsAlreadyScannedMain() = runBlocking {
        val fromMs = atMinute(0, 0)
        val toMs = atMinute(0, 10)
        val allSub = (0 until 10).map { makeVideo(atMinute(0, it), PlaybackTimelineEngine.CHANNEL_SUB) }
        val calls = mutableListOf<String>()

        // Lượt 1: batchCount = 5 -> main rỗng (quét hết [00:00..00:10]), sub chỉ trả 5 clip mới nhất [00:05..00:10]
        val batch1 = PlaybackTimelineEngine.fetchFlexibleBatch(
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            fromMs = fromMs,
            toMs = toMs,
            batchCount = 5,
            existingState = null,
            nowMs = atMinute(12, 0)
        ) { qFrom, qTo, channel, count ->
            calls.add(channel)
            if (channel == PlaybackTimelineEngine.CHANNEL_MAIN) {
                SingleChannelFetchResult(emptyList(), 0, isSuccess = true, isNetworkError = false)
            } else {
                val slice = allSub.filter { it.epochMillis in qFrom..qTo }.takeLast(count)
                SingleChannelFetchResult(slice, slice.size, isSuccess = true, isNetworkError = false)
            }
        }

        val state1 = PlaybackTimelineEngine.mergeVideosIntoDayState(
            existing = null,
            incoming = batch1.videos,
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            nowMs = atMinute(12, 0),
            dayBoundEndMs = toMs,
            newScannedRange = batch1.scannedRange,
            mainScannedRange = batch1.mainScannedRange,
            subScannedRange = batch1.subScannedRange
        )

        assertEquals(listOf(PlaybackTimelineEngine.CHANNEL_MAIN, PlaybackTimelineEngine.CHANNEL_SUB), calls)
        assertEquals(5, state1.clips.size)
        assertTrue(state1.hasOlderClips)

        val nextGap = PlaybackTimelineEngine.findNextUnloadedGap(state1.scannedRanges, fromMs, toMs)
        assertNotNull(nextGap)
        assertEquals(atMinute(0, 0), nextGap!!.startMs)
        assertEquals(atMinute(0, 5), nextGap.endMs)

        // Lượt 2: backfill khoảng [00:00..00:04:59] -> main đã quét xong nên KHÔNG gọi lại main, chỉ gọi sub!
        calls.clear()
        val batch2 = PlaybackTimelineEngine.fetchFlexibleBatch(
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            fromMs = nextGap.startMs,
            toMs = nextGap.endMs - 1000L,
            batchCount = 5,
            existingState = state1,
            nowMs = atMinute(12, 0)
        ) { qFrom, qTo, channel, _ ->
            calls.add(channel)
            val slice = allSub.filter { it.epochMillis in qFrom..qTo }
            // Trả 5 clip nhưng đã chạm đầu ngày (fromMs == 00:00), oldestMs == fromMs
            SingleChannelFetchResult(slice, slice.size, isSuccess = true, isNetworkError = false)
        }

        val state2 = PlaybackTimelineEngine.mergeVideosIntoDayState(
            existing = state1,
            incoming = batch2.videos,
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            nowMs = atMinute(12, 0),
            dayBoundEndMs = toMs,
            newScannedRange = PlaybackTimeInterval(batch2.scannedRange.startMs, maxOf(batch2.scannedRange.endMs, nextGap.endMs)),
            mainScannedRange = batch2.mainScannedRange,
            subScannedRange = batch2.subScannedRange
        )

        assertEquals(listOf(PlaybackTimelineEngine.CHANNEL_SUB), calls)
        assertEquals(10, state2.clips.size)
        assertFalse(state2.hasOlderClips)
    }

    @Test
    fun fetchFlexibleBatch_mainHttpError_fallsBackToSub() = runBlocking {
        val fromMs = atMinute(9, 0)
        val toMs = atMinute(9, 3)
        val subClips = listOf(makeVideo(atMinute(9, 0), PlaybackTimelineEngine.CHANNEL_SUB))

        val result = PlaybackTimelineEngine.fetchFlexibleBatch(
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            fromMs = fromMs,
            toMs = toMs,
            batchCount = 100,
            existingState = null,
            nowMs = atMinute(12, 0)
        ) { _, _, channel, _ ->
            if (channel == PlaybackTimelineEngine.CHANNEL_MAIN) {
                SingleChannelFetchResult(emptyList(), 0, isSuccess = false, isNetworkError = false, error = IllegalStateException("HTTP 404"))
            } else {
                SingleChannelFetchResult(subClips, subClips.size, isSuccess = true, isNetworkError = false)
            }
        }

        assertTrue(result.isSuccess)
        assertEquals(1, result.videos.size)
        assertEquals(PlaybackTimelineEngine.CHANNEL_SUB, result.videos.first().streamChannel)
    }

    @Test
    fun fetchFlexibleBatch_mainNetworkError_failsFastWithoutSubCall() = runBlocking {
        val calledChannels = mutableListOf<String>()
        val result = PlaybackTimelineEngine.fetchFlexibleBatch(
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            fromMs = atMinute(9, 0),
            toMs = atMinute(9, 5),
            batchCount = 100,
            existingState = null,
            nowMs = atMinute(12, 0)
        ) { _, _, channel, _ ->
            calledChannels.add(channel)
            SingleChannelFetchResult(emptyList(), 0, isSuccess = false, isNetworkError = true, error = RuntimeException("Timeout"))
        }

        assertFalse(result.isSuccess)
        assertEquals(listOf(PlaybackTimelineEngine.CHANNEL_MAIN), calledChannels)
    }

    @Test
    fun mergeVideosIntoDayState_subPartiallyOverlappingMain_respectsOverlapThresholdAndTrimsBoundary() {
        val mainClip = makeVideo(atMinute(8, 5, 0), PlaybackTimelineEngine.CHANNEL_MAIN, durationSec = 60.0)
        // Chồng 10s (< min(30s, 25s)) -> được giữ và cắt gọn endMs về 08:05:00
        val subKept = makeVideo(atMinute(8, 4, 10), PlaybackTimelineEngine.CHANNEL_SUB, durationSec = 60.0)
        // Chồng 55s (>= 25s) -> bị loại bỏ hoàn toàn
        val subDropped = makeVideo(atMinute(8, 5, 5), PlaybackTimelineEngine.CHANNEL_SUB, durationSec = 60.0)

        val state = PlaybackTimelineEngine.mergeVideosIntoDayState(
            existing = null,
            incoming = listOf(mainClip, subKept, subDropped),
            dayStartMs = dayStartMs,
            dayEndMs = dayEndMs,
            nowMs = atMinute(12, 0),
            dayBoundEndMs = atMinute(8, 6, 0)
        )

        assertEquals(2, state.clips.size)
        assertEquals(PlaybackTimelineEngine.CHANNEL_SUB, state.clips[0].channel)
        assertEquals(atMinute(8, 4, 10), state.clips[0].startMs)
        assertEquals(atMinute(8, 5, 0), state.clips[0].endMs)
        assertEquals(PlaybackTimelineEngine.CHANNEL_MAIN, state.clips[1].channel)
        assertEquals(atMinute(8, 5, 0), state.clips[1].startMs)
        assertEquals(atMinute(8, 6, 0), state.clips[1].endMs)
    }
}
