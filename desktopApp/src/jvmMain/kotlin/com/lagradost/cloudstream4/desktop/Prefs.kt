package com.lagradost.cloudstream4.desktop

import androidx.compose.runtime.mutableStateMapOf
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File

/** A typed preference: stored as text, with a default used until the user changes it. */
class PrefKey<T : Any>(val key: String, val default: T)

/** Settings key/value store. Backed by a snapshot map so Compose screens recompose when a value changes. */
class Prefs(file: File = File(AppDirs.configDir, "settings.json")) {
    private val store = JsonStore(file, MapSerializer(String.serializer(), String.serializer())) { emptyMap() }
    private val values = mutableStateMapOf<String, String>().apply { putAll(store.read()) }

    @Suppress("UNCHECKED_CAST")
    operator fun <T : Any> get(key: PrefKey<T>): T {
        val raw = values[key.key] ?: return key.default
        return when (key.default) {
            is Boolean -> raw.toBooleanStrictOrNull()
            is Int -> raw.toIntOrNull()
            is Float -> raw.toFloatOrNull()
            else -> raw
        } as T? ?: key.default
    }

    operator fun <T : Any> set(key: PrefKey<T>, value: T) {
        values[key.key] = value.toString()
        store.write(values.toMap())
    }

    fun reset(key: PrefKey<*>) {
        values.remove(key.key)
        store.write(values.toMap())
    }

    fun all(): Map<String, String> = values.toMap()

    /** Replaces every setting (used by restore). */
    fun replaceAll(newValues: Map<String, String>) {
        values.clear(); values.putAll(newValues)
        store.write(values.toMap())
    }
}

/** Every setting the app understands. Grouped like the Android settings pages. */
object Settings {
    // UI
    val Theme = PrefKey("theme", "Dark")
    val PosterScale = PrefKey("poster_scale", 1.0f)
    val ShowRating = PrefKey("show_rating", true)
    val ShowQuality = PrefKey("show_quality", true)
    val ShowDub = PrefKey("show_dub", true)
    val ShowSub = PrefKey("show_sub", true)
    val ShowTitle = PrefKey("show_title", true)
    val ShowEpisodeText = PrefKey("show_episode_text", true)
    val ShowCast = PrefKey("show_cast", true)
    val ShowTrailers = PrefKey("show_trailers", true)
    val HeroBanner = PrefKey("hero_banner", true)
    val SearchSuggestions = PrefKey("search_history", true)
    val RandomButton = PrefKey("random_button", false)

    // Player
    val HardwareDecoding = PrefKey("hwdec", true)
    val AutoplayNext = PrefKey("autoplay_next", true)
    val StartPaused = PrefKey("start_paused", false)
    val PlaybackSpeed = PrefKey("playback_speed", 1.0f)
    val PreferredSubtitleLang = PrefKey("sub_lang", "")
    val PreferredAudioLang = PrefKey("audio_lang", "")
    val SubtitleSize = PrefKey("sub_size", 55)
    val VolumeNormalize = PrefKey("compressor", false)
    val Fullscreen = PrefKey("start_fullscreen", false)
    /** Play inside the app window instead of opening mpv separately. */
    val EmbeddedPlayer = PrefKey("embedded_player", true)
    val ExtraMpvArgs = PrefKey("mpv_args", "")
    val PreferredQuality = PrefKey("preferred_quality", 0)

    // General
    /** Plays the last watched title again when the app opens. */
    val ResumeLastPlayed = PrefKey("resume_last_played", false)
    val DownloadPath = PrefKey("download_path", "")
    val ParallelDownloads = PrefKey("parallel_downloads", 2)
    val JsDelivrProxy = PrefKey("jsdelivr_proxy", false)
    /** Comma-separated language codes of providers to show; empty shows all. */
    val ProviderLanguages = PrefKey("provider_langs", "")

    // Updates / extensions
    val AutoUpdateExtensions = PrefKey("auto_update_plugins", true)
    val AutoDownloadExtensions = PrefKey("auto_download_plugins", false)
    val SetupDone = PrefKey("setup_done", false)
}
