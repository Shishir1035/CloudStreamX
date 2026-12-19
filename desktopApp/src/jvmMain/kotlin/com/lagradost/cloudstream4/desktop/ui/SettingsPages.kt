package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.lagradost.cloudstream4.desktop.AppDirs
import com.lagradost.cloudstream4.desktop.LogBuffer
import com.lagradost.cloudstream4.desktop.Settings
import com.lagradost.cloudstream4.desktop.catalog.Catalog
import com.lagradost.cloudstream4.desktop.player.MpvPlayer

private val LanguageChoices = listOf("" to "Automatic", "eng" to "English", "jpn" to "Japanese", "spa" to "Spanish", "fre" to "French", "ger" to "German", "por" to "Portuguese", "ita" to "Italian", "rus" to "Russian", "kor" to "Korean", "chi" to "Chinese", "ara" to "Arabic", "hin" to "Hindi", "ben" to "Bengali")

@Composable
fun GeneralSettings(model: AppModel) {
    val p = model.prefs
    SettingsGroup("Startup") {
        SwitchSetting(p, Settings.ResumeLastPlayed, "Resume last played on start", "Play the last watched title again, where you left off, when the app opens")
    }
    SettingsGroup("Downloads") {
        TextSetting(p, Settings.DownloadPath, "Download folder", "Leave empty for ~/Videos/CloudStream", "~/Videos/CloudStream")
        ChoiceSetting(p, Settings.ParallelDownloads, "Parallel downloads", (1..5).map { it to "$it" }, "Applies after restarting the app")
        ActionSetting("Open download folder", downloadFolder(p).absolutePath) { openPath(downloadFolder(p)) }
    }
    SettingsGroup("Provider languages") {
        val installed = Catalog.languages()
        if (installed.isEmpty()) InfoSetting("Install extensions to choose which languages to show.")
        else {
            InfoSetting("Only providers in the selected languages appear in Home and Search. None selected shows all.")
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chosen = model.providerLanguages()
                installed.forEach { code -> FilterChip(code in chosen, { model.setProviderLanguages(if (code in chosen) chosen - code else chosen + code) }, { Text(code) }) }
            }
        }
    }
    SettingsGroup("Network") {
        SwitchSetting(p, Settings.JsDelivrProxy, "Use jsDelivr for repositories", "Fetch GitHub-hosted repositories through cdn.jsdelivr.net if raw.githubusercontent.com is blocked")
    }
    SettingsGroup("Links") {
        ActionSetting("GitHub", "https://github.com/recloudstream/cloudstream") { openLink("https://github.com/recloudstream/cloudstream") }
        ActionSetting("Wiki", "https://cloudstream.miraheze.org/") { openLink("https://cloudstream.miraheze.org/") }
        ActionSetting("Discord", "https://discord.gg/5Hus6fM") { openLink("https://discord.gg/5Hus6fM") }
    }
    InfoSetting("CloudStreamX does not host or distribute any content. Providers come from third-party extensions you install yourself.")
}

@Composable
fun PlayerSettings(model: AppModel) {
    val p = model.prefs
    val mpv = MpvPlayer.findExecutable()
    SettingsGroup("Player") {
        InfoSetting(mpv?.let { "Using mpv: $it" } ?: "mpv was not found. Install it (Linux: your package manager, Windows: mpv.io) so videos can play.")
        SwitchSetting(p, Settings.EmbeddedPlayer, "Play inside the app", "Show video in the app window; turn off to open mpv in its own window")
        SwitchSetting(p, Settings.AutoplayNext, "Autoplay next episode", "Start the next episode when one finishes")
        SwitchSetting(p, Settings.StartPaused, "Start paused")
        SwitchSetting(p, Settings.Fullscreen, "Start in fullscreen")
        SwitchSetting(p, Settings.HardwareDecoding, "Hardware decoding", "Turn off if video is corrupted or stutters")
        SwitchSetting(p, Settings.VolumeNormalize, "Dynamic range compressor", "Boost dialogue and limit loud action scenes")
        SliderSetting(p, Settings.PlaybackSpeed, "Playback speed", 0.5f..2.0f, 5) { "${it}x" }
        ChoiceSetting(p, Settings.PreferredQuality, "Preferred quality", listOf(0 to "Highest available", 1080 to "1080p", 720 to "720p", 480 to "480p", 360 to "360p"), "Used when a source is picked automatically")
    }
    SettingsGroup("Subtitles and audio") {
        ChoiceSetting(p, Settings.PreferredSubtitleLang, "Preferred subtitle language", LanguageChoices)
        ChoiceSetting(p, Settings.PreferredAudioLang, "Preferred audio language", LanguageChoices)
        IntSliderSetting(p, Settings.SubtitleSize, "Subtitle size", 30..100)
    }
    SettingsGroup("Advanced") {
        TextSetting(p, Settings.ExtraMpvArgs, "Extra mpv options", "Space-separated, e.g. --volume=70 --profile=gpu-hq", "--option=value")
    }
}

