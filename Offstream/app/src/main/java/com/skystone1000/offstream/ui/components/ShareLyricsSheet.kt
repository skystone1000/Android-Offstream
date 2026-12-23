package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.data.Lyrics
import com.skystone1000.offstream.data.currentLineIndex
import com.skystone1000.offstream.data.toggleLine
import com.skystone1000.offstream.ui.theme.OffstreamColors

/** 10c Share lyrics: picks up to 5 lines in a row. It opens on the line being sung at [positionMs]. */
@Composable
fun ShareLyricsSheet(lyrics: Lyrics, positionMs: Long, onShare: (List<String>) -> Unit, onDismiss: () -> Unit) = OffstreamSheet(onDismiss) { close ->
    val lines = remember(lyrics) { lyrics.lines.filter { it.text.isNotEmpty() } }
    val sung = remember(lines) { if (lyrics.synced) currentLineIndex(lines, positionMs) else -1 }
    var picked by remember(lines) { mutableStateOf(if (sung >= 0) sung..sung else null) }

    Text("Share lyrics", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp).semantics { heading() })
    Text(
        "Pick up to 5 lines in a row.", style = MaterialTheme.typography.bodyMedium, color = OffstreamColors.TextMuted,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 10.dp),
    )
    // The list scrolls by itself, so that the button under it stays in sight.
    val maxHeight = with(LocalDensity.current) { (LocalWindowInfo.current.containerSize.height * 0.55f).toDp() }
    LazyColumn(Modifier.heightIn(max = maxHeight), rememberLazyListState((sung - 1).coerceAtLeast(0))) {
        itemsIndexed(lines) { i, line ->
            val on = picked?.contains(i) == true
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (on) OffstreamColors.SurfaceRaised else Color.Transparent)
                    .toggleable(on, role = Role.Checkbox) { picked = toggleLine(picked, i) }
                    .heightIn(min = 52.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    line.text, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                    color = if (on) OffstreamColors.Text else OffstreamColors.TextMuted, modifier = Modifier.weight(1f),
                )
                if (on) Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = OffstreamColors.Accent, modifier = Modifier.size(22.dp))
            }
        }
    }
    OffstreamButton(
        "Share", { picked?.let { range -> close { onShare(lines.slice(range).map { it.text }) } } },
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp), enabled = picked != null,
    )
}
