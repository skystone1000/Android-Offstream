package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii

/** Banner: one line about something that limits the screen, and the button that fixes it. */
@Composable
fun Banner(text: String, actionLabel: String, onAction: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(Radii.panel).background(OffstreamColors.SurfaceRaised).padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        OffstreamTextButton(actionLabel, onAction)
    }
}

/** An accent text button, at least 48 dp tall. */
@Composable
fun OffstreamTextButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = OffstreamColors.Accent) {
    Box(
        modifier.heightIn(min = 48.dp).clip(Radii.pill).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = color)
    }
}

@Preview
@Composable
private fun BannerPreview() = OffstreamTheme {
    Surface(color = OffstreamColors.Background) { Banner("You've given access to some videos only.", "Manage", {}, Modifier.padding(16.dp)) }
}
