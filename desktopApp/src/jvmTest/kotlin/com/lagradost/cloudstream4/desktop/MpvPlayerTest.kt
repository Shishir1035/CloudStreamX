package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream4.desktop.catalog.PlayLink
import com.lagradost.cloudstream4.desktop.catalog.SubtitleItem
import com.lagradost.cloudstream4.desktop.player.MpvPlayer
import kotlin.test.Test
import kotlin.test.assertEquals

class MpvPlayerTest {
    @Test
    fun forwardsRefererHeadersAndSubtitles() {
        val link = PlayLink("s", "n", "https://v/x.m3u8", "https://ref/", mapOf("User-Agent" to "UA", "Cookie" to "a=b,c"), 1080, "M3U8")
        val args = MpvPlayer.arguments(link, "Title", 30)
        assertEquals(
            listOf("--force-media-title=Title", "--save-position-on-quit=no", "--ytdl=no", "--term-status-msg=", "--msg-level=all=warn", "--network-timeout=15", "--start=30", "--user-agent=UA", "--referrer=https://ref/",
                "--http-header-fields-append=Cookie: a=b,c", "--", "https://v/x.m3u8"),
            args,
        )
    }

    @Test
    fun usesRefererFromHeadersWhenFieldIsEmpty() {
        val link = PlayLink("s", "n", "https://v/x.mpd", "", mapOf("Referer" to "https://movie-box.co/", "X-Token" to "a=1,b=2"), 1080, "DASH")
        val args = MpvPlayer.arguments(link, "T")
        assertEquals(true, "--referrer=https://movie-box.co/" in args)
        assertEquals(true, "--http-header-fields-append=X-Token: a=1,b=2" in args)
        assertEquals(false, args.any { it.startsWith("--http-header-fields-append=Referer") })
    }

    @Test
    fun onlyNetworkStreamsFromProvidersReachThePlayer() {
        val isStream = com.lagradost.cloudstream4.desktop.catalog.Catalog::isStreamUrl
        listOf("https://v/x.m3u8", "HTTP://v/x.mp4", " https://v/x ", "rtmp://v/live", "rtsp://cam/1").forEach { assertEquals(true, isStream(it), it) }
        listOf("file:///etc/passwd", "/etc/passwd", "edl://x", "lavfi://testsrc", "av://v4l2:/dev/video0", "--script=/tmp/x.lua", "javascript:alert(1)", "").forEach { assertEquals(false, isStream(it), it) }
        assertEquals(true, runCatching { MpvPlayer.playUrl("file:///etc/passwd", "Trailer") }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test
    fun subtitlesAreCappedAndPreferredFirst() {
        val subs = (1..40).map { SubtitleItem(if (it == 7) "Spanish" else if (it == 20) "English" else "Lang$it", "https://s/$it", null) } + SubtitleItem("English", "https://s/20", null)
        val chosen = MpvPlayer.chooseSubtitles(subs, preferred = "spa")
        assertEquals(12, chosen.size)
        assertEquals("Spanish", chosen[0].lang)
        assertEquals("English", chosen[1].lang)
        assertEquals(chosen.size, chosen.map { it.url }.distinct().size)
    }

    @Test
    fun prefersMpvShippedWithTheApp() {
        val home = kotlin.io.path.createTempDirectory("app").toFile()
        val exe = java.io.File(home, "mpv/" + if (System.getProperty("os.name").startsWith("Windows")) "mpv.exe" else "mpv").apply { parentFile.mkdirs(); writeText("x") }
        System.setProperty("cloudstream.home", home.absolutePath)
        try {
            assertEquals(exe.absolutePath, MpvPlayer.findExecutable())
        } finally {
            System.clearProperty("cloudstream.home")
        }
    }
}
