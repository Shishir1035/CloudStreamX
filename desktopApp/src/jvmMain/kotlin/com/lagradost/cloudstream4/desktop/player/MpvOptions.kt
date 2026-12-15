package com.lagradost.cloudstream4.desktop.player

import com.lagradost.cloudstream4.desktop.Prefs
import com.lagradost.cloudstream4.desktop.Settings

/** Translates the player settings into mpv command-line options. */
object MpvOptions {
    fun fromPrefs(prefs: Prefs): List<String> = buildList {
        add(if (prefs[Settings.HardwareDecoding]) "--hwdec=auto-safe" else "--hwdec=no")
        if (prefs[Settings.StartPaused]) add("--pause")
        if (prefs[Settings.Fullscreen]) add("--fullscreen")
        prefs[Settings.PlaybackSpeed].takeIf { it != 1.0f }?.let { add("--speed=$it") }
        prefs[Settings.PreferredSubtitleLang].trim().takeIf { it.isNotEmpty() }?.let { add("--slang=$it") }
        prefs[Settings.PreferredAudioLang].trim().takeIf { it.isNotEmpty() }?.let { add("--alang=$it") }
        add("--sub-scale=${prefs[Settings.SubtitleSize] / 55.0}")
        if (prefs[Settings.VolumeNormalize]) add("--af=acompressor")
        // User-supplied options come last so they can override anything above
        addAll(safeExtraArgs(prefs[Settings.ExtraMpvArgs]))
    }

    /** Options that make mpv run programs or load scripts; a setting (or a restored backup) must never enable them. */
    private val blocked = Regex("^--(no-)?(script|scripts|script-opts|include|input-commands|input-conf|input-ipc-server|ytdl-raw-options|ytdl-format|config|config-dir|watch-later-directory|load-scripts|js-memory-limit|lua-.*|vo-.*-command|wid)(=|$)", RegexOption.IGNORE_CASE)

    fun safeExtraArgs(text: String): List<String> = text.split(Regex("\\s+")).filter { it.startsWith("--") && !blocked.containsMatchIn(it) }
}
