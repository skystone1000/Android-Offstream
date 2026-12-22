package com.example.musify.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii

enum class ChipStyle { Filled, Outlined }

/**
 * FilterChip: accent when selected; otherwise a raised fill (Home) or an outline (Search, Library).
 * It is drawn 32 dp high and takes 48, all of which can be touched.
 */
@Composable
fun MusifyFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ChipStyle = ChipStyle.Filled,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 32.dp)
            .semantics {
                this.selected = selected
                role = Role.Tab
            },
        shape = Radii.pill,
        color = when {
            selected -> MusifyColors.Accent
            style == ChipStyle.Filled -> MusifyColors.SurfaceRaised
            else -> MusifyColors.Background.copy(alpha = 0f)
        },
        contentColor = if (selected) MusifyColors.OnAccent else MusifyColors.Text,
        border = if (!selected && style == ChipStyle.Outlined) BorderStroke(1.dp, MusifyColors.Outline) else null,
    ) {
        Row(Modifier.padding(PaddingValues(horizontal = 14.dp, vertical = 4.dp)), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** A scrollable row of single-select chips. */
@Composable
fun <T> FilterChipRow(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    style: ChipStyle = ChipStyle.Filled,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    label: (T) -> String = { it.toString() },
) {
    Row(
        modifier
            .horizontalScroll(rememberScrollState())
            .padding(contentPadding)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { option ->
            MusifyFilterChip(label(option), option == selected, { onSelect(option) }, style = style)
        }
    }
}

@Preview
@Composable
private fun ChipsPreview() = MusifyTheme {
    Surface(color = MusifyColors.Background) {
        FilterChipRow(listOf("All", "Music", "Podcasts"), "All", {}, Modifier.padding(16.dp))
    }
}
