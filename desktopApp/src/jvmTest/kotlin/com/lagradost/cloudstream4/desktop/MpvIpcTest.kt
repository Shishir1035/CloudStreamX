package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream4.desktop.catalog.PlayLink
import com.lagradost.cloudstream4.desktop.player.MpvPlayer
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** Real mpv, headless: set MPV_TEST_FILE to a short local video. Skipped when unset or mpv is missing. */
class MpvIpcTest {
    @Test
    fun controlSocketGoesToThePrivateRuntimeFolder() {
        if (System.getProperty("os.name").startsWith("Windows")) return
        val private = kotlin.io.path.createTempDirectory("run").toFile()
        val a = com.lagradost.cloudstream4.desktop.player.MpvIpc.newPipePath(private.path)
        val b = com.lagradost.cloudstream4.desktop.player.MpvIpc.newPipePath(private.path)
        assertTrue(File(a).parentFile == private && a != b, "$a $b")
        // Unix socket paths are limited to about 107 bytes
        assertTrue(com.lagradost.cloudstream4.desktop.player.MpvIpc.newPipePath("/run/user/1000").length < 100)
        assertTrue(File(com.lagradost.cloudstream4.desktop.player.MpvIpc.newPipePath("/no/such/dir")).parentFile == File(System.getProperty("java.io.tmpdir")))
    }

    @Test
    fun reportsPositionAndDurationFromMpv() {
        val file = System.getenv("MPV_TEST_FILE")?.let(::File)?.takeIf { it.exists() } ?: return
        if (MpvPlayer.findExecutable() == null) return
        MpvPlayer.extraArguments = listOf("--vo=null", "--ao=null", "--no-terminal")
        try {
            val updates = mutableListOf<Long>()
            val link = PlayLink("t", "t", file.absolutePath, "", emptyMap(), 0, "VIDEO")
            val end = MpvPlayer.playTracked(link, emptyList(), "test") { updates += it.positionMs }
            assertTrue(end.durationMs in 5_000..7_000, "duration was ${end.durationMs}")
            assertTrue(end.positionMs >= 4_000, "final position was ${end.positionMs}")
            assertTrue(updates.isNotEmpty(), "no progress updates received")
        } finally {
            MpvPlayer.extraArguments = emptyList()
        }
    }
}
