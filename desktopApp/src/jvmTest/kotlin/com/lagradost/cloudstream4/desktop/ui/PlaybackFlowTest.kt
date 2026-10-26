package com.lagradost.cloudstream4.desktop.ui

import com.lagradost.cloudstream4.desktop.ExtensionManager
import com.lagradost.cloudstream4.desktop.Prefs
import com.lagradost.cloudstream4.desktop.Settings
import com.lagradost.cloudstream4.desktop.UserDataStore
import com.lagradost.cloudstream4.desktop.catalog.Card
import com.lagradost.cloudstream4.desktop.catalog.EpisodeItem
import com.lagradost.cloudstream4.desktop.catalog.Links
import com.lagradost.cloudstream4.desktop.catalog.PlayLink
import com.lagradost.cloudstream4.desktop.downloads.DownloadManager
import com.lagradost.cloudstream4.desktop.player.MpvPlayer
import com.sun.jna.Native
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.awt.Canvas
import java.awt.Dimension
import java.io.File
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Real mpv: set PLAYBACK_TEST_FILE (a ~6 s video). Verifies resume data is saved after playing, external and embedded. */
class PlaybackFlowTest {
    private val card = Card("Show", "u", "api", null, null, "Movie")
    private val episode = EpisodeItem("e1", "Ep 1", null, null, null, null)

    private fun model(file: File, embedded: Boolean): AppModel {
        val dir = createTempDirectory("pf").toFile()
        val prefs = Prefs(File(dir, "s.json")).also {
            it[Settings.SetupDone] = true; it[Settings.EmbeddedPlayer] = embedded; it[Settings.AutoplayNext] = false
            it[Settings.ExtraMpvArgs] = "--ao=null" + if (embedded) "" else " --vo=null"
        }
        return AppModel(CoroutineScope(SupervisorJob() + Dispatchers.Default), ExtensionManager(File(dir, "cfg"), File(dir, "p"), File(dir, "c")),
            UserDataStore(File(dir, "u.json")), autoLoad = false, prefs = prefs, downloads = DownloadManager({ File(dir, "dl") }, File(dir, "dl.json")))
            .also { it.detailsCard = card }
    }

    private fun choice(file: File) = AppModel.LinkChoice(episode, Links(emptyList(), emptyList()))
    private fun link(file: File) = PlayLink("t", "t", file.absolutePath, "", emptyMap(), 0, "VIDEO")

    private fun waitForProgress(m: AppModel) {
        val key = UserDataStore.progressKey(card, "e1")
        val end = System.currentTimeMillis() + 30_000
        while (System.currentTimeMillis() < end) { if (m.userStore.read().progress[key]?.watched == true) return; Thread.sleep(200) }
        error("progress was not saved: ${m.userStore.read().progress}")
    }

    @Test
    fun externalPlaybackSavesWatchedProgress() {
        val file = System.getenv("PLAYBACK_TEST_FILE")?.let(::File)?.takeIf { it.exists() } ?: return
        if (MpvPlayer.findExecutable() == null) return
        val m = model(file, embedded = false)
        m.start(choice(file), link(file))
        waitForProgress(m)
        assertTrue(m.userStore.read().history.any { it.card.name == "Show" })
    }

    @Test
    fun embeddedPlaybackAttachesToWindowAndSavesProgress() {
        val file = System.getenv("PLAYBACK_TEST_FILE")?.let(::File)?.takeIf { it.exists() } ?: return
        if (MpvPlayer.findExecutable() == null || java.awt.GraphicsEnvironment.isHeadless()) return
        val m = model(file, embedded = true)
        val canvas = Canvas().apply { preferredSize = Dimension(640, 360) }
        var frame: JFrame? = null
        SwingUtilities.invokeAndWait { frame = JFrame("player test").apply { add(canvas); pack(); isVisible = true } }
        try {
            m.start(choice(file), link(file))
            assertTrue(m.player != null, "player session not created")
            m.attachPlayer(Native.getComponentID(canvas))
            waitForProgress(m)
            val end = System.currentTimeMillis() + 5_000
            while (m.player != null && System.currentTimeMillis() < end) Thread.sleep(100)
            assertNull(m.player, "player screen should close when playback ends")
        } finally {
            SwingUtilities.invokeAndWait { frame?.dispose() }
        }
    }
}
