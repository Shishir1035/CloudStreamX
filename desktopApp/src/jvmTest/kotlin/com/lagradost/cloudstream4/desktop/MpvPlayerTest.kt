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
            listOf("--force-media-title=Title", "--save-position-on-quit=no", "--start=30", "--user-agent=UA", "--referrer=https://ref/",
                "--http-header-fields=Cookie: a=b\\,c", "--sub-file=https://s/en.vtt", "--", "https://v/x.m3u8"),
            args,
        )
    }
}
