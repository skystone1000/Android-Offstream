package com.skystone1000.offstream.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.Radii

/** SortBar: the current sort order, which moves to the next one when tapped, and what the screen puts on the right. */
@Composable
fun SortBar(label: String, onNext: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier
                .heightIn(min = 48.dp)
                .clip(Radii.pill)
                .clickable(role = Role.Button, onClickLabel = "Change the order", onClick = onNext)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sorted by", modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.weight(1f))
        trailing()
    }
}

/** The next value of an enum, from the last back to the first. */
inline fun <reified T : Enum<T>> T.next(): T = enumValues<T>().let { it[(ordinal + 1) % it.size] }

/** Switches a screen between list and grid. */
@Composable
fun GridToggle(grid: Boolean, onToggle: () -> Unit) = OffstreamIconButton(
    if (grid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
    if (grid) "List view" else "Grid view",
    onToggle, tint = OffstreamColors.Text, iconSize = 20.dp,
)
