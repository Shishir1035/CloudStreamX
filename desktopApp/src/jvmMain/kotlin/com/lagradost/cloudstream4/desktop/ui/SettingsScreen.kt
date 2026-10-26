package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.AppDirs
import com.lagradost.cloudstream4.desktop.player.MpvPlayer
import com.lagradost.cloudstream4.desktop.res.Res
import com.lagradost.cloudstream4.theme.CloudStreamThemeMode
import org.jetbrains.compose.resources.DrawableResource

val SelectableThemes = listOf(
    CloudStreamThemeMode.Dark, CloudStreamThemeMode.Amoled, CloudStreamThemeMode.Light, CloudStreamThemeMode.Dracula,
    CloudStreamThemeMode.Lavender, CloudStreamThemeMode.SilentBlue, CloudStreamThemeMode.FollowSystem,
)

fun themeOf(name: String): CloudStreamThemeMode = SelectableThemes.firstOrNull { it.name == name } ?: CloudStreamThemeMode.Dark

private fun SettingsPage.icon(): DrawableResource = when (this) {
    SettingsPage.Extensions -> AppIcons.Extension
    SettingsPage.General -> AppIcons.Tune
    SettingsPage.Player -> AppIcons.Play
    SettingsPage.Appearance -> AppIcons.Info
    SettingsPage.About -> AppIcons.Info
}

private fun SettingsPage.summary() = when (this) {
    SettingsPage.Extensions -> "Repositories and provider plugins"
    SettingsPage.General -> "Data folders and behaviour"
    SettingsPage.Player -> "mpv playback"
    SettingsPage.Appearance -> "Theme"
    SettingsPage.About -> "Version and credits"
}

@Composable
fun SettingsScreen(model: AppModel) {
    when (val page = model.settingsPage) {
        null -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(20.dp))
            SettingsPage.entries.forEach { p ->
                Row(Modifier.fillMaxWidth().clickable { model.settingsPage = p }.padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    AppIcon(p.icon(), tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(p.label, style = MaterialTheme.typography.titleMedium)
                        Text(p.summary(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(Modifier.padding(start = 60.dp))
            }
        }
        SettingsPage.Extensions -> SettingsPageFrame(model, page) { ExtensionsScreen(model) }
        SettingsPage.Appearance -> SettingsPageFrame(model, page) { AppearanceSettings(model) }
        SettingsPage.Player -> SettingsPageFrame(model, page) { PlayerSettings() }
        SettingsPage.General -> SettingsPageFrame(model, page) { GeneralSettings() }
        SettingsPage.About -> SettingsPageFrame(model, page) { AboutSettings() }
    }
}

@Composable
private fun SettingsPageFrame(model: AppModel, page: SettingsPage, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconTextButton(AppIcons.Back, "Settings") { model.settingsPage = null }
            Text(page.label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
        }
        content()
    }
}

@Composable
private fun SettingsBody(content: @Composable () -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }

@Composable
private fun AppearanceSettings(model: AppModel) = SettingsBody {
    Text("Theme", style = MaterialTheme.typography.titleMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectableThemes.forEach { t -> FilterChip(model.user.theme == t.name, { model.setTheme(t.name) }, { Text(t.name) }) }
    }
}

@Composable
private fun PlayerSettings() = SettingsBody {
    val mpv = MpvPlayer.findExecutable()
    Text("Player", style = MaterialTheme.typography.titleMedium)
    Text(
        mpv?.let { "mpv found: $it" } ?: "mpv not found. Install it (Linux: your package manager, Windows: mpv.io) so videos can play.",
        color = if (mpv == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun GeneralSettings() = SettingsBody {
    Text("Data", style = MaterialTheme.typography.titleMedium)
    Text("Settings: ${AppDirs.configDir}\nExtensions: ${AppDirs.pluginsDir}", color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun AboutSettings() = SettingsBody {
    Text("CloudStream Desktop", style = MaterialTheme.typography.titleMedium)
    Text("Desktop port of CloudStream. Plugins and providers are shared with the Android app.", color = MaterialTheme.colorScheme.onSurfaceVariant)
}
