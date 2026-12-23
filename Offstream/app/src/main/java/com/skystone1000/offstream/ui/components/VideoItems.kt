package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.PreviewData
import com.skystone1000.offstream.data.model.Video
import com.skystone1000.offstream.data.model.folderName
import com.skystone1000.offstream.data.model.formatDuration
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii
import com.skystone1000.offstream.ui.theme.Spacing

/** A 16:9 video thumbnail with its length, and an accent line for how much was already watched. */
@Composable
fun VideoThumbnail(video: Video, modifier: Modifier = Modifier, watched: Float = 0f) {
    Box(modifier.aspectRatio(16f / 9f).clip(Radii.card)) {
        CoverArt(video.color, Modifier.fillMaxSize(), shape = RectangleShape, artworkUri = video.uri)
        if (video.durationMs > 0) {
            Text(
                video.durationMs.formatDuration(),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .background(Color.Black.copy(alpha = 0.7f), Radii.art)
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
        if (watched > 0f) {
            Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.3f))) {
                Box(Modifier.fillMaxWidth(watched.coerceIn(0f, 1f)).fillMaxHeight().background(OffstreamColors.Accent))
            }
        }
    }
}

/** VideoCard: a thumbnail over the title and folder, for shelves and grids. */
@Composable
fun VideoCard(video: Video, onClick: () -> Unit, modifier: Modifier = Modifier, watched: Float = 0f, onMore: (() -> Unit)? = null) {
    Column(modifier.clip(Radii.card).combinedClickable(onClick = onClick, onLongClick = onMore, onLongClickLabel = "More options", role = Role.Button).readAs(video.title, folderName(video.folder), if (video.durationMs > 0) video.durationMs.formatDuration() else "")) {
        VideoThumbnail(video, Modifier.fillMaxWidth(), watched)
        Text(video.title, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
        Text(
            folderName(video.folder), style = MaterialTheme.typography.bodySmall, color = OffstreamColors.TextMuted,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp, bottom = 4.dp),
        )
    }
}

/** VideoRow: a thumbnail beside the title and folder, for lists. */
@Composable
fun VideoRow(video: Video, onClick: () -> Unit, modifier: Modifier = Modifier, watched: Float = 0f, onMore: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick, role = Role.Button).padding(start = Spacing.screen, end = 4.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoThumbnail(video, Modifier.width(144.dp), watched)
        Column(Modifier.weight(1f)) {
            Text(video.title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                folderName(video.folder), style = MaterialTheme.typography.bodySmall, color = OffstreamColors.TextMuted,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
            )
        }
        if (onMore != null) OffstreamIconButton(Icons.Rounded.MoreHoriz, "More options for ${video.title}", onMore)
    }
}

@Preview
@Composable
private fun VideoItemsPreview() = OffstreamTheme {
    Surface(color = OffstreamColors.Background) {
        val videos = PreviewData.repository.videos
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            VideoCard(videos[0], {}, Modifier.width(200.dp), watched = 0.4f)
            VideoRow(videos[1], {}, onMore = {})
        }
    }
}
