package c2cw.cdydownload

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFeedbackTest {
    @Test fun acceptedDownloadsDoNotPromiseImmediateTransfer() {
        assertEquals("已加入下载队列", downloadQueuedNotice(paused = false))
        assertEquals("已加入下载队列，当前已暂停", downloadQueuedNotice(paused = true))
    }

    @Test fun offExplainsNativeRateWithoutAdvertisingInterpolation() {
        assertFalse(interpolationPreferenceNotice(VideoInterpolation.OFF, false).contains("补帧"))
        assertTrue(interpolationPreferenceNotice(VideoInterpolation.OFF, true).contains("已加入队列"))
        assertTrue(interpolationPreferenceNotice(VideoInterpolation.FPS120, false).contains("更慢"))
    }

    @Test fun globalOffHidesControlAndOverridesStalePerVideoChoice() {
        val video = VideoDownloadMode.MERGE
        val audio = VideoDownloadMode.AUDIO_ONLY
        assertFalse(showWorkFrameRateControl(VideoInterpolation.OFF, video))
        assertTrue(showWorkFrameRateControl(VideoInterpolation.FPS60, video))
        assertFalse(showWorkFrameRateControl(VideoInterpolation.FPS60, audio))
        assertEquals(VideoInterpolation.OFF,
            effectiveFrameRateRequest(VideoInterpolation.OFF, VideoInterpolation.FPS120, video))
        assertEquals(VideoInterpolation.OFF,
            effectiveFrameRateRequest(VideoInterpolation.FPS60, VideoInterpolation.FPS120, video, isAlbum = true))
        assertEquals(VideoInterpolation.FPS120,
            effectiveFrameRateRequest(VideoInterpolation.FPS60, VideoInterpolation.FPS120, video))
    }

    @Test fun onlyCompletedEnabledTasksShowTheirOwnInterpolationResult() {
        val result = "另存 60 FPS 补帧版"
        val task = DownloadTask(source = "test", key = "test", platform = Platform.DOUYIN,
            status = TaskStatus.COMPLETED, interpolationResult = result)
        assertEquals("", task.visibleInterpolationResult)
        val enabled = task.copy(interpolation = VideoInterpolation.FPS60)
        assertEquals(result, enabled.visibleInterpolationResult)
        assertEquals("", enabled.copy(status = TaskStatus.CHECKING_FRAME_RATE).visibleInterpolationResult)
        assertTrue(TaskStatus.CHECKING_FRAME_RATE.active)
    }
}
