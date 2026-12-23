package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii

/** Asks for a playlist's name: a new one, or a new name for an old one. */
@Composable
fun PlaylistNameDialog(title: String, confirmLabel: String, initialName: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val name = rememberTextFieldState(initialName, TextRange(0, initialName.length))
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val confirm = { onDismiss(); onConfirm(name.text.toString()) }
    DialogCard(title, confirmLabel, ButtonVariant.Primary, confirm, onDismiss) {
        Text("Name", style = MaterialTheme.typography.bodySmall, color = OffstreamColors.TextMuted)
        BasicTextField(
            name,
            Modifier.padding(top = 6.dp).fillMaxWidth().focusRequester(focus).semantics { contentDescription = "Playlist name" },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = OffstreamColors.Text),
            cursorBrush = SolidColor(OffstreamColors.Accent),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            onKeyboardAction = { confirm() },
            decorator = { field ->
                Box(
                    Modifier.clip(Radii.tile).background(OffstreamColors.Surface).border(1.dp, OffstreamColors.Accent, Radii.tile).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { field() }
            },
        )
    }
}

/** Asks before something is deleted, and says what happens to the rest. With another [variant] and [cancelLabel], any question. */
@Composable
fun ConfirmDialog(
    title: String, text: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit,
    variant: ButtonVariant = ButtonVariant.Secondary, cancelLabel: String = "Cancel",
) {
    DialogCard(title, confirmLabel, variant, { onDismiss(); onConfirm() }, onDismiss, cancelLabel) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DialogCard(
    title: String, confirmLabel: String, variant: ButtonVariant, onConfirm: () -> Unit, onDismiss: () -> Unit, cancelLabel: String = "Cancel",
    content: @Composable () -> Unit,
) = Dialog(onDismissRequest = onDismiss) {
    Surface(shape = Radii.panel, color = OffstreamColors.SurfaceRaised, contentColor = OffstreamColors.Text) {
        Column(Modifier.padding(20.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 14.dp).semantics { heading() })
            content()
            Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                OffstreamTextButton(cancelLabel, onDismiss, Modifier.padding(end = 12.dp), color = OffstreamColors.TextMuted)
                OffstreamButton(confirmLabel, onConfirm, variant = variant)
            }
        }
    }
}

@Preview
@Composable
private fun NewPlaylistPreview() = OffstreamTheme { PlaylistNameDialog("New playlist", "Create", "Road", {}, {}) }

@Preview
@Composable
private fun DeletePlaylistPreview() = OffstreamTheme {
    ConfirmDialog("Delete “Road”?", "The playlist is deleted. Its songs and videos stay on your phone.", "Delete", {}, {})
}
