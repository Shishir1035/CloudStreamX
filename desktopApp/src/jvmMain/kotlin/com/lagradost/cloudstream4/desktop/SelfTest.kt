package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream4.desktop.catalog.Catalog
import kotlinx.coroutines.runBlocking
import java.nio.file.Files

/**
 * `CloudStream --selftest`: exercises the packaged runtime without a window. Adds the official repository in a
 * throwaway folder, installs one extension, loads it and runs a real search. Prints a result line and returns the exit code.
 */
object SelfTest {
    private const val OFFICIAL = "https://raw.githubusercontent.com/recloudstream/extensions/refs/heads/master/repo.json"

    fun run(): Int {
        val dir = Files.createTempDirectory("cloudstream-selftest").toFile()
        return try {
            val m = ExtensionManager(dir.resolve("cfg"), dir.resolve("plugins"), dir.resolve("cache"))
            check(m.addRepository(OFFICIAL) != null) { "official repository unreachable" }
            val plugin = m.available().first { it.plugin.internalName == "InternetArchiveProvider" }
            m.install(plugin)
            val api = Catalog.providers().first()
            val results = listOf("nosferatu", "public domain movie", "film").firstNotNullOfOrNull { q -> runBlocking { Catalog.search(api, q) }.takeIf { it.isNotEmpty() } }
            check(!results.isNullOrEmpty()) { "search returned nothing" }
            println("SELFTEST OK: loaded ${api.name}, ${results.size} results, first='${results.first().name}'")
            0
        } catch (t: Throwable) {
            println("SELFTEST FAILED: $t")
            t.printStackTrace()
            1
        } finally {
            dir.deleteRecursively()
        }
    }
}
