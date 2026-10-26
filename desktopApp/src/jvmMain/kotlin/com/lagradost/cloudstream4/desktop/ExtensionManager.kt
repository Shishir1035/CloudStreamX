package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream4.desktop.plugins.DesktopPluginLoader
import com.lagradost.cloudstream4.desktop.repo.InstalledPlugin
import com.lagradost.cloudstream4.desktop.repo.PluginInstaller
import com.lagradost.cloudstream4.desktop.repo.PluginListing
import com.lagradost.cloudstream4.desktop.repo.RepositoryClient
import com.lagradost.cloudstream4.desktop.repo.RepositoryData
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/** Single entry point the UI uses for everything extension related: repositories, installs, loading. */
class ExtensionManager(
    configDir: File = AppDirs.configDir,
    pluginsDir: File = AppDirs.pluginsDir,
    cacheDir: File = AppDirs.pluginCacheDir,
) {
    private val repoStore = JsonStore(File(configDir, "repositories.json"), ListSerializer(RepositoryData.serializer())) { emptyList() }
    private val installer = PluginInstaller.create(pluginsDir, configDir)
    private val loader = DesktopPluginLoader(cacheDir)

    fun repositories(): List<RepositoryData> = repoStore.read()

    /** Adds a repository from a url or shortcode; returns null if the input cannot be resolved or is not a repo. */
    fun addRepository(input: String): RepositoryData? {
        val url = RepositoryClient.resolveRepoUrl(input) ?: return null
        val repo = runCatching { RepositoryClient.fetchRepository(url) }.getOrNull() ?: return null
        val data = RepositoryData(repo.name, url, repo.iconUrl, repo.description)
        repoStore.update { list -> list.filterNot { it.url == url } + data }
        return data
    }

    fun removeRepository(repo: RepositoryData) {
        installer.installed().filter { it.repositoryUrl == repo.url }.forEach(::unload)
        installer.uninstallRepository(repo.url)
        repoStore.update { list -> list.filterNot { it.url == repo.url } }
    }

    fun available(): List<PluginListing> = repositories().flatMap { runCatching { RepositoryClient.listPlugins(it) }.getOrDefault(emptyList()) }

    fun installed(): List<InstalledPlugin> = installer.installed()

    fun updates(): List<PluginListing> = installer.updatesFor(available())

    /** Installs (or updates) and loads the plugin right away. */
    fun install(listing: PluginListing): InstalledPlugin {
        installer.installed().find { it.internalName == listing.plugin.internalName && it.repositoryUrl == listing.repository.url }?.let(::unload)
        return installer.install(listing).also { loader.load(installer.fileOf(it)) }
    }

    /**
     * Re-adds [repos] and reinstalls [wanted] extensions from them; returns how many extensions were restored.
     * Repositories that cannot be reached are skipped.
     */
    fun restore(repos: List<RepositoryData>, wanted: List<InstalledPlugin>): Int {
        repos.forEach { addRepository(it.url) }
        val listings = available()
        return wanted.count { w -> listings.firstOrNull { it.plugin.internalName == w.internalName && it.repository.url == w.repositoryUrl }?.let { runCatching { install(it) }.isSuccess } == true }
    }

    fun uninstall(plugin: InstalledPlugin) {
        unload(plugin)
        installer.uninstall(plugin)
    }

    /** Loads every installed plugin; a failing plugin is reported but never blocks the others. */
    fun loadAll(parallelism: Int = 4): Map<InstalledPlugin, Throwable?> {
        val pool = java.util.concurrent.Executors.newFixedThreadPool(parallelism) { r -> Thread(r, "plugin-load").apply { isDaemon = true } }
        try {
            val futures = installer.installed().map { plugin -> plugin to pool.submit<Throwable?> { runCatching { loader.load(installer.fileOf(plugin)) }.exceptionOrNull() } }
            return futures.associate { (plugin, f) -> plugin to f.get() }
        } finally { pool.shutdown() }
    }

    private fun unload(plugin: InstalledPlugin) = runCatching { loader.unload(installer.fileOf(plugin)) }
}
