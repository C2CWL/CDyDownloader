package c2cw.cdydownload

import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.FFmpegSession
import com.arthenica.ffmpegkit.FFprobeKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File

/** Extract the audio track embedded in a video into an m4a file. */
internal object AudioExtractor {
    internal fun arguments(video: File, output: File, codec: String? = null): Array<String> {
        val copy = codec?.equals("aac", ignoreCase = true) == true
        return if(copy) arrayOf(
            "-nostdin", "-y", "-v", "error", "-i", video.absolutePath,
            "-map", "0:a:0", "-vn", "-c:a", "copy", "-f", "mp4", output.absolutePath
        ) else arrayOf(
            "-nostdin", "-y", "-v", "error", "-i", video.absolutePath,
            "-map", "0:a:0", "-vn", "-c:a", "aac", "-b:a", "192k", "-f", "mp4", output.absolutePath
        )
    }

    suspend fun extract(video: File, output: File) = withContext(Dispatchers.IO) {
        val probe = FFprobeKit.executeWithArguments(arrayOf("-v", "error", "-show_streams", "-of", "json", video.absolutePath))
        check(ReturnCode.isSuccess(probe.returnCode)) { "无法读取视频音轨信息" }
        val streams = JSONObject(probe.output).optJSONArray("streams") ?: error("无法读取视频音轨信息")
        val audio = (0 until streams.length()).map { streams.getJSONObject(it) }
            .firstOrNull { it.optString("codec_type") == "audio" }
            ?: error("该视频没有音轨，无法提取音乐")
        output.delete()
        val complete = CompletableDeferred<FFmpegSession>()
        val session = FFmpegKit.executeWithArgumentsAsync(arguments(video, output, audio.optString("codec_name"))) { complete.complete(it) }
        try {
            val finished = complete.await()
            check(ReturnCode.isSuccess(finished.returnCode) && output.length() > 0) { "音频提取失败，请重试" }
            currentCoroutineContext().ensureActive()
            val verified = FFprobeKit.executeWithArguments(arrayOf("-v", "error", "-show_streams", "-of", "json", output.absolutePath))
            check(ReturnCode.isSuccess(verified.returnCode)) { "无法校验提取后的音频" }
            val result = JSONObject(verified.output).optJSONArray("streams") ?: error("无法校验提取后的音频")
            check((0 until result.length()).any { result.getJSONObject(it).optString("codec_type") == "audio" }) { "提取结果没有音轨" }
        } finally {
            if(!complete.isCompleted) {
                FFmpegKit.cancel(session.sessionId)
                // Do not let task cleanup delete the input while native code still owns it.
                withContext(NonCancellable) { complete.await() }
            }
        }
    }
}
