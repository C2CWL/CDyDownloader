package c2cw.cdydownload

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFeedbackTest {
    @Test fun bannersReflectTransferAndPersistedSaveNotQueueOrAlbumProgress() {
        val task = DownloadTask(source = "test", key = "test", platform = Platform.DOUYIN,
            status = TaskStatus.RESOLVING)
        val running = task.copy(status = TaskStatus.DOWNLOADING)
        val saving = task.copy(status = TaskStatus.SAVING)
        val saved = task.copy(status = TaskStatus.COMPLETED, uri = "content://test/video")
        assertEquals(DownloadNotice.STARTED, running.noticeAfter(task))
        assertEquals(DownloadNotice.SAVED, saved.noticeAfter(saving))
        assertNull(task.noticeAfter(task.copy(status = TaskStatus.QUEUED)))
        assertNull(running.noticeAfter(saving)) // Moving on to the next photo in an album.
        assertNull(running.copy(bytes = 123).noticeAfter(running))
        assertNull(saved.copy(uri = "").noticeAfter(saving))
        assertNull(saved.copy(resolution = "1080p").noticeAfter(saved))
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
