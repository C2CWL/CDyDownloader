package c2cw.cdydownload

/** Accepted into the queue, not necessarily transferring yet. */
internal fun downloadQueuedNotice(paused: Boolean): String =
    if(paused) "已加入下载队列，当前已暂停" else "已加入下载队列"

internal fun interpolationPreferenceNotice(mode: VideoInterpolation, isDefault: Boolean): String =
    if(mode == VideoInterpolation.OFF) {
        if(isDefault) "解析结果不显示补帧选项，新任务保留原生帧率。已加入队列的任务不受影响。" else "保留原生帧率，不转换。"
    } else {
        val cost = if(mode == VideoInterpolation.FPS120) "120 FPS 更慢，也更耗电。" else ""
        val scope = if(isDefault) "仅对新任务生效。" else ""
        "${scope}自动画质优先选原生高帧率；手动选择不变。需要时在本机补帧并另存，保留原片。$cost"
    }


internal fun showWorkFrameRateControl(defaultMode: VideoInterpolation, videoMode: VideoDownloadMode): Boolean =
    defaultMode != VideoInterpolation.OFF && videoMode != VideoDownloadMode.AUDIO_ONLY

internal fun effectiveFrameRateRequest(defaultMode: VideoInterpolation, request: VideoInterpolation,
    videoMode: VideoDownloadMode, isAlbum: Boolean = false): VideoInterpolation =
    if(!isAlbum && showWorkFrameRateControl(defaultMode, videoMode)) request else VideoInterpolation.OFF
