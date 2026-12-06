package c2cw.cdydownload

import java.util.UUID

enum class AlbumMode { IMAGES, VIDEO }

/** What an album task saves: images, the separate music track, or both. */
enum class VideoDownloadMode(val label: String) { MERGE("合并下载"), VIDEO_ONLY("仅下载视频"), AUDIO_ONLY("仅下载音乐") }

enum class AlbumContent(val label: String) { ALL("所选内容和配乐"), IMAGES("仅所选内容"), MUSIC("仅配乐") }

enum class TaskStatus(val label: String) {
    PAUSED("已暂停"), QUEUED("等待下载"), RESOLVING("正在解析"), DOWNLOADING("正在下载"), MERGING("正在合成"), CHECKING_FRAME_RATE("检查帧率"), INTERPOLATING("正在补帧"),
    SAVING("保存到相册"), COMPLETED("已完成"), FAILED("下载失败"), CANCELLED("已取消"), INTERRUPTED("下载中断");
    val pending get() = active || this == PAUSED
    val active get() = this in setOf(QUEUED, RESOLVING, DOWNLOADING, MERGING, CHECKING_FRAME_RATE, INTERPOLATING, SAVING)
}
data class DownloadTask(
    val id: String = UUID.randomUUID().toString(), val source: String, val key: String,
    val platform: Platform, val title: String = "正在获取视频信息",
    val status: TaskStatus = TaskStatus.QUEUED, val bytes: Long = 0, val total: Long = -1,
    val speed: Long = 0, val quality: String = "", val uri: String = "", val error: String = "",
    val created: Long = System.currentTimeMillis(), val albumMode: AlbumMode = AlbumMode.IMAGES,
    val outputUris: List<String> = emptyList(), val mimeType: String = "video/mp4", val resolution: String = "", val fps: Float = 0f, val selection: TrackSelection? = null, val videoMode: VideoDownloadMode = VideoDownloadMode.MERGE, val albumContent: AlbumContent = AlbumContent.ALL, val albumImageIndices: List<Int>? = null, val albumOutputs: Map<Int, AlbumOutput> = emptyMap(), val customFileName: String? = null,
    val interpolation: VideoInterpolation = VideoInterpolation.OFF, val interpolationResult: String = ""
) {
    val visibleInterpolationResult: String
        get() = if (interpolation != VideoInterpolation.OFF && status == TaskStatus.COMPLETED) interpolationResult else ""

    val progress: Float get() = if(total > 0) (bytes.toDouble()/total).toFloat().coerceIn(0f, 1f) else 0f
}

/** Only a newly published result, not history, progress or a metadata refresh. */
internal fun DownloadTask.justSavedAfter(previous: DownloadTask): Boolean =
    previous.id == id && previous.status == TaskStatus.SAVING &&
        status == TaskStatus.COMPLETED && uri.isNotBlank()
