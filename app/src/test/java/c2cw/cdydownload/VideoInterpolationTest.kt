package c2cw.cdydownload

import org.junit.Assert.*
import org.junit.Test
import java.io.File

class VideoInterpolationTest {
    @Test fun offIsTheSafeDefaultAndFrameRateModesRoundTrip() {
        assertEquals(VideoInterpolation.OFF, VideoInterpolation.read(null))
        assertEquals(VideoInterpolation.OFF, VideoInterpolation.read("unknown"))
        VideoInterpolation.entries.forEach { assertEquals(it, VideoInterpolation.read(it.name)) }
    }

    @Test fun nativeNtscRatesMeetTheirCorrespondingTargetsButAreNotUpgradedByChangingMetadata() {
        assertFalse(VideoInterpolation.OFF.reachedBy(120f))
        assertFalse(VideoInterpolation.FPS60.reachedBy(30f))
        assertTrue(VideoInterpolation.FPS60.reachedBy(60000f / 1001))
        assertFalse(VideoInterpolation.FPS120.reachedBy(60f))
        assertTrue(VideoInterpolation.FPS120.reachedBy(120000f / 1001))
        assertFalse(VideoInterpolation.FPS120.reachedBy(Float.POSITIVE_INFINITY))
    }

    @Test fun ordersByResolutionThenFrameRateAndFindsTheBestNativeCandidate() {
        val low120 = TrackOption("720-120", "720P", width = 1280, height = 720, fps = 120f)
        val high30 = TrackOption("1080-30", "1080P", width = 1920, height = 1080, fps = 30f)
        val high60 = TrackOption("1080-60", "1080P", width = 1920, height = 1080, fps = 60f)
        val options = listOf(low120, high30, high60)
        val catalog = MediaSpecifications(options, emptyList(), TrackSelection(high30.id))
        assertEquals(listOf(high60, high30, low120), options.orderedVideoOptions())
        assertEquals(high60, catalog.bestNativeFor(VideoInterpolation.FPS60))
        assertEquals(low120, catalog.bestNativeFor(VideoInterpolation.FPS120))
        assertNull(catalog.bestNativeFor(VideoInterpolation.OFF))
        assertNull(catalog.copy(videos = listOf(high30)).bestNativeFor(VideoInterpolation.FPS60))
    }

    @Test fun derivativeUsesMotionInterpolationPreservesAudioAndHasADifferentOutputPath() {
        val input = File("/tmp/original with spaces.mp4")
        val output = File("/tmp/interpolated.mp4")
        for(mode in listOf(VideoInterpolation.FPS60, VideoInterpolation.FPS120)) {
            val args = interpolationArguments(input, output, mode, 2.0, 4_000_000)
            val filter = args[args.indexOf("-vf") + 1]
            assertTrue(filter.contains("minterpolate=fps=${mode.fps}:mi_mode=mci"))
            assertTrue(filter.contains("scd=fdiff"))
            assertTrue(filter.endsWith("trim=duration=2.0"))
            assertEquals("copy", args[args.indexOf("-c:a") + 1])
            assertEquals(input.absolutePath, args[args.indexOf("-i") + 1])
            assertEquals(output.absolutePath, args.last())
            assertNotEquals(input.absolutePath, args.last())
        }
    }
}
