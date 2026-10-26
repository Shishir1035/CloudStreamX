package com.lagradost.cloudstream4.desktop.ui

import com.lagradost.cloudstream4.desktop.ExtensionManager
import com.lagradost.cloudstream4.desktop.Prefs
import com.lagradost.cloudstream4.desktop.Settings
import com.lagradost.cloudstream4.desktop.UserDataStore
import com.lagradost.cloudstream4.desktop.catalog.Catalog
import com.lagradost.cloudstream4.desktop.downloads.DownloadManager
import com.lagradost.cloudstream4.desktop.plugins.DesktopPluginLoader
import com.lagradost.cloudstream4.desktop.compat.DesktopContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test

/**
 * End-to-end timing and failure report from a user's seat, per extension: Home, Search, open a title, Play, and a few
 * seconds of real playback through mpv (headless). Set CS3_JOURNEY=<dir of .cs3 files you trust>; optional CS3_JOURNEY_ONLY.
 */
class UserJourneyTest {
    private fun waitFor(timeoutMs: Long, cond: () -> Boolean): Long {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < timeoutMs) { if (cond()) return System.currentTimeMillis() - start; Thread.sleep(25) }
        return -1
    }

    @Test
    fun journey() {
        val dir = System.getenv("CS3_JOURNEY")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val only = System.getenv("CS3_JOURNEY_ONLY")?.split(',')?.map { it.trim() }
        val work = createTempDirectory("journey").toFile()
        val loader = DesktopPluginLoader(File(work, "cache"), DesktopContext(File(work, "prefs")))
        val prefs = Prefs(File(work, "s.json")).also {
            it[Settings.SetupDone] = true; it[Settings.EmbeddedPlayer] = false; it[Settings.AutoplayNext] = false
            it[Settings.ExtraMpvArgs] = "--vo=null --ao=null --length=5"
        }
        val model = AppModel(CoroutineScope(SupervisorJob() + Dispatchers.Default), ExtensionManager(File(work, "cfg"), File(work, "p"), File(work, "c")),
            UserDataStore(File(work, "u.json")), autoLoad = false, prefs = prefs, downloads = DownloadManager({ File(work, "dl") }, File(work, "dl.json")))
        val files = dir.listFiles { f -> f.extension == "cs3" }!!.sortedBy { it.name }.filter { only == null || it.nameWithoutExtension in only }
        val t0 = System.nanoTime()
        val before = Catalog.providers().map { it.name }.toSet()
        files.parallelStream().forEach { runCatching { loader.load(it) }.onFailure { e -> println("JOURNEY ${it.name}: LOAD FAILED $e") } }
        println("JOURNEY all ${files.size} plugins loaded in parallel in ${(System.nanoTime() - t0) / 1_000_000} ms")
        model.refreshProviders()
        for (name in Catalog.providers().map { it.name }.filter { it !in before }) {
            val row = StringBuilder("JOURNEY [$name]")
            model.selectProvider(name)
            val firstRow = waitFor(40_000) { model.homeRows.isNotEmpty() }
            val allRows = waitFor(90_000) { !model.homeLoading }
            row.append(" home: first=${firstRow}ms all=${allRows}ms rows=${model.homeRows.size}")
            val card = model.homeRows.firstOrNull()?.cards?.firstOrNull() ?: run { println("$row  -> NO HOME ITEMS (${model.homeError})"); continue }
            model.searchProviders = setOf(name); model.search(card.name.take(12))
            val sFirst = waitFor(40_000) { model.searchResults.isNotEmpty() }
            row.append(" | search: ${sFirst}ms (${model.searchResults.size} results)")
            model.open(card)
            val dMs = waitFor(60_000) { model.details != null || (!model.detailsLoading && model.detailsCard != null) }
            val d = model.details ?: run { println("$row | details FAILED after ${dMs}ms"); continue }
            row.append(" | details: ${dMs}ms (${d.episodes.size} eps)")
            val ep = d.episodes.firstOrNull() ?: run { println("$row | no episodes"); continue }
            model.message = null
            model.play(ep)
            val first = waitFor(90_000) { model.linkChoice != null || !model.linksLoading }
            if (model.linkChoice == null) { println("$row | links: NONE after ${first}ms (${model.message})"); model.cancelLinks(); continue }
            val choice = model.linkChoice!!
            val done = waitFor(90_000) { !choice.loading }
            row.append(" | sources: first=${first}ms all=${done}ms count=${choice.links.links.size}")
            val playable = choice.links.links.filter { it.unsupportedDrm == null }
            if (playable.isEmpty()) { println("$row | NO PLAYABLE SOURCE (all DRM)"); continue }
            model.lastPlayOutcome = null
            model.start(choice, playable.first())
            var lastMsg: String? = null
            val key = com.lagradost.cloudstream4.desktop.UserDataStore.progressKey(card, ep.data)
            var firstProgress = -1L
            val tStart = System.currentTimeMillis()
            val played = waitFor(120_000) { if (firstProgress < 0 && model.userStore.read().progress[key] != null) firstProgress = System.currentTimeMillis() - tStart; if (model.message != lastMsg) { lastMsg = model.message; println("JOURNEY   ...${model.message}") }; model.lastPlayOutcome != null }
            println("$row | PLAY: ${model.lastPlayOutcome} (playback began after ${firstProgress}ms, finished after ${played}ms)")
        }
    }
}
