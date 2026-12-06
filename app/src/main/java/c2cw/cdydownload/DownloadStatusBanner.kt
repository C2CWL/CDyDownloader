package c2cw.cdydownload

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable internal fun DownloadStatusBanner(current: Pair<Long, DownloadNotice>, modifier: Modifier, dismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val swipe = rememberHeadsUpSwipe(current.first.toString(), dismiss)
    Surface(
        modifier = modifier.padding(horizontal = 16.dp).widthIn(max = 400.dp).fillMaxWidth()
            .height(48.dp).then(swipe).testTag("downloadStatusBanner")
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.48f))
    ) {
        Row(Modifier.fillMaxSize().padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(current.second.icon, tint = colors.primary)
            Spacer(Modifier.width(10.dp))
            Text(current.second.label, Modifier.weight(1f), color = colors.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
            IconButton(onClick = dismiss, modifier = Modifier.testTag("dismissDownloadStatus")) {
                Glyph("close", "关闭下载提示", tint = colors.onSurfaceVariant)
            }
        }
    }
}
