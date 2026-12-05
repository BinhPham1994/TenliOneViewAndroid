package com.tenli.oneview.ui.utils

import com.tenli.oneview.model.network.VideoModel
import com.tenli.oneview.ui.features.monitor.PlaybackClipInterval
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PlaybackVideoClipperTest {

    private val dayStartMs: Long = Calendar.getInstance().apply {
        set(2026, Calendar.DECEMBER, 5, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun at(hour: Int, minute: Int, second: Int = 0): Long =
        dayStartMs + ((hour * 3600L + minute * 60L + second) * 1000L)

    private fun makeClip(hour: Int, minute: Int, durationSec: Int = 60): PlaybackClipInterval {
        val start = at(hour, minute, 0)
        val end = start + durationSec * 1000L
        return PlaybackClipInterval(
            video = VideoModel(
                time = String.format("2026-12-05-%02d-%02d-00", hour, minute),
                videoLink = "https://vms.example.com/api/Video/1/$hour-$minute.mp4",
                epochMillis = start
            ),
            startMs = start,
            endMs = end
        )
    }

    @Test
    fun computeClipSegmentSpecs_singleClip_trimsStartAndEnd() {
        val clips = listOf(makeClip(10, 0), makeClip(10, 1))
        val specs = PlaybackVideoClipper.computeClipSegmentSpecs(
            clips = clips,
            startEpochMs = at(10, 0, 12),
            endEpochMs = at(10, 0, 38)
        )

        assertEquals(1, specs.size)
        assertEquals(12_000L, specs[0].startOffsetMs)
        assertEquals(38_000L, specs[0].endOffsetMs)
    }

    @Test
    fun computeClipSegmentSpecs_singleClipWithin250msTolerance_omitsUnnecessaryTrim() {
        val clips = listOf(makeClip(10, 0))
        val specs = PlaybackVideoClipper.computeClipSegmentSpecs(
            clips = clips,
            startEpochMs = at(10, 0, 0) + 150L,
            endEpochMs = at(10, 1, 0) - 100L
        )

        assertEquals(1, specs.size)
        assertNull(specs[0].startOffsetMs)
        assertNull(specs[0].endOffsetMs)
    }

    @Test
    fun computeClipSegmentSpecs_multipleClips_trimsOnlyFirstStartAndLastEnd() {
        val clips = listOf(makeClip(10, 0), makeClip(10, 1), makeClip(10, 2))
        val specs = PlaybackVideoClipper.computeClipSegmentSpecs(
            clips = clips,
            startEpochMs = at(10, 0, 40),
            endEpochMs = at(10, 2, 15)
        )

        assertEquals(3, specs.size)
        // Clip đầu chỉ cắt đầu, lấy hết phần cuối
        assertEquals(40_000L, specs[0].startOffsetMs)
        assertNull(specs[0].endOffsetMs)
        // Clip giữa giữ nguyên trọn vẹn
        assertNull(specs[1].startOffsetMs)
        assertNull(specs[1].endOffsetMs)
        // Clip cuối lấy từ đầu, chỉ cắt phần cuối
        assertNull(specs[2].startOffsetMs)
        assertEquals(15_000L, specs[2].endOffsetMs)
    }

    @Test
    fun computeClipSegmentSpecs_capsAtMaxClips() {
        val clips = (0 until 40).map { makeClip(10, it) }
        val specs = PlaybackVideoClipper.computeClipSegmentSpecs(
            clips = clips,
            startEpochMs = at(10, 0, 0),
            endEpochMs = at(10, 40, 0)
        )

        assertEquals(PlaybackVideoClipper.MAX_RECORD_CLIPS, specs.size)
    }

    @Test
    fun sanitizeFilenamePart_stripsVietnameseDiacriticsAndSpecialChars() {
        assertEquals("CT10C_DAI_THANH", PlaybackVideoClipper.sanitizeFilenamePart("CT10C ĐẠI THANH"))
        assertEquals("Cong_so_1_Tang_2", PlaybackVideoClipper.sanitizeFilenamePart("Cổng số 1 / Tầng 2!"))
        assertEquals("camera", PlaybackVideoClipper.sanitizeFilenamePart("   "))
        assertTrue(PlaybackVideoClipper.sanitizeFilenamePart("A".repeat(80)).length == 40)
    }

    @Test
    fun buildClipFileName_matchesExpectedFormat() {
        val name = PlaybackVideoClipper.buildClipFileName(
            cameraName = "CT10C ĐẠI THANH",
            startEpochMs = at(22, 10, 5),
            endEpochMs = at(22, 11, 20)
        )
        assertEquals("clip_CT10C_DAI_THANH_20261205_221005-221120.mp4", name)
    }

    @Test
    fun formatRecordingDuration_formatsMmSs() {
        assertEquals("00:00", PlaybackVideoClipper.formatRecordingDuration(0L))
        assertEquals("00:09", PlaybackVideoClipper.formatRecordingDuration(9_500L))
        assertEquals("02:05", PlaybackVideoClipper.formatRecordingDuration(125_000L))
        assertEquals("30:00", PlaybackVideoClipper.formatRecordingDuration(30L * 60L * 1000L))
    }
}
