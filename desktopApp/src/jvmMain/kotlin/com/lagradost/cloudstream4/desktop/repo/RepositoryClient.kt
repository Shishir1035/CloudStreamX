package com.lagradost.cloudstream4.desktop.repo

import kotlinx.serialization.json.Json

/** Resolves user-entered repo identifiers and reads repo.json / plugins.json. Port of Android RepositoryManager. */
object RepositoryClient {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val httpUrl = Regex("^https?://")
    private val schemeUrl = Regex("^(cloudstreamrepo://)|(https://cs\\.repo/\\??)")
    private val shortCode = Regex("^[a-zA-Z0-9!_-]+$")

    /** Accepts full urls, cloudstreamrepo:// links, and cutt.ly / py.md ("!code") shortcodes. */
    fun resolveRepoUrl(input: String, redirect: (String) -> String? = Http::redirectTarget): String? {
        val text = input.trim()
        return when {
            httpUrl.containsMatchIn(text) -> text
            schemeUrl.containsMatchIn(text) -> schemeUrl.replace(text, "").let { if (httpUrl.containsMatchIn(it)) text else "https://$it" }
            shortCode.matches(text) -> runCatching {
                val (host, code) = if (text.startsWith("!")) "py.md" to text.removePrefix("!") else "cutt.ly" to text
                redirect("https://$host/$code")?.takeUnless { it.startsWith("https://$host/404") || it.removeSuffix("/") == "https://$host" }
            }.getOrNull()
            else -> null
        }
    }

    fun fetchRepository(url: String): Repository = json.decodeFromString(Http.getText(url))

    fun fetchPlugins(listUrl: String): List<SitePlugin> = json.decodeFromString(Http.getText(listUrl))

    /** Every plugin offered by [repo]; a broken list is skipped so one bad file doesn't hide the rest. */
    fun listPlugins(repo: RepositoryData): List<PluginListing> =
        fetchRepository(repo.url).pluginLists.flatMap { list ->
            runCatching { fetchPlugins(list) }.getOrDefault(emptyList()).map { PluginListing(repo, it) }
        }
}
