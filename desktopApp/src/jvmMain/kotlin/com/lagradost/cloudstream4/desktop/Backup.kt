package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream4.desktop.repo.InstalledPlugin
import com.lagradost.cloudstream4.desktop.repo.RepositoryData
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Everything worth keeping when moving to a new machine: library data, settings and which extensions were installed. */
@Serializable
data class Backup(
    val version: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val user: UserData,
    val settings: Map<String, String>,
    val repositories: List<RepositoryData>,
    val installed: List<InstalledPlugin>,
)

object BackupFormat {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun encode(backup: Backup): String = json.encodeToString(Backup.serializer(), backup)

    /** Throws if the text is not a CloudStream desktop backup. */
    fun decode(text: String): Backup = json.decodeFromString(Backup.serializer(), text).also { require(it.version == 1) { "Unsupported backup version ${it.version}" } }
}
