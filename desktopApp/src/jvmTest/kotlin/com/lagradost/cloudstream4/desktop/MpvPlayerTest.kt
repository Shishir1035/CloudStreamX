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
        val args = MpvPlayer.arguments(link, listOf(SubtitleItem("en", "https://s/en.vtt", null)), "Title", 30)
        assertEquals(
            listOf("--force-media-title=Title", "--save-position-on-quit=no", "--ytdl=no", "--start=30", "--user-agent=UA", "--referrer=https://ref/",
                "--http-header-fields-append=Cookie: a=b,c", "--sub-file=https://s/en.vtt", "--", "https://v/x.m3u8"),
            args,
        )
    }

    @Test
    fun usesRefererFromHeadersWhenFieldIsEmpty() {
        val link = PlayLink("s", "n", "https://v/x.mpd", "", mapOf("Referer" to "https://movie-box.co/", "X-Token" to "a=1,b=2"), 1080, "DASH")
        val args = MpvPlayer.arguments(link, emptyList(), "T")
        assertEquals(true, "--referrer=https://movie-box.co/" in args)
        assertEquals(true, "--http-header-fields-append=X-Token: a=1,b=2" in args)
        assertEquals(false, args.any { it.startsWith("--http-header-fields-append=Referer") })
    }
}
