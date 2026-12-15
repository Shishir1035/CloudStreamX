package com.lagradost.cloudstream4.desktop.repo

import com.lagradost.cloudstream4.desktop.JsonStore
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

@Serializable
data class InstalledPlugin(
    val internalName: String,
    val name: String,
    val version: Int,
    val repositoryUrl: String,
    /** Path relative to the plugins dir. */
    val path: String,
)

/** Downloads plugins into the plugins dir, verifies their hash, and remembers what is installed. */
class PluginInstaller(
    private val pluginsDir: File,
    private val store: JsonStore<List<InstalledPlugin>>,
    private val download: (String, File) -> Unit = Http::download,
) {
    fun installed(): List<InstalledPlugin> = store.read()

    fun fileOf(plugin: InstalledPlugin): File = File(pluginsDir, plugin.path)

    /** Installs or updates [listing]; the old file is replaced only after the new one verified. */
    @Synchronized fun install(listing: PluginListing): InstalledPlugin {
        val site = listing.plugin
        val relative = "${sanitize(listing.repository.url)}/${sanitize(site.internalName)}.cs3"
        val target = File(pluginsDir, relative).apply { parentFile.mkdirs() }
        val tmp = File.createTempFile(target.name, ".tmp", target.parentFile) // unique: two installs of one plugin must not share a file
        try {
            download(site.url, tmp)
            if (site.fileHash == null) System.err.println("WARNING: ${site.internalName} from ${listing.repository.url} publishes no fileHash; its integrity could not be verified")
            site.fileHash?.let { expected ->
                val actual = sha256(tmp)
                check(expected == actual) { "Hash mismatch for ${site.internalName}: expected $expected, got $actual" }
            }
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
        val entry = InstalledPlugin(site.internalName, site.name, site.version, listing.repository.url, relative)
        store.update { list -> list.filterNot { it.path == relative } + entry }
        return entry
    }

    fun uninstall(plugin: InstalledPlugin) {
        fileOf(plugin).delete()
        store.update { list -> list.filterNot { it.path == plugin.path } }
    }

    /** Removes every plugin that came from [repositoryUrl]. */
    fun uninstallRepository(repositoryUrl: String) =
        installed().filter { it.repositoryUrl == repositoryUrl }.forEach(::uninstall)

    /** Listings whose published version is newer than what is installed. */
    fun updatesFor(listings: List<PluginListing>): List<PluginListing> {
        val byPath = installed().associateBy { it.internalName to it.repositoryUrl }
        return listings.filter { l -> byPath[l.plugin.internalName to l.repository.url]?.let { it.version < l.plugin.version } == true }
    }

    companion object {
        fun create(pluginsDir: File, configDir: File) =
            PluginInstaller(pluginsDir, JsonStore(File(configDir, "installed-plugins.json"), ListSerializer(InstalledPlugin.serializer())) { emptyList() })

        /** "sha256-<hex>", the format repositories publish in fileHash. */
        fun sha256(file: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    digest.update(buffer, 0, n)
                }
            }
            return "sha256-" + digest.digest().joinToString("") { "%02x".format(it) }
        }

        private fun sanitize(text: String) = text.replace(Regex("[^A-Za-z0-9_.-]+"), "_").trim('_').takeLast(80)
    }
}
