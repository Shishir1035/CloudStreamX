package com.lagradost.cloudstream3

import com.lagradost.cloudstream3.utils.extractorApis
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue

/** Proves the provider core (HTTP + HTML parsing + extractor registry) runs on a plain desktop JVM. */
class DesktopSmokeTest {
    @Test
    fun extractorRegistryLoads() {
        assertTrue(extractorApis.size > 50, "expected many built-in extractors, got ${extractorApis.size}")
    }

    @Test
    fun httpAndHtmlParsingWork() = runBlocking {
        val res = app.get("https://example.com")
        assertTrue(res.isSuccessful)
        val title = res.document.title()
        assertTrue(title.contains("Example"), "title=$title")
    }
}
