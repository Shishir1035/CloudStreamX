package com.lagradost.cloudstream4.desktop.repo

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PluginInstallerTest {
    private val repo = RepositoryData("r", "https://r.example/repo.json")
    private fun site(version: Int, hash: String?) =
        SitePlugin(url = "https://r.example/P.cs3", version = version, name = "P", internalName = "P", fileHash = hash)

    private fun installer(dir: File, payload: String) = PluginInstaller(
        File(dir, "plugins"),
        com.lagradost.cloudstream4.desktop.JsonStore(File(dir, "installed.json"), kotlinx.serialization.builtins.ListSerializer(InstalledPlugin.serializer())) { emptyList() },
    ) { _, to -> to.writeText(payload) }

    private fun hashOf(dir: File, text: String) = PluginInstaller.sha256(File(dir, "h").apply { writeText(text) })

    @Test
    fun installsVerifiesAndUpdates() {
        val dir = createTempDirectory("inst").toFile()
        val v1 = installer(dir, "one")
        val entry = v1.install(PluginListing(repo, site(1, hashOf(dir, "one"))))
        assertEquals("one", v1.fileOf(entry).readText())
        assertEquals(listOf(entry), v1.installed())
        val newer = PluginListing(repo, site(2, null))
        assertEquals(listOf(newer), v1.updatesFor(listOf(newer)))
        val v2 = installer(dir, "two")
        v2.install(newer)
        assertEquals(1, v2.installed().size)
        assertEquals(2, v2.installed().single().version)
        assertEquals("two", v2.fileOf(v2.installed().single()).readText())
    }

    @Test
    fun badHashKeepsOldFile() {
        val dir = createTempDirectory("inst").toFile()
        val good = installer(dir, "good")
        val entry = good.install(PluginListing(repo, site(1, null)))
        val evil = installer(dir, "tampered")
        assertFailsWith<IllegalStateException> { evil.install(PluginListing(repo, site(2, hashOf(dir, "expected")))) }
        assertEquals("good", good.fileOf(entry).readText())
        assertTrue(File(good.fileOf(entry).path + ".tmp").exists().not())
    }

    @Test
    fun uninstallRepositoryRemovesFilesAndEntries() {
        val dir = createTempDirectory("inst").toFile()
        val inst = installer(dir, "x")
        val entry = inst.install(PluginListing(repo, site(1, null)))
        inst.uninstallRepository(repo.url)
        assertTrue(inst.installed().isEmpty())
        assertTrue(!inst.fileOf(entry).exists())
    }
}
