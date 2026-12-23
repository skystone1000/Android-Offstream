package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.model.MediaCollection
import com.skystone1000.offstream.data.model.counted
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme

/** How many songs and videos of a playlist aren't on the phone ([count], of which [videos] are videos), in words. */
data class Missing(val count: Int, val videos: Int) {
    private val noun = when (videos) { 0 -> "song"; count -> "video"; else -> "file" }
    val line get() = "${count.counted(noun)} ${if (count == 1) "isn’t" else "aren’t"} on this phone"
    val name get() = count.counted("missing $noun")
}

/** Null when everything is there. */
val MediaCollection.missingSongs: Missing? get() = Missing(missing, missingVideos).takeIf { missing > 0 }

/** The line on a playlist's page that says why it is shorter than it was. */
@Composable
fun MissingSongs(missing: Missing, modifier: Modifier = Modifier) = Row(modifier, Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = OffstreamColors.Text.copy(alpha = 0.78f), modifier = Modifier.size(16.dp))
    Text(missing.line, style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.Text.copy(alpha = 0.78f))
}

@Preview
@Composable
private fun MissingSongsPreview() = OffstreamTheme { MissingSongs(Missing(3, 0)) }
