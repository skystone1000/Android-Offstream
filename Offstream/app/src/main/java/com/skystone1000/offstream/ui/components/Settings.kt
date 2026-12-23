package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii

/** A titled group of settings on one panel. */
@Composable
fun SettingsSection(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier) {
        Text(
            title, style = MaterialTheme.typography.titleSmall, color = OffstreamColors.TextMuted,
            modifier = Modifier.padding(top = 18.dp, bottom = 8.dp).semantics { heading() },
        )
        Column(Modifier.clip(Radii.panel).background(OffstreamColors.Surface), content = content)
    }
}

@Composable
fun SettingDivider() = HorizontalDivider(color = OffstreamColors.Divider)

/**
 * SettingRow: an icon, a title and a subtitle. With [checked] it is a switch; with [onClick] it opens something,
 * shown by an arrow unless [trailing] is given; with neither it only informs.
 */
@Composable
fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    checked: Boolean? = null,
    onCheckedChange: (Boolean) -> Unit = {},
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val action = when {
        checked != null -> Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
        onClick != null -> Modifier.clickable(enabled, role = Role.Button, onClick = onClick)
        else -> Modifier
    }
    Row(
        modifier
            .then(action)
            .alpha(if (enabled) 1f else 0.5f)
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(36.dp).clip(Radii.tile).background(OffstreamColors.SurfaceRaised), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = OffstreamColors.Accent, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = OffstreamColors.TextMuted, modifier = Modifier.padding(top = 2.dp))
        }
        when {
            trailing != null -> trailing()
            checked != null -> Switch(
                checked = checked, onCheckedChange = null, enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = OffstreamColors.Text, checkedTrackColor = OffstreamColors.Accent,
                    uncheckedThumbColor = OffstreamColors.Text, uncheckedTrackColor = Color(0xFF3B3A44), uncheckedBorderColor = Color.Transparent,
                ),
            )
            onClick != null -> Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
                tint = OffstreamColors.TextSubtle, modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** ChoiceRow: one option of a setting, under its [SettingRow]. */
@Composable
fun ChoiceRow(label: String, selected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, note: String? = null) {
    Row(
        modifier
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect)
            .alpha(if (enabled) 1f else 0.5f)
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(start = 64.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RadioButton(
            selected, onClick = null, enabled = enabled,
            colors = RadioButtonDefaults.colors(selectedColor = OffstreamColors.Accent, unselectedColor = OffstreamColors.TextSubtle),
        )
        Column {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = if (selected) OffstreamColors.Text else OffstreamColors.TextMuted)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = OffstreamColors.TextMuted)
        }
    }
}

@Preview
@Composable
private fun SettingsPreview() = OffstreamTheme {
    Surface(color = OffstreamColors.Background) {
        SettingsSection("Videos", Modifier.padding(16.dp)) {
            SettingRow(Icons.Rounded.PlayArrow, "Resume videos", "Start where you left off", checked = true)
            SettingDivider()
            ChoiceRow("Pause", false, {})
            ChoiceRow("Picture-in-picture", true, {})
        }
    }
}
