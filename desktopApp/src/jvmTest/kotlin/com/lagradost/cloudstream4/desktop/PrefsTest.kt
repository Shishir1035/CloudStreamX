package com.lagradost.cloudstream4.desktop

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals

class PrefsTest {
    @Test
    fun typedValuesDefaultsAndPersistence() {
        val file = File(createTempDirectory("pf").toFile(), "s.json")
        val p = Prefs(file)
        assertEquals(true, p[Settings.ShowRating])
        assertEquals(1.0f, p[Settings.PosterScale])
        p[Settings.ShowRating] = false; p[Settings.PosterScale] = 1.4f; p[Settings.ParallelDownloads] = 4; p[Settings.PreferredSubtitleLang] = "eng"
        val again = Prefs(file)
        assertEquals(false, again[Settings.ShowRating])
        assertEquals(1.4f, again[Settings.PosterScale])
        assertEquals(4, again[Settings.ParallelDownloads])
        assertEquals("eng", again[Settings.PreferredSubtitleLang])
        again.reset(Settings.ShowRating)
        assertEquals(true, again[Settings.ShowRating])
    }
}
