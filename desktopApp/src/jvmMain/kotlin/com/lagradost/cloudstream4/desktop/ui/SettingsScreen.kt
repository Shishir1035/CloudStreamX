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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.theme.CloudStreamThemeMode
import org.jetbrains.compose.resources.DrawableResource

val SelectableThemes = listOf(
    CloudStreamThemeMode.Dark, CloudStreamThemeMode.Amoled, CloudStreamThemeMode.Light, CloudStreamThemeMode.Dracula,
    CloudStreamThemeMode.Lavender, CloudStreamThemeMode.SilentBlue, CloudStreamThemeMode.FollowSystem,
)

fun themeOf(name: String): CloudStreamThemeMode = SelectableThemes.firstOrNull { it.name == name } ?: CloudStreamThemeMode.Dark

private fun SettingsPage.icon(): DrawableResource = when (this) {
    SettingsPage.General -> AppIcons.Tune
    SettingsPage.Player -> AppIcons.Play
    SettingsPage.Appearance -> AppIcons.Edit
    SettingsPage.Updates -> AppIcons.Update
    SettingsPage.Account -> AppIcons.Account
    SettingsPage.Extensions -> AppIcons.Extension
    SettingsPage.Logs -> AppIcons.Info
    SettingsPage.About -> AppIcons.Info
}

private fun SettingsPage.summary() = when (this) {
    SettingsPage.General -> "Downloads, network"
    SettingsPage.Player -> "mpv playback, subtitles, autoplay"
    SettingsPage.Appearance -> "Theme, posters, home page"
    SettingsPage.Updates -> "Extension updates, backup and restore"
    SettingsPage.Account -> "Sync and subtitle services"
    SettingsPage.Extensions -> "Repositories and provider plugins"
    SettingsPage.Logs -> "Extension and app output for troubleshooting"
    SettingsPage.About -> "Version and links"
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
        else -> SettingsPageFrame(model, page) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                when (page) {
                    SettingsPage.General -> GeneralSettings(model)
                    SettingsPage.Player -> PlayerSettings(model)
                    SettingsPage.Appearance -> AppearanceSettings(model)
                    SettingsPage.Updates -> UpdateSettings(model)
                    SettingsPage.Account -> AccountSettings(model)
                    SettingsPage.Logs -> LogSettings(model)
                    else -> AboutSettings()
                }
            }
        }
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

