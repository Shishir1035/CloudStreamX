package com.lagradost.cloudstream4.desktop.repo

import kotlinx.serialization.Serializable

/** What a user adds: a name plus the url of its repo.json. */
@Serializable
data class RepositoryData(
    val name: String,
    val url: String,
    val iconUrl: String? = null,
    val description: String? = null,
)

/** Contents of a repo.json; points to one or more plugin list files. */
@Serializable
data class Repository(
    val name: String,
    val manifestVersion: Int = 1,
    val pluginLists: List<String> = emptyList(),
    val iconUrl: String? = null,
    val description: String? = null,
)

/** One entry of a plugins.json. [status]: 0 down, 1 ok, 2 slow, 3 beta only. */
@Serializable
data class SitePlugin(
    val url: String,
    val status: Int = 1,
    val version: Int = 0,
    val apiVersion: Int = 1,
    val name: String,
    val internalName: String,
    val authors: List<String> = emptyList(),
    val description: String? = null,
    val repositoryUrl: String? = null,
    val tvTypes: List<String>? = null,
    val language: String? = null,
    val iconUrl: String? = null,
    val fileSize: Long? = null,
    val fileHash: String? = null,
)

data class PluginListing(val repository: RepositoryData, val plugin: SitePlugin)
