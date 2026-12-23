package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii

/** LabeledField: one line of text with its name above it, and what is wrong with it below. */
@Composable
fun LabeledField(
    label: String, state: TextFieldState, modifier: Modifier = Modifier, error: String? = null, keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()
    val border = if (error != null) OffstreamColors.Error else if (isFocused) OffstreamColors.Accent else OffstreamColors.Outline
    Column(modifier) {
        // The field says it, so that TalkBack doesn't stop at both.
        Text(label, style = MaterialTheme.typography.bodySmall, color = OffstreamColors.TextMuted, modifier = Modifier.clearAndSetSemantics {})
        BasicTextField(
            state,
            Modifier.padding(top = 6.dp).fillMaxWidth().semantics {
                contentDescription = label
                if (error != null) error(error)
            },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = OffstreamColors.Text),
            cursorBrush = SolidColor(OffstreamColors.Accent),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = keyboardOptions,
            interactionSource = interaction,
            decorator = { field ->
                Box(
                    Modifier.clip(Radii.tile).background(OffstreamColors.Surface).border(1.dp, border, Radii.tile).heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { field() }
            },
        )
        if (error != null) {
            Row(Modifier.padding(top = 6.dp).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = OffstreamColors.Error, modifier = Modifier.size(16.dp))
                Text(error, style = MaterialTheme.typography.bodySmall, color = OffstreamColors.Error)
            }
        }
    }
}

@Preview
@Composable
private fun LabeledFieldPreview() = OffstreamTheme {
    Column(Modifier.background(OffstreamColors.Surface).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LabeledField("Artist", TextFieldState("Halcyon Drive"))
        LabeledField("Year", TextFieldState("21"), error = "Use 1000 to 2999")
    }
}
