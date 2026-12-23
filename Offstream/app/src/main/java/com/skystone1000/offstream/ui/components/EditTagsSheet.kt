package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii

/** The cover in the form: the one that the songs have, [picked] from the phone's pictures instead, or none. */
@Immutable
data class FormCover(val artworkUri: String?, val color: Color, val picked: ImageBitmap? = null)

/**
 * EditTagsSheet: changes the tags of a song, or of a whole album. It shows the [fields] it gets. [songs] is how many an album
 * has, or null for a single song. [hidden] is how many of those the settings hide.
 */
@Composable
fun EditTagsSheet(
    songs: Int?, hidden: Int, cover: FormCover, fields: Map<TagField, TextFieldState>, errors: Map<TagField, String>, canSave: Boolean,
    onChangeCover: () -> Unit, onRemoveCover: (() -> Unit)?, onSave: () -> Unit, onDismiss: () -> Unit,
) = OffstreamSheet(
    onDismiss,
    header = {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(if (songs == null) "Edit song" else "Edit album", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f).semantics { heading() })
            OffstreamButton("Save", onSave, size = ButtonSize.Small, enabled = canSave)
        }
    },
) {
    val gap = if (LocalDensity.current.fontScale > 1.3f) 8.dp else 0.dp // Large buttons would touch.
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            val shape = Modifier.size(96.dp)
            if (cover.picked != null) Image(cover.picked, contentDescription = null, shape.clip(Radii.tile), contentScale = ContentScale.Crop)
            else CoverArt(cover.color, shape, shape = Radii.tile, artworkUri = cover.artworkUri)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                OffstreamButton(if (cover.picked == null && onRemoveCover == null) "Add cover" else "Change cover", onChangeCover, variant = ButtonVariant.Outline, size = ButtonSize.Small)
                if (onRemoveCover != null) OffstreamButton("Remove cover", onRemoveCover, variant = ButtonVariant.Outline, size = ButtonSize.Small)
            }
        }
        val rows = fields.keys.fold(emptyList<List<TagField>>()) { rows, field ->
            // The two short ones of each form share a row: track number and year, or year and genre.
            val first = rows.lastOrNull()?.singleOrNull()
            if (first == TagField.TrackNumber || (first == TagField.Year)) rows.dropLast(1) + listOf(listOf(first, field)) else rows + listOf(listOf(field))
        }
        for (row in rows) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (field in row) LabeledField(
                field.label, fields.getValue(field), Modifier.weight(1f), errors[field],
                KeyboardOptions(
                    capitalization = if (field.isNumber) KeyboardCapitalization.None else KeyboardCapitalization.Words,
                    keyboardType = if (field.isNumber) KeyboardType.Number else KeyboardType.Text,
                    imeAction = if (field == fields.keys.last()) ImeAction.Done else ImeAction.Next,
                ),
            )
        }
        val also = when (hidden) {
            0 -> ""
            1 -> " One of them is hidden in Offstream."
            else -> " $hidden of them are hidden in Offstream."
        }
        val saved = "Saved in the file itself, so other apps see it too."
        Text(
            when (songs) {
                null -> saved
                1 -> "Changes the album’s song. $saved"
                else -> "Changes all $songs songs.$also $saved"
            },
            style = MaterialTheme.typography.bodySmall, color = OffstreamColors.TextMuted,
        )
    }
}

@Preview
@Composable
private fun EditTagsSheetPreview() = OffstreamTheme {
    val fields = TagField.entries.associateWith { TextFieldState(if (it.isNumber) "2021" else "Glass Highway") }
    EditTagsSheet(null, 0, FormCover(null, OffstreamColors.Ember), fields, emptyMap(), canSave = true, {}, {}, {}, {})
}
