@file:Suppress("unused")

package com.lagradost.cloudstream3.plugins

import com.lagradost.cloudstream3.ui.settings.extensions.RepositoryData
import com.lagradost.cloudstream4.desktop.repo.RepositoryClient

/** What a repository.json says about itself, as the Android app exposes it to extensions. */
data class Repository(
    val iconUrl: String?,
    val name: String,
    val description: String?,
    val manifestVersion: Int,
    val pluginLists: List<String>,
)

/** Lets repo-bundle extensions (like Mega) add repositories to the desktop app. */
object RepositoryManager {
    /** Set by the app at startup. */
    @Volatile var host: Host? = null

    interface Host {
        fun repositories(): List<RepositoryData>
        fun add(url: String): Boolean
    }

    fun getRepositories(): Array<RepositoryData> = host?.repositories().orEmpty().toTypedArray()

    suspend fun addRepository(repository: RepositoryData) { host?.add(repository.url) }

    suspend fun parseRepository(url: String): Repository? = runCatching {
        RepositoryClient.fetchRepository(url).let { Repository(it.iconUrl, it.name, it.description, it.manifestVersion, it.pluginLists) }
    }.getOrNull()
}
