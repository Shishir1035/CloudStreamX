package com.lagradost.cloudstream4.desktop

import java.io.File

/** Per-OS locations for user data, following each platform's convention. */
object AppDirs {
    private const val APP = "CloudStream"

    val configDir: File by lazy { resolve("APPDATA", ".config", "XDG_CONFIG_HOME") }
    val dataDir: File by lazy { resolve("LOCALAPPDATA", ".local/share", "XDG_DATA_HOME") }
    val pluginsDir: File get() = File(dataDir, "Extensions").apply { mkdirs() }
    val pluginCacheDir: File get() = File(dataDir, "plugin-cache").apply { mkdirs() }

    private fun resolve(winVar: String, unixDefault: String, unixVar: String): File {
        val base = if (System.getProperty("os.name").startsWith("Windows")) {
            System.getenv(winVar)?.let(::File) ?: File(System.getProperty("user.home"), "AppData/Roaming")
        } else {
            System.getenv(unixVar)?.takeIf { it.isNotBlank() }?.let(::File) ?: File(System.getProperty("user.home"), unixDefault)
        }
        return File(base, APP).apply { mkdirs() }
    }
}
