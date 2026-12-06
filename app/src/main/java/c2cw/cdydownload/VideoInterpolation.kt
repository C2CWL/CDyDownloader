package c2cw.cdydownload

import java.io.File

enum class VideoInterpolation(val fps: Int, val label: String) {
    OFF(0, "关"), FPS60(60, "补到 60 FPS"), FPS120(120, "补到 120 FPS");

    internal fun reachedBy(sourceFps: Float) = fps > 0 && sourceFps.isFinite() && sourceFps >= fps * 0.995f

    companion object {
        internal fun read(value: String?) = entries.firstOrNull { it.name == value } ?: OFF
    }
}

internal fun interpolationArguments(input: File, output: File, mode: VideoInterpolation,
    duration: Double, bitrate: Long, encoder: String = "h264_mediacodec"): Array<String> {
    require(mode != VideoInterpolation.OFF && duration.isFinite() && duration > 0 && bitrate > 0)
    // Motion interpolation needs future frames. Extend the final still moment inside the filter,
    // then clip the extra padding so the video keeps its original timeline and audio sync.
    val filter = "format=yuv420p,tpad=stop_mode=clone:stop_duration=0.5," +
        "minterpolate=fps=${mode.fps}:mi_mode=mci:mc_mode=aobmc:me_mode=bidir:scd=fdiff,trim=duration=$duration"
    return arrayOf("-nostdin", "-y", "-v", "error", "-filter_threads", "2", "-i", input.absolutePath,
        "-map", "0:v:0", "-map", "0:a?", "-vf", filter, "-c:v", encoder,
        "-b:v", bitrate.toString(), "-fps_mode", "passthrough",
        "-c:a", "copy", "-strict", "experimental", "-movflags", "+faststart", "-f", "mp4", output.absolutePath)
}