@Composable
fun AppearanceSettings(model: AppModel) {
    val p = model.prefs
    SettingsGroup("Theme") {
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectableThemes.forEach { t -> FilterChip(p[Settings.Theme] == t.name, { model.setTheme(t.name) }, { Text(t.name) }) }
        }
    }
    SettingsGroup("Posters") {
        SliderSetting(p, Settings.PosterScale, "Poster size", 0.8f..1.5f, 6) { "${(it * 100).toInt()}%" }
        SwitchSetting(p, Settings.ShowTitle, "Show title")
        SwitchSetting(p, Settings.ShowRating, "Show rating")
        SwitchSetting(p, Settings.ShowQuality, "Show quality (HD, 4K…)")
        SwitchSetting(p, Settings.ShowDub, "Show dub badge")
        SwitchSetting(p, Settings.ShowSub, "Show sub badge")
        SwitchSetting(p, Settings.ShowEpisodeText, "Show episode label on Continue watching")
    }
    SettingsGroup("Home and details") {
        SwitchSetting(p, Settings.HeroBanner, "Show banner on Home")
        SwitchSetting(p, Settings.SearchSuggestions, "Remember recent searches")
        SwitchSetting(p, Settings.ShowCast, "Show cast on title pages")
        SwitchSetting(p, Settings.ShowTrailers, "Show trailer button")
        SwitchSetting(p, Settings.RandomButton, "Random button on Home", "Opens a random title from the current provider")
    }
}

@Composable
fun UpdateSettings(model: AppModel) {
    val p = model.prefs
    SettingsGroup("Extensions") {
        SwitchSetting(p, Settings.AutoUpdateExtensions, "Update extensions automatically", "Check for newer versions when the app starts")
        ActionSetting("Update extensions now", "Check every installed extension for a newer version") { model.updateExtensions() }
    }
    SettingsGroup("Backup") {
        ActionSetting("Back up", "Save bookmarks, history, favorites, settings and repositories to a file") { model.backup() }
        ActionSetting("Restore", "Load a backup file; replaces current bookmarks, history and settings") { model.restore() }
    }
    SettingsGroup("Data") {
        ActionSetting("Open settings folder", AppDirs.configDir.absolutePath) { openPath(AppDirs.configDir) }
        ActionSetting("Clear watch history") { model.clearHistory() }
        ActionSetting("Clear search history") { model.clearSearchHistory() }
    }
}

@Composable
fun AccountSettings(model: AppModel) {
    SettingsGroup("Accounts") {
        InfoSetting("Sign-in for AniList, MyAnimeList, Simkl and subtitle services is not available in the desktop app yet. Bookmarks, history and progress are kept locally and can be backed up under Updates.")
    }
}

@Composable
fun LogSettings(model: AppModel) {
    var text by remember { mutableStateOf(LogBuffer.text()) }
    SettingsGroup("Logs") {
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlineIconButton(AppIcons.Refresh, "Refresh", { text = LogBuffer.text() })
            OutlineIconButton(AppIcons.Share, "Copy", { runCatching { java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null) }; model.message = "Logs copied" })
            OutlineIconButton(AppIcons.DeleteOutline, "Clear", { LogBuffer.clear(); text = "" })
        }
        androidx.compose.foundation.text.selection.SelectionContainer {
            Text(text.ifBlank { "No output yet." }, Modifier.padding(20.dp), style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace))
        }
    }
}

@Composable
fun AboutSettings() {
    SettingsGroup("CloudStreamX Desktop") {
        InfoSetting("Desktop port of CloudStream for Linux and Windows. Providers and extensions are shared with the Android app.")
        // Stamped into the app jar by the build; absent when run straight from the build folder
        InfoSetting("Version ${AppDirs::class.java.`package`?.implementationVersion ?: "development build"}")
        HorizontalDivider(Modifier.padding(horizontal = 20.dp))
        ActionSetting("Source code", "https://github.com/recloudstream/cloudstream") { openLink("https://github.com/recloudstream/cloudstream") }
        InfoSetting("Settings: ${AppDirs.configDir}\nExtensions: ${AppDirs.pluginsDir}")
    }
}

internal fun openLink(url: String) {
    runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(url)) }
}

internal fun openPath(file: java.io.File) {
    runCatching { java.awt.Desktop.getDesktop().open(file) }
}
