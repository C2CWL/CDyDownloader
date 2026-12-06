package c2cw.cdydownload

import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DownloadFeedbackTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val vm get() = ViewModelProvider(rule.activity)[MainViewModel::class.java]

    @Test fun switchCanTurnOffTheDefaultJumpAndSurvivesActivityRecreation() {
        var original = true
        rule.runOnIdle {
            original = vm.openDownloadsOnQueue
            vm.changeOpenDownloadsOnQueue(true)
            vm.settings = true
        }
        try {
            rule.onNodeWithTag("openDownloadsOnQueue").assertIsOn().performClick().assertIsOff()
            rule.activityRule.scenario.recreate()
            rule.runOnIdle {
                assertFalse(vm.openDownloadsOnQueue)
                vm.settings = true
            }
            rule.onNodeWithTag("openDownloadsOnQueue").assertIsOff()
        } finally {
            rule.runOnIdle { vm.changeOpenDownloadsOnQueue(original) }
        }
    }

    @Test fun bothQueueModesKeepTheSamePreviewWhenReturningHome() {
        val calls = AtomicInteger()
        val ids = mutableListOf<String>()
        var originallyPaused = false
        val original = vm.openDownloadsOnQueue
        lateinit var model: MainViewModel
        rule.runOnIdle {
            model = MainViewModel(rule.activity.application) { link ->
                calls.incrementAndGet()
                VideoInfo(link, link.key, "Test album", "", referer = "", userAgent = "",
                    images = listOf("https://example.invalid/photo.jpg"))
            }
            check(model.store.tasks.value.none { it.status.active })
            originallyPaused = model.store.paused.value
            model.store.pauseAll()
            model.changeOpenDownloadsOnQueue(false)
            model.openInput("https://www.douyin.com/note/7689856421856364799")
            rule.activity.setContent { DownloaderTheme { DownloaderScreen(model, {}, {}) } }
        }
        try {
            rule.waitUntil(4000) { model.preview != null }
            rule.runOnIdle {
                model.changeCustomDownloadName("保留名称")
                assertTrue(model.submit())
                ids += model.revealTaskId!!
                assertEquals(TAB_HOME, model.tab)
                model.changeOpenDownloadsOnQueue(true)
                assertTrue(model.submit())
                ids += model.revealTaskId!!
                assertEquals(TAB_DOWNLOADS, model.tab)
            }
            rule.onNodeWithTag("downloadList").assertExists()
            rule.runOnIdle { model.tab = TAB_HOME }
            rule.onNodeWithTag("previewCard").assertExists()
            rule.runOnIdle {
                assertEquals(1, calls.get())
                assertEquals("保留名称", model.customDownloadName)
                assertEquals(setOf(0), model.selectedAlbumImages)
            }
        } finally {
            rule.runOnIdle {
                ids.forEach { id ->
                    model.store.update(id) { it.copy(status = TaskStatus.CANCELLED) }
                    model.store.remove(id)
                }
                model.changeOpenDownloadsOnQueue(original)
                if(!originallyPaused) model.store.resumeAll()
            }
        }
    }

    @Test fun transferAndCompletionUseTheSameDismissibleTopSpot() {
        lateinit var id: String
        rule.runOnIdle {
            id = vm.store.add(Links.detect("https://www.bilibili.com/video/BV1xx411c7mD")!!).id
            vm.store.update(id) { it.copy(status = TaskStatus.RESOLVING) }
            vm.store.update(id) { it.copy(status = TaskStatus.DOWNLOADING) }
        }
        try {
            rule.onNodeWithText("开始下载").assertExists()
            rule.onNodeWithTag("downloadStatusBanner").performTouchInput { swipeUp() }
            rule.onNodeWithTag("downloadStatusBanner").assertDoesNotExist()
            rule.runOnIdle {
                vm.store.update(id) { it.copy(status = TaskStatus.SAVING) }
                vm.store.update(id) { it.copy(status = TaskStatus.COMPLETED, uri = "content://test/video") }
            }
            rule.waitUntil(2500) {
                rule.onAllNodes(androidx.compose.ui.test.hasText("下载成功")).fetchSemanticsNodes().isNotEmpty()
            }
            rule.onNodeWithTag("dismissDownloadStatus").performClick()
            rule.onNodeWithTag("downloadStatusBanner").assertDoesNotExist()
        } finally {
            rule.runOnIdle {
                vm.store.update(id) { it.copy(status = TaskStatus.CANCELLED) }
                vm.store.remove(id)
            }
        }
    }

    @Test fun savedEventIsDeliveredOnceAndIsNotReplayedFromHistory() = runBlocking {
        val context = rule.activity
        val name = "feedback-test-" + System.nanoTime()
        try {
            val store = DownloadStore(context, name)
            val task = store.add(Links.detect("https://www.bilibili.com/video/BV1xx411c7mD")!!)
            store.update(task.id) { it.copy(status = TaskStatus.SAVING) }
            val received = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeout(2000) { store.downloadNotices.first() }
            }
            store.update(task.id) { it.copy(status = TaskStatus.COMPLETED, uri = "content://test/albums/1") }
            assertEquals(DownloadNotice.SAVED, received.await())
            val duplicate = async(start = CoroutineStart.UNDISPATCHED) {
                withTimeoutOrNull(200) { store.downloadNotices.first() }
            }
            store.update(task.id) { it.copy(resolution = "1080p") }
            assertNull(duplicate.await())
            assertNull(withTimeoutOrNull(200) { DownloadStore(context, name).downloadNotices.first() })
        } finally { context.deleteSharedPreferences(name) }
    }
}
