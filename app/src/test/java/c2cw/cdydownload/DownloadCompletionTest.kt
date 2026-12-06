package c2cw.cdydownload

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadCompletionTest {
    private val saving = DownloadTask(source = "fixture", key = "fixture", platform = Platform.DOUYIN, status = TaskStatus.SAVING)
    private val saved = saving.copy(status = TaskStatus.COMPLETED, uri = "content://test/albums/42")

    @Test fun aNewlyPublishedDownloadTriggersConfirmation() {
        assertTrue(saved.justSavedAfter(saving))
    }

    @Test fun metadataUpdatesOldHistoryAndOtherTasksDoNotTriggerConfirmation() {
        assertFalse(saved.copy(resolution = "1080p").justSavedAfter(saved))
        assertFalse(saved.justSavedAfter(saving.copy(status = TaskStatus.QUEUED)))
        assertFalse(saved.justSavedAfter(saving.copy(id = "different-download")))
    }

    @Test fun failedCancelledOrUnsavedResultsDoNotTriggerConfirmation() {
        assertFalse(saving.justSavedAfter(saving))
        assertFalse(saving.copy(status = TaskStatus.FAILED).justSavedAfter(saving))
        assertFalse(saving.copy(status = TaskStatus.CANCELLED).justSavedAfter(saving))
        assertFalse(saved.copy(uri = "").justSavedAfter(saving))
    }
}
