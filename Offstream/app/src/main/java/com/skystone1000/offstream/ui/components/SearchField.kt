package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii

/** The light search bar on the Search screen; opens the search input. */
@Composable
fun SearchLauncher(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "What do you want to play?",
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { role = Role.Button },
        shape = Radii.tile,
        color = OffstreamColors.Text,
        contentColor = Color(0xFF3B3A42),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = OffstreamColors.Surface)
            Text(placeholder, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/**
 * SearchField: the dark input with a clear button, on the Search results screen.
 * It is drawn 40 dp high and takes 48, for the clear button. It takes a [TextFieldState] because a plain value and callback drop letters when they arrive faster than a frame.
 */
@Composable
fun SearchField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String = "What do you want to play?",
    focusRequester: FocusRequester = FocusRequester(),
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Row(
        modifier
            .fillMaxWidth()
            .drawBehind {
                inset(horizontal = 0f, vertical = 4.dp.toPx()) { drawOutline(Radii.card.createOutline(size, layoutDirection, this), OffstreamColors.SurfaceInput) }
            }
            .padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).heightIn(min = 48.dp).padding(vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (state.text.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = OffstreamColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                state = state,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = OffstreamColors.Text),
                cursorBrush = SolidColor(OffstreamColors.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onKeyboardAction = { keyboard?.hide() },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .semantics { contentDescription = "Search" },
            )
        }
        if (state.text.isNotEmpty()) {
            OffstreamIconButton(Icons.Rounded.Close, "Clear search", { state.clearText() }, tint = OffstreamColors.Text, iconSize = 20.dp)
        }
    }
}

@Preview
@Composable
private fun SearchFieldPreview() = OffstreamTheme {
    Surface(color = OffstreamColors.Surface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SearchLauncher(onClick = {})
            SearchField(rememberTextFieldState("halcyon"))
        }
    }
}
