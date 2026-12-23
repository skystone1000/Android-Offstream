package com.skystone1000.offstream.ui.screens.video

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.skystone1000.offstream.media.SubtitleFile
import com.skystone1000.offstream.playback.trackKey
import com.skystone1000.offstream.ui.components.OffstreamIconButton
import com.skystone1000.offstream.ui.components.OffstreamSheet
import com.skystone1000.offstream.ui.components.SheetAction
import com.skystone1000.offstream.ui.theme.OffstreamColors

private class TrackChoice(val group: Tracks.Group, val index: Int, val label: String) {
    val selected get() = group.isTrackSelected(index)

    /** The uri is the id that [com.skystone1000.offstream.playback.toMediaItem] gives a file. */
    @OptIn(UnstableApi::class)
    fun isFrom(file: SubtitleFile) = trackKey(group.getTrackFormat(index).id) == file.uri
}

private fun Tracks.choices(type: Int): List<TrackChoice> = groups.filter { it.type == type }
    .flatMap { group -> (0 until group.length).filter { group.isTrackSupported(it) }.map { group to it } }
    .mapIndexed { i, (group, index) ->
        val format = group.getTrackFormat(index)
        TrackChoice(group, index, trackLabel(format.language, format.label, if (type == C.TRACK_TYPE_AUDIO) format.channelCount else -1, i + 1))
    }

/** Whether there is anything to choose from. */
fun Tracks.hasChoices(): Boolean = choices(C.TRACK_TYPE_AUDIO).size > 1 || choices(C.TRACK_TYPE_TEXT).isNotEmpty()

/** Picks the audio track and the subtitles of the video that is playing. [subtitles] is null for a video that can't keep files. */
@OptIn(UnstableApi::class)
@Composable
fun TracksSheet(player: Player, tracks: Tracks, subtitles: SubtitleActions?, onDismiss: () -> Unit) = OffstreamSheet(onDismiss) { close ->
    fun choose(choice: TrackChoice?, type: Int) = close {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(type)
            .setTrackTypeDisabled(type, choice == null)
            .apply { if (choice != null) setOverrideForType(TrackSelectionOverride(choice.group.mediaTrackGroup, choice.index)) }
            .build()
    }
    Text("Audio and subtitles", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp).semantics { heading() })
    val audio = tracks.choices(C.TRACK_TYPE_AUDIO)
    if (audio.isNotEmpty()) {
        GroupTitle("Audio")
        audio.forEach { TrackRow(Icons.AutoMirrored.Rounded.VolumeUp, it.label, it.selected, { choose(it, C.TRACK_TYPE_AUDIO) }) }
        HorizontalDivider(Modifier.padding(top = 6.dp), color = OffstreamColors.Divider)
    }
    GroupTitle("Subtitles")
    val text = tracks.choices(C.TRACK_TYPE_TEXT)
    val added = subtitles?.picked.orEmpty()
    TrackRow(Icons.Rounded.Close, "Off", !tracks.isEmpty && text.none { it.selected }, { choose(null, C.TRACK_TYPE_TEXT) })
    text.filterNot { choice -> added.any(choice::isFrom) }
        .forEach { TrackRow(Icons.Rounded.ClosedCaption, it.label, it.selected, { choose(it, C.TRACK_TYPE_TEXT) }) }
    if (subtitles == null) return@OffstreamSheet
    added.forEach { file ->
        // There are no tracks before the video has loaded. The file shows anyway, so that it can be removed.
        val choice = text.firstOrNull { it.isFrom(file) }
        TrackRow(
            Icons.Rounded.ClosedCaption, file.label, choice?.selected == true, { choose(choice, C.TRACK_TYPE_TEXT) }, enabled = choice != null,
            note = "Added by you",
            onRemove = { subtitles.remove(file.uri) },
        )
    }
    SheetAction(Icons.Rounded.Add, "Add a subtitle file…", { close(subtitles.add) })
}

@Composable
private fun GroupTitle(text: String) = Text(
    text, style = MaterialTheme.typography.titleSmall, color = OffstreamColors.TextMuted,
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp).semantics { heading() },
)

@Composable
private fun TrackRow(
    icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit, enabled: Boolean = true, note: String? = null, onRemove: (() -> Unit)? = null,
) = Row(Modifier.fillMaxWidth().padding(end = if (onRemove != null) 8.dp else 0.dp), verticalAlignment = Alignment.CenterVertically) {
    Row(
        Modifier.weight(1f).selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onClick).heightIn(min = 52.dp).padding(start = 20.dp, end = if (onRemove != null) 0.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(if (selected) Icons.Rounded.Check else icon, contentDescription = null, tint = OffstreamColors.TextMuted, modifier = Modifier.size(22.dp))
        Column(Modifier.weight(1f)) {
            val color = if (selected) OffstreamColors.Accent else if (enabled) OffstreamColors.Text else OffstreamColors.TextMuted
            Text(label, style = MaterialTheme.typography.bodyLarge, color = color, maxLines = if (note != null) 1 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
            if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted)
        }
    }
    if (onRemove != null) OffstreamIconButton(Icons.Rounded.Close, "Remove $label", onRemove, iconSize = 20.dp)
}
