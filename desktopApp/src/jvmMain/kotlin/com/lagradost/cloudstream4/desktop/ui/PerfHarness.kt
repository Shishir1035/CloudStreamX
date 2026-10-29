package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.awt.ComposeWindow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.system.exitProcess

/**
 * Scripted UI performance run on the real window and GPU: CLOUDSTREAM_PERF=1. Waits for the user's providers, then
 * scrolls Home, Search and a title page and switches tabs while recording frame-to-frame times, prints a summary
 * line per scenario ("PERF ...") and exits. Used to find and verify jank fixes.
 */
object PerfHarness {
    val enabled: Boolean get() = System.getenv("CLOUDSTREAM_PERF") != null

    @Composable
    fun Run(model: AppModel, window: ComposeWindow) {
        LaunchedEffect(Unit) {
            println("PERF renderApi=${window.renderApi} scale=${window.graphicsConfiguration.defaultTransform.scaleX} size=${window.width}x${window.height} " +
                "java=${System.getProperty("java.version")} gc=${java.lang.management.ManagementFactory.getGarbageCollectorMXBeans().joinToString { it.name }}")
            waitUntil(60_000) { model.providers.isNotEmpty() }
            System.getenv("CLOUDSTREAM_PERF_PROVIDER")?.let { wanted -> model.providers.firstOrNull { it.contains(wanted, true) }?.let(model::selectProvider) }
            println("PERF provider=${model.provider} providers=${model.providers.size}")
            waitUntil(60_000) { model.homeRows.size >= 3 }
            if (model.homeRows.isEmpty()) { println("PERF no home rows (${model.homeError})"); exitProcess(1) }
            delay(4000) // let posters arrive
            measure("home idle") { delay(2000) }
            measure("home scroll") { repeat(3) { model.homeListState.animateScrollBy(2400f, tween(1200)); model.homeListState.animateScrollBy(-2400f, tween(1200)) } }
            val first = model.homeRows.first().cards.first()
            for (round in listOf("cold", "warm")) for (t in listOf(Tab.Search, Tab.Library, Tab.Downloads, Tab.Settings, Tab.Home)) {
                measure("tab $round ${t.name}") { model.tab = t; delay(600) }
            }
            measure("home scroll again") { repeat(2) { model.homeListState.animateScrollBy(2400f, tween(1200)); model.homeListState.animateScrollBy(-2400f, tween(1200)) } }
            model.tab = Tab.Search
            model.search("love")
            waitUntil(30_000) { model.searchResults.size >= 20 && model.searchPending == 0 }
            delay(3000)
            measure("search grid scroll") { repeat(2) { model.searchGridState.animateScrollBy(2000f, tween(1200)); model.searchGridState.animateScrollBy(-2000f, tween(1200)) } }
            model.open(first)
            waitUntil(30_000) { model.details != null }
            delay(2500)
            measure("details scroll") { repeat(2) { model.detailsListState.animateScrollBy(1500f, tween(1000)); model.detailsListState.animateScrollBy(-1500f, tween(1000)) } }
            model.closeDetails(); model.tab = Tab.Home
            delay(500)
            val rt = Runtime.getRuntime()
            println("PERF heap used=${(rt.totalMemory() - rt.freeMemory()) / 1048576} MB total=${rt.totalMemory() / 1048576} MB")
            System.out.flush()
            exitProcess(0)
        }
    }

    private suspend fun waitUntil(timeoutMs: Long, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!cond() && System.currentTimeMillis() < end) delay(100)
    }

    /** Records the time between consecutive frames while [block] runs. */
    private suspend fun measure(name: String, block: suspend () -> Unit) = coroutineScope {
        val deltas = ArrayList<Double>()
        val recorder = launch {
            var last = 0L
            while (isActive) withFrameNanos { t -> if (last != 0L) deltas += (t - last) / 1e6; last = t }
        }
        block()
        recorder.cancel()
        if (deltas.isEmpty()) { println("PERF $name: no frames"); return@coroutineScope }
        val sorted = deltas.sorted()
        val p95 = sorted[(sorted.size * 0.95).toInt().coerceAtMost(sorted.size - 1)]
        println("PERF %-20s frames=%4d avg=%5.1fms p95=%5.1fms max=%6.1fms janky(>25ms)=%d (%.0f%%)".format(
            name, deltas.size, deltas.average(), p95, sorted.last(), deltas.count { it > 25 }, 100.0 * deltas.count { it > 25 } / deltas.size))
    }
}
