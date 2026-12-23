package com.skystone1000.offstream.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.skystone1000.offstream.ui.theme.OffstreamColors
import com.skystone1000.offstream.ui.theme.OffstreamTheme
import com.skystone1000.offstream.ui.theme.Radii

enum class ButtonVariant { Primary, Secondary, Outline, Text }
enum class ButtonSize { Large, Small }

/** OffstreamButton from the design: pill buttons in four variants and two sizes. The small one is drawn 32 dp high and takes 48. */
@Composable
fun OffstreamButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    size: ButtonSize = ButtonSize.Large,
    leadingIcon: ImageVector? = null,
    borderColor: Color = if (size == ButtonSize.Small) OffstreamColors.OutlineStrong else OffstreamColors.Outline,
    enabled: Boolean = true,
) {
    val (container, content) = when (variant) {
        ButtonVariant.Primary -> OffstreamColors.Accent to OffstreamColors.OnAccent
        ButtonVariant.Secondary -> OffstreamColors.Text to OffstreamColors.Background
        ButtonVariant.Outline, ButtonVariant.Text -> Color.Transparent to OffstreamColors.Text
    }
    val large = size == ButtonSize.Large
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = if (large) 52.dp else 32.dp).alpha(if (enabled) 1f else 0.4f).semantics { role = Role.Button },
        enabled = enabled,
        shape = Radii.pill,
        color = container,
        contentColor = content,
        border = if (variant == ButtonVariant.Outline) BorderStroke(1.dp, borderColor) else null,
    ) {
        Row(
            Modifier.padding(PaddingValues(horizontal = if (large) 24.dp else 16.dp, vertical = if (large) 8.dp else 4.dp)),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(if (large) 20.dp else 16.dp))
                Spacer(Modifier.size(10.dp))
            }
            Text(
                text,
                style = if (large) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleSmall,
            )
        }
    }
}

/** The big round play button of collections, artists and the player. */
@Composable
fun PlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    containerColor: Color = OffstreamColors.Accent,
    contentColor: Color = OffstreamColors.OnAccent,
    label: String = "",
) {
    val description = (if (isPlaying) "Pause" else "Play") + if (label.isNotEmpty()) " $label" else ""
    Surface(
        onClick = onClick,
        modifier = modifier.size(size).semantics {
            role = Role.Button
            stateDescription = if (isPlaying) "Playing" else "Paused"
        },
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith fadeOut() },
                label = "play-pause",
            ) { playing ->
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = description,
                    modifier = Modifier.size(size * 0.5f),
                )
            }
        }
    }
}

/** A 48dp icon button with the app's muted tint. */
@Composable
fun OffstreamIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = OffstreamColors.TextMuted,
    iconSize: Dp = 24.dp,
) {
    IconButton(onClick = onClick, modifier = modifier, colors = IconButtonDefaults.iconButtonColors(contentColor = tint)) {
        Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize))
    }
}

/**
 * IconToggle: an icon that is accent-colored when [active] (like, shuffle, repeat), optionally with the
 * small dot under it that marks an active mode in the player.
 */
@Composable
fun IconToggle(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    activeIcon: ImageVector = icon,
    inactiveTint: Color = OffstreamColors.TextMuted,
    showDot: Boolean = false,
    iconSize: Dp = 24.dp,
) {
    IconButton(
        onClick = onToggle,
        modifier = modifier.semantics {
            role = Role.Switch
            stateDescription = if (active) "On" else "Off"
        },
        colors = IconButtonDefaults.iconButtonColors(contentColor = if (active) OffstreamColors.Accent else inactiveTint),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(if (active) activeIcon else icon, contentDescription = contentDescription, modifier = Modifier.size(iconSize))
            if (showDot) {
                Box(
                    Modifier
                        .padding(top = 2.dp)
                        .size(4.dp)
                        .background(if (active) OffstreamColors.Accent else Color.Transparent, CircleShape),
                )
            }
        }
    }
}

@Preview
@Composable
private fun ButtonsPreview() = OffstreamTheme {
    Surface(color = OffstreamColors.Background) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OffstreamButton("Primary", {}, Modifier.fillMaxWidth())
            OffstreamButton("Secondary", {}, Modifier.fillMaxWidth(), variant = ButtonVariant.Secondary)
            OffstreamButton("Outline", {}, Modifier.fillMaxWidth(), variant = ButtonVariant.Outline)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OffstreamButton("Follow", {}, variant = ButtonVariant.Outline, size = ButtonSize.Small)
                OffstreamButton("Text", {}, variant = ButtonVariant.Text)
                PlayButton(isPlaying = false, onClick = {})
                PlayButton(isPlaying = true, onClick = {}, size = 68.dp, containerColor = OffstreamColors.Text, contentColor = OffstreamColors.Background)
            }
        }
    }
}
