package c2cw.cdydownload

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class AudioExtractorTest {
    private val video = File("/tmp/source.mp4")
    private val output = File("/tmp/audio.m4a")

    @Test fun aacTrackIsCopiedWithoutReencoding() {
        val args = AudioExtractor.arguments(video, output, "AAC")
        assertEquals("copy", args[args.indexOf("-c:a") + 1])
        assertFalse(args.contains("aac"))
        assertEquals("mp4", args[args.lastIndex - 1])
        assertEquals(output.absolutePath, args.last())
    }

    @Test fun otherCodecsAreEncodedToAac() {
        val args = AudioExtractor.arguments(video, output, "opus")
        assertEquals("aac", args[args.indexOf("-c:a") + 1])
        assertTrue(args.contains("-b:a"))
        assertEquals("mp4", args[args.lastIndex - 1])
    }
}
