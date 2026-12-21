package com.example.musify.ui.screens.video

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.example.musify.ui.components.MusifySheet
import com.example.musify.ui.theme.MusifyColors
import kotlinx.coroutines.flow.map

private class TrackChoice(val group: Tracks.Group, val index: Int, val label: String) {
    val selected get() = group.isTrackSelected(index)
}

private fun Tracks.choices(type: Int): List<TrackChoice> = groups.filter { it.type == type }
    .flatMap { group -> (0 until group.length).filter { group.isTrackSupported(it) }.map { group to it } }
    .mapIndexed { i, (group, index) ->
        val format = group.getTrackFormat(index)
        TrackChoice(group, index, trackLabel(format.language, format.label, if (type == C.TRACK_TYPE_AUDIO) format.channelCount else -1, i + 1))
    }

/** Whether there is anything to choose from. */
fun Tracks.hasChoices(): Boolean = choices(C.TRACK_TYPE_AUDIO).size > 1 || choices(C.TRACK_TYPE_TEXT).isNotEmpty()

/** Picks the audio track and the subtitles of the video that is playing. */
@OptIn(UnstableApi::class)
@Composable
fun TracksSheet(player: Player, tracks: Tracks, onDismiss: () -> Unit) = MusifySheet(onDismiss) { close ->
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
        audio.forEach { TrackRow(it.label, it.selected, { choose(it, C.TRACK_TYPE_AUDIO) }) }
        HorizontalDivider(color = MusifyColors.Divider)
    }
    GroupTitle("Subtitles")
    val text = tracks.choices(C.TRACK_TYPE_TEXT)
    TrackRow("Off", text.none { it.selected }, { choose(null, C.TRACK_TYPE_TEXT) })
    text.forEach { TrackRow(it.label, it.selected, { choose(it, C.TRACK_TYPE_TEXT) }) }
}

@Composable
private fun GroupTitle(text: String) = Text(
    text, style = MaterialTheme.typography.titleSmall, color = MusifyColors.TextMuted,
    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp).semantics { heading() },
)

@Composable
private fun TrackRow(label: String, selected: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 20.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, style = MaterialTheme.typography.bodyLarge, color = if (selected) MusifyColors.Accent else MusifyColors.Text, modifier = Modifier.weight(1f))
    if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = MusifyColors.Accent)
}
