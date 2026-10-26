package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.AppDirs
import com.lagradost.cloudstream4.desktop.player.MpvPlayer
import com.lagradost.cloudstream4.theme.CloudStreamThemeMode

val SelectableThemes = listOf(
    CloudStreamThemeMode.Dark, CloudStreamThemeMode.Amoled, CloudStreamThemeMode.Light, CloudStreamThemeMode.Dracula,
    CloudStreamThemeMode.Lavender, CloudStreamThemeMode.SilentBlue, CloudStreamThemeMode.FollowSystem,
)

fun themeOf(name: String): CloudStreamThemeMode = SelectableThemes.firstOrNull { it.name == name } ?: CloudStreamThemeMode.Dark

@Composable
fun SettingsScreen(model: AppModel) {
    val mpv = MpvPlayer.findExecutable()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Text("Theme", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectableThemes.forEach { t -> FilterChip(model.user.theme == t.name, { model.setTheme(t.name) }, { Text(t.name) }) }
        }
        Text("Player", style = MaterialTheme.typography.titleMedium)
        Text(
            mpv?.let { "mpv found: $it" } ?: "mpv not found. Install it (Linux: your package manager, Windows: mpv.io) so videos can play.",
            color = if (mpv == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Data", style = MaterialTheme.typography.titleMedium)
        Text("Settings: ${AppDirs.configDir}\nExtensions: ${AppDirs.pluginsDir}", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
