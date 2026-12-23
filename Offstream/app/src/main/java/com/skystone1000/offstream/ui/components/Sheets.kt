package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.Track
import com.skystone1000.offstream.playback.SleepOption
import com.skystone1000.offstream.playback.sleepLabel
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Closes the sheet with its animation, then runs what the user picked. */
typealias CloseSheet = (then: () -> Unit) -> Unit

/** OffstreamSheet: a bottom sheet in the app's colors. [content] gets a function that closes it before acting. [header] stays when it scrolls. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OffstreamSheet(onDismiss: () -> Unit, header: @Composable () -> Unit = {}, content: @Composable ColumnScope.(CloseSheet) -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val close: CloseSheet = { then ->
        scope.launch { state.hide() }.invokeOnCompletion {
            onDismiss()
            then()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
        containerColor = OffstreamColors.Surface,
        contentColor = OffstreamColors.Text,
        dragHandle = { BottomSheetDefaults.DragHandle(Modifier.padding(horizontal = 8.dp), color = OffstreamColors.Outline) },
    ) {
        header()
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) { content(close) }
    }
}

/** What the sheet is about: art, title and a line under it. */
@Composable
fun SheetHeader(title: String, subtitle: String, color: Color, artworkUri: String?, wide: Boolean = false, circle: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CoverArt(
            color, if (wide) Modifier.width(80.dp).aspectRatio(16f / 9f) else Modifier.size(52.dp),
            shape = if (circle) CircleShape else Radii.art, artworkUri = artworkUri,
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
            Text(
                subtitle, style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
    HorizontalDivider(color = OffstreamColors.Divider)
}

/** SheetAction: one row of an options sheet. */
@Composable
fun SheetAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = OffstreamColors.Text, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = if (color == OffstreamColors.Text) OffstreamColors.TextMuted else color, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

/** What the options of a song, a video or a whole collection can do. An action that is null isn't shown. */
data class ItemActions(
    val onPlayNext: () -> Unit = {},
    val onAddToQueue: () -> Unit = {},
    val onPlayAudioOnly: (() -> Unit)? = null,
    val onToggleLike: (() -> Unit)? = null,
    val liked: Boolean = false,
    val onAddToPlaylist: (() -> Unit)? = null,
    val onRemoveFromPlaylist: (() -> Unit)? = null,
    val onGoToAlbum: (() -> Unit)? = null,
    val onGoToArtist: (() -> Unit)? = null,
    val onRename: (() -> Unit)? = null,
    val onDeletePlaylist: (() -> Unit)? = null,
    val onShare: (() -> Unit)? = null,
    val onDelete: (() -> Unit)? = null,
    val onEdit: (() -> Unit)? = null,
    /** Takes what [missing] counts out of a playlist. */
    val onRemoveMissing: (() -> Unit)? = null,
    val missing: Missing? = null,
    /** Saves a playlist as a file for other players. */
    val onExport: (() -> Unit)? = null,
)

@Composable
fun TrackOptionsSheet(track: Track, actions: ItemActions, onDismiss: () -> Unit) = OffstreamSheet(onDismiss) { close ->
    SheetHeader(track.title, track.artistNames, track.color, track.artworkUri, wide = track.isVideo)
    ItemActionRows(actions, close)
}

@Composable
fun CollectionOptionsSheet(
    title: String, subtitle: String, color: Color, artworkUri: String?, actions: ItemActions, onDismiss: () -> Unit, circle: Boolean = false,
) = OffstreamSheet(onDismiss) { close ->
    SheetHeader(title, subtitle, color, artworkUri, circle = circle)
    ItemActionRows(actions, close)
}

@Composable
private fun ItemActionRows(actions: ItemActions, close: CloseSheet) {
    SheetAction(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next", { close(actions.onPlayNext) })
    SheetAction(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue", { close(actions.onAddToQueue) })
    actions.onPlayAudioOnly?.let { SheetAction(Icons.Rounded.Headphones, "Play the sound only", { close(it) }) }
    actions.onToggleLike?.let {
        SheetAction(if (actions.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (actions.liked) "Remove from Liked" else "Like", { close(it) })
    }
    actions.onAddToPlaylist?.let { SheetAction(Icons.Rounded.Add, "Add to playlist", { close(it) }) }
    actions.onRemoveFromPlaylist?.let { SheetAction(Icons.Rounded.Close, "Remove from this playlist", { close(it) }) }
    actions.onGoToAlbum?.let { SheetAction(Icons.Rounded.Album, "Go to album", { close(it) }) }
    actions.onGoToArtist?.let { SheetAction(Icons.Rounded.PersonOutline, "Go to artist", { close(it) }) }
    actions.onEdit?.let { SheetAction(Icons.Rounded.Edit, "Edit", { close(it) }) }
    actions.onRename?.let { SheetAction(Icons.Rounded.Edit, "Rename", { close(it) }) }
    actions.onExport?.let { SheetAction(Icons.AutoMirrored.Outlined.InsertDriveFile, "Save as a file", { close(it) }) }
    actions.onRemoveMissing?.let { SheetAction(Icons.Rounded.Close, "Remove ${actions.missing?.name ?: "missing songs"}", { close(it) }) }
    actions.onDeletePlaylist?.let { SheetAction(Icons.Rounded.DeleteOutline, "Delete playlist", { close(it) }) }
    actions.onShare?.let { SheetAction(Icons.Rounded.IosShare, "Share", { close(it) }) }
    actions.onDelete?.let { SheetAction(Icons.Rounded.DeleteOutline, "Delete from phone", { close(it) }) }
}

/** Picks the playlist that [trackIds] go to. A playlist that has them all already is checked. */
@Composable
fun AddToPlaylistSheet(
    playlists: List<MediaCollection>, trackIds: List<String>, contents: (MediaCollection) -> String,
    onPick: (MediaCollection) -> Unit, onNew: () -> Unit, onDismiss: () -> Unit,
) = OffstreamSheet(onDismiss) { close ->
    Text("Add to playlist", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp).semantics { heading() })
    SheetAction(Icons.Rounded.Add, "New playlist", { close(onNew) }, color = OffstreamColors.Accent)
    playlists.forEach { p ->
        LibraryRow(
            p.title, contents(p), p.color, { close { onPick(p) } }, artworkUri = p.artworkUri,
            trailing = if (!p.trackIds.containsAll(trackIds)) null else {
                { Icon(Icons.Rounded.CheckCircle, "Already added", tint = OffstreamColors.Accent) }
            },
        )
    }
}

private val SleepChoices = listOf(
    SleepOption.Off to "Off", SleepOption.Minutes(15) to "15 min", SleepOption.Minutes(30) to "30 min",
    SleepOption.Minutes(45) to "45 min", SleepOption.Minutes(60) to "1 hour", SleepOption.EndOfTrack to "End of track",
)

private val Speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/** 1.0 → "1×", 1.25 → "1.25×". */
fun Float.speedLabel(): String = "%.2f".format(Locale.ROOT, this).trimEnd('0').trimEnd('.') + "×"

/** Everything behind Now Playing's more button. [onEqualizer] is null when the phone has no equalizer. */
@Composable
fun PlayerSheet(
    track: Track, sleep: SleepOption, sleepEndsAtMs: Long?, speed: Float,
    onSleep: (SleepOption) -> Unit, onSpeed: (Float) -> Unit, onEqualizer: (() -> Unit)?,
    actions: ItemActions, onDismiss: () -> Unit, nowMs: () -> Long = System::currentTimeMillis,
) = OffstreamSheet(onDismiss) { close ->
    SheetHeader(track.title, track.artistNames, track.color, track.artworkUri)
    val left by produceState(sleepLabel(sleepEndsAtMs, nowMs()), sleepEndsAtMs) {
        while (true) {
            value = sleepLabel(sleepEndsAtMs, nowMs())
            delay(5_000)
        }
    }
    ChoiceSection(Icons.Rounded.Schedule, "Sleep timer", left.orEmpty(), SleepChoices.map { it.second }, SleepChoices.indexOfFirst { it.first == sleep }) {
        onSleep(SleepChoices[it].first)
    }
    ChoiceSection(Icons.Rounded.Speed, "Playback speed", speed.speedLabel(), Speeds.map { it.speedLabel() }, Speeds.indexOf(speed)) { onSpeed(Speeds[it]) }
    if (onEqualizer != null) SheetAction(Icons.Rounded.Equalizer, "Equalizer", { close(onEqualizer) })
    actions.onPlayAudioOnly?.let { SheetAction(Icons.Rounded.Headphones, "Play the sound only", { close(it) }) }
    actions.onAddToPlaylist?.let { SheetAction(Icons.Rounded.Add, "Add to playlist", { close(it) }) }
    actions.onGoToAlbum?.let { SheetAction(Icons.Rounded.Album, "Go to album", { close(it) }) }
    actions.onGoToArtist?.let { SheetAction(Icons.Rounded.PersonOutline, "Go to artist", { close(it) }) }
    actions.onEdit?.let { SheetAction(Icons.Rounded.Edit, "Edit", { close(it) }) }
    actions.onShare?.let { SheetAction(Icons.Rounded.IosShare, "Share", { close(it) }) }
}

/** Speed on its own, for the video player. */
@Composable
fun SpeedSheet(speed: Float, onSpeed: (Float) -> Unit, onDismiss: () -> Unit) = OffstreamSheet(onDismiss) {
    ChoiceSection(Icons.Rounded.Speed, "Playback speed", speed.speedLabel(), Speeds.map { it.speedLabel() }, Speeds.indexOf(speed)) { onSpeed(Speeds[it]) }
}

/** An icon, a name and the current value, with the choices as chips under them. */
@Composable
private fun ChoiceSection(icon: ImageVector, title: String, value: String, choices: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(icon, contentDescription = null, tint = OffstreamColors.TextMuted, modifier = Modifier.size(22.dp))
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.titleSmall, color = OffstreamColors.Accent)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            choices.forEachIndexed { i, label -> OffstreamFilterChip(label, i == selected, { onPick(i) }) }
        }
    }
}

@Preview
@Composable
private fun SheetsPreview() = OffstreamTheme {
    Surface(color = OffstreamColors.Surface) {
        Column(Modifier.padding(top = 16.dp)) {
            SheetHeader("Neon Tides", "Halcyon Drive", OffstreamColors.Ember, null)
            SheetAction(Icons.Rounded.Add, "Add to playlist", {})
            ChoiceSection(Icons.Rounded.Speed, "Playback speed", "1×", Speeds.map { it.speedLabel() }, 2) {}
        }
    }
}
