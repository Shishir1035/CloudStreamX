@file:Suppress("unused")

package com.lagradost.cloudstream3.network

import okhttp3.Headers
import okhttp3.Interceptor
import okhttp3.Response

/**
 * The Android app solves Cloudflare challenges in a hidden WebView. Desktop has no such WebView yet, so this passes
 * requests through unchanged: sites without a Cloudflare challenge work, protected ones will still be refused.
 */
class CloudflareKiller : Interceptor {
    val savedCookies: MutableMap<String, Map<String, String>> = mutableMapOf()

    fun getCookieHeaders(url: String): Headers {
        val cookies = savedCookies[java.net.URI(url).host].orEmpty()
        return Headers.Builder().apply { if (cookies.isNotEmpty()) add("Cookie", cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }) }.build()
    }

    override fun intercept(chain: Interceptor.Chain): Response = chain.proceed(chain.request())

    companion object {
        const val TAG = "CloudflareKiller"

        fun parseCookieMap(cookie: String): Map<String, String> = cookie.split(";").associate {
            val split = it.split("=")
            (split.getOrNull(0)?.trim() ?: "") to (split.getOrNull(1)?.trim() ?: "")
        }.filter { it.key.isNotBlank() && it.value.isNotBlank() }
    }
}
