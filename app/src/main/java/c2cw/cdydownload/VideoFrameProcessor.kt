package c2cw.cdydownload

import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSession
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

internal enum class InterpolationOutcome { NATIVE, CREATED, HDR_UNSUPPORTED, FAILED }

internal object VideoFrameProcessor {
    // Downloads can run in parallel; only one background interpolation should use the encoder.
    private val encoder = Semaphore(1)

    private data class Probe(val fps: Float, val duration: Double, val width: Int, val height: Int,
        val bitrate: Long, val hdr: Boolean, val audioTracks: Int)

    private fun probe(file: File): Probe {
        val session = FFprobeKit.executeWithArguments(arrayOf("-v", "error", "-show_streams", "-show_format",
            "-of", "json", file.absolutePath))
        check(ReturnCode.isSuccess(session.returnCode))
        val data = JSONObject(session.output)
        val streams = data.getJSONArray("streams")
        val tracks = (0 until streams.length()).map(streams::getJSONObject)
        val video = tracks.first { it.optString("codec_type") == "video" && it.optJSONObject("disposition")?.optInt("attached_pic") != 1 }
        val fps = frameRate(video.optString("avg_frame_rate")).takeIf { it > 0 }
            ?: frameRate(video.optString("r_frame_rate"))
        val duration = video.optDouble("duration").takeIf { it.isFinite() && it > 0 }
            ?: data.optJSONObject("format")?.optDouble("duration") ?: 0.0
        val transfer = video.optString("color_transfer")
        val depth = video.optInt("bits_per_raw_sample")
        val highDepth = depth > 8 || Regex("(?:p|p0|p2)(?:10|12|14|16)(?:le|be)?$").containsMatchIn(video.optString("pix_fmt"))
        val hdr = transfer == "smpte2084" || transfer == "arib-std-b67" || highDepth
        val rotation = video.optJSONArray("side_data_list")?.let { side ->
            (0 until side.length()).mapNotNull { side.optJSONObject(it) }
                .firstOrNull { it.has("rotation") }?.optInt("rotation")
        } ?: video.optJSONObject("tags")?.optInt("rotate") ?: 0
        val swapsAxes = abs(rotation % 180) == 90
        val width = video.optInt(if(swapsAxes) "height" else "width")
        val height = video.optInt(if(swapsAxes) "width" else "height")
        return Probe(fps, duration, width, height, video.optLong("bit_rate"), hdr,
            tracks.count { it.optString("codec_type") == "audio" })
    }

    suspend fun create(input: File, output: File, mode: VideoInterpolation,
        onEncodingStarted: suspend () -> Unit = {}): InterpolationOutcome = withContext(Dispatchers.IO) {
        try {
            val source = probe(input)
            ensureActive()
            if(mode.reachedBy(source.fps)) return@withContext InterpolationOutcome.NATIVE
            if(source.hdr) return@withContext InterpolationOutcome.HDR_UNSUPPORTED
            check(source.fps > 0 && source.width > 0 && source.height > 0 && source.duration > 0)
            encoder.withPermit {
                val bitrate = maxOf(source.bitrate, (source.width.toLong() * source.height * mode.fps * 0.08).toLong())
                    .coerceIn(1_500_000L, 80_000_000L)
                val complete = CompletableDeferred<FFmpegSession>()
                ensureActive()
                onEncodingStarted()
                val session = FFmpegKit.executeWithArgumentsAsync(
                    interpolationArguments(input, output, mode, source.duration, bitrate)
                ) { complete.complete(it) }
                try {
                    val finished = complete.await()
                    check(ReturnCode.isSuccess(finished.returnCode) && output.length() > 0)
                    currentCoroutineContext().ensureActive()
                    val result = probe(output)
                    check(abs(result.fps - mode.fps) < 0.5f && abs(result.duration - source.duration) < 0.15 &&
                        result.width == source.width && result.height == source.height && result.audioTracks == source.audioTracks)
                    InterpolationOutcome.CREATED
                } finally {
                    if(!complete.isCompleted) {
                        FFmpegKit.cancel(session.sessionId)
                        withContext(NonCancellable) { complete.await() }
                    }
                }
            }
        } catch(e: CancellationException) { throw e }
        catch(_: Exception) {
            currentCoroutineContext().ensureActive()
            output.delete()
            InterpolationOutcome.FAILED
        } catch(_: LinkageError) {
            currentCoroutineContext().ensureActive()
            output.delete()
            InterpolationOutcome.FAILED
        }
    }
}
