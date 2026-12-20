package com.example.musify.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.musify.ui.components.Avatar
import com.example.musify.ui.components.BackBar
import com.example.musify.ui.components.ButtonSize
import com.example.musify.ui.components.ButtonVariant
import com.example.musify.ui.components.MusifyButton
import com.example.musify.ui.components.MusifyIconButton
import com.example.musify.ui.components.ShellBottomClearance
import com.example.musify.ui.theme.MusifyColors
import com.example.musify.ui.theme.MusifyTheme
import com.example.musify.ui.theme.Radii
import com.example.musify.ui.theme.Spacing

/** 12 Profile & Settings. */
@Composable
fun ProfileScreen(onBack: () -> Unit, onLogOut: () -> Unit) {
    var normalize by rememberSaveable { mutableStateOf(true) }
    var offline by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(MusifyColors.Background)) {
        Box(Modifier.fillMaxWidth().height(300.dp).background(Brush.verticalGradient(listOf(Color(0xFF7A3550), MusifyColors.Background))))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            BackBar(onBack)
            Column(Modifier.padding(horizontal = Spacing.screen)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Avatar("S", size = 96.dp)
                    Column {
                        Text("Sam Rivera", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(color = MusifyColors.Text, fontWeight = FontWeight.Bold)) { append("14") }
                                append(" followers · ")
                                withStyle(SpanStyle(color = MusifyColors.Text, fontWeight = FontWeight.Bold)) { append("62") }
                                append(" following")
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MusifyColors.TextMuted,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    MusifyButton("Edit profile", {}, variant = ButtonVariant.Outline, size = ButtonSize.Small)
                    MusifyIconButton(Icons.Rounded.Share, "Share profile", {}, iconSize = 20.dp)
                }
                Text("Settings", style = MaterialTheme.typography.titleLarge.copy(fontSize = MaterialTheme.typography.titleMedium.fontSize.times(1.12f)), modifier = Modifier.padding(top = 24.dp, bottom = 10.dp).semantics { heading() })
                Column(Modifier.clip(Radii.panel).background(MusifyColors.Surface)) {
                    SettingRow(Icons.AutoMirrored.Rounded.VolumeUp, "Audio quality", "Wi-Fi: Very high · Mobile: Automatic")
                    SettingDivider()
                    SettingRow(Icons.Rounded.Equalizer, "Normalize volume", "Same loudness for every song", checked = normalize, onCheckedChange = { normalize = it })
                    SettingDivider()
                    SettingRow(Icons.Rounded.CloudOff, "Offline mode", "Play only downloaded music", checked = offline, onCheckedChange = { offline = it })
                    SettingDivider()
                    SettingRow(Icons.Rounded.Devices, "Devices", "Connect to speakers and TVs")
                    SettingDivider()
                    SettingRow(Icons.Outlined.Notifications, "Notifications", "New releases, playlist updates")
                    SettingDivider()
                    SettingRow(Icons.Rounded.Storage, "Storage", "1.2 GB of downloads")
                }
                MusifyButton("Log out", onLogOut, Modifier.fillMaxWidth().padding(top = 20.dp), variant = ButtonVariant.Outline)
                Text(
                    "Musify 2.0.0", style = MaterialTheme.typography.bodySmall, color = MusifyColors.TextSubtle,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                )
                Spacer(Modifier.height(ShellBottomClearance))
            }
        }
    }
}

@Composable
private fun SettingDivider() = HorizontalDivider(color = MusifyColors.Divider)

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean? = null,
    onCheckedChange: (Boolean) -> Unit = {},
    onClick: () -> Unit = {},
) {
    val rowModifier = if (checked != null) {
        Modifier.clickable(role = Role.Switch) { onCheckedChange(!checked) }
    } else {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    }
    Row(
        rowModifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(36.dp).clip(Radii.tile).background(MusifyColors.SurfaceRaised), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = MusifyColors.Accent, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MusifyColors.TextMuted, modifier = Modifier.padding(top = 2.dp))
        }
        if (checked != null) {
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MusifyColors.Text, checkedTrackColor = MusifyColors.Accent,
                    uncheckedThumbColor = MusifyColors.Text, uncheckedTrackColor = Color(0xFF3B3A44), uncheckedBorderColor = Color.Transparent,
                ),
            )
        } else {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MusifyColors.TextSubtle, modifier = Modifier.size(20.dp))
        }
    }
}

@Preview(widthDp = 390, heightDp = 844)
@Composable
private fun ProfilePreview() = MusifyTheme { ProfileScreen({}, {}) }
