package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.media.PlaylistFile
import com.skystone1000.offstream.playlistNameOf
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii

/** 26e Import playlists: the playlist files on the phone. [files] is null until they have been looked up. */
@Composable
fun ImportPlaylistsSheet(files: List<PlaylistFile>?, onPick: (PlaylistFile) -> Unit, onChooseOther: () -> Unit, onDismiss: () -> Unit) = OffstreamSheet(onDismiss) { close ->
    Text("Import playlists", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp).semantics { heading() })
    if (files != null) Text(
        if (files.isEmpty()) "No .m3u or .m3u8 files were found on this phone." else "Each file becomes a playlist in Offstream.",
        style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
    )
    files.orEmpty().forEach { file -> FileRow(playlistNameOf(file.name), file.folder.orEmpty().trimEnd('/').ifEmpty { "Phone storage" }) { close { onPick(file) } } }
    SheetAction(Icons.Rounded.Add, "Choose another file…", { close(onChooseOther) }, color = OffstreamColors.Accent)
}

@Composable
private fun FileRow(name: String, folder: String, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
) {
    Box(Modifier.size(36.dp).clip(Radii.tile).background(OffstreamColors.SurfaceRaised), contentAlignment = Alignment.Center) {
        Icon(Icons.AutoMirrored.Outlined.InsertDriveFile, contentDescription = null, tint = OffstreamColors.Accent, modifier = Modifier.size(20.dp))
    }
    Column(Modifier.weight(1f)) {
        Text(name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(folder, style = MaterialTheme.typography.bodySmall, color = OffstreamColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
    }
}

@Preview
@Composable
private fun ImportPlaylistsPreview() = OffstreamTheme { FileRow("Road trip", "Music/Playlists") {} }
