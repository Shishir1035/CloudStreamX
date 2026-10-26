package com.lagradost.cloudstream4.desktop.player

import com.sun.jna.Native
import java.awt.Canvas
import java.awt.Dimension
import java.io.File
import javax.swing.JFrame
import javax.swing.SwingUtilities
import kotlin.test.Test
import kotlin.test.assertTrue

/** Opens a real (briefly visible) window and lets mpv render into it; set EMBED_TEST_FILE to run. */
class EmbedProbeTest {
    @Test
    fun mpvRendersIntoAwtCanvas() {
        val file = System.getenv("EMBED_TEST_FILE")?.let(::File)?.takeIf { it.exists() } ?: return
        if (MpvPlayer.findExecutable() == null || java.awt.GraphicsEnvironment.isHeadless()) return
        val canvas = Canvas().apply { preferredSize = Dimension(640, 360) }
        var frame: JFrame? = null
        SwingUtilities.invokeAndWait { frame = JFrame("embed probe").apply { add(canvas); pack(); isVisible = true } }
        try {
            val wid = Native.getComponentID(canvas)
            assertTrue(wid != 0L, "no native window id")
            val link = com.lagradost.cloudstream4.desktop.catalog.PlayLink("t", "t", file.absolutePath, "", emptyMap(), 0, "VIDEO")
            MpvPlayer.extraArguments = listOf("--wid=$wid", "--ao=null")
            var maxPos = 0L
            val end = MpvPlayer.playTracked(link, emptyList(), "probe") { maxPos = maxOf(maxPos, it.positionMs) }
            assertTrue(end.durationMs > 5000 && end.positionMs > 3000, "embedded playback did not progress: $end")
        } finally {
            MpvPlayer.extraArguments = emptyList()
            SwingUtilities.invokeAndWait { frame?.dispose() }
        }
    }
}
