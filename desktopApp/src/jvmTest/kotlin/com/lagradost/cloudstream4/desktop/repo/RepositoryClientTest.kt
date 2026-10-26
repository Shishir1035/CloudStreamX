package com.lagradost.cloudstream4.desktop.repo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RepositoryClientTest {
    private val none: (String) -> String? = { null }

    @Test
    fun resolvesUrlsAndSchemes() {
        assertEquals("https://a.b/repo.json", RepositoryClient.resolveRepoUrl(" https://a.b/repo.json ", none))
        assertEquals("https://a.b/repo.json", RepositoryClient.resolveRepoUrl("cloudstreamrepo://a.b/repo.json", none))
        assertEquals("https://a.b/repo.json", RepositoryClient.resolveRepoUrl("https://cs.repo/?a.b/repo.json", none))
        assertNull(RepositoryClient.resolveRepoUrl("not a url!!", none))
    }

    @Test
    fun resolvesShortcodesViaRedirect() {
        val seen = mutableListOf<String>()
        val redirect: (String) -> String? = { seen += it; "https://x.y/repo.json" }
        assertEquals("https://x.y/repo.json", RepositoryClient.resolveRepoUrl("abc", redirect))
        assertEquals("https://x.y/repo.json", RepositoryClient.resolveRepoUrl("!abc", redirect))
        assertEquals(listOf("https://cutt.ly/abc", "https://py.md/abc"), seen)
        assertNull(RepositoryClient.resolveRepoUrl("abc") { "https://cutt.ly/404" })
    }

    @Test
    fun readsOfficialRepository() {
        val repo = RepositoryData("official", "https://raw.githubusercontent.com/recloudstream/extensions/refs/heads/master/repo.json")
        val plugins = RepositoryClient.listPlugins(repo)
        assertTrue(plugins.any { it.plugin.internalName == "YoutubeProvider" }, "got ${plugins.map { it.plugin.internalName }}")
        assertTrue(plugins.all { it.plugin.url.endsWith(".cs3") })
    }
}
