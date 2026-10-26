@file:Suppress("unused")

package com.lagradost.cloudstream3.ui.settings.extensions

/** Same-shaped holder as the Android app's repository record; meta-extensions (e.g. repo bundles) refer to it. */
data class RepositoryData(
    val iconUrl: String?,
    val name: String,
    val url: String,
    val description: String? = null,
) {
    constructor(name: String, url: String) : this(null, name, url, null)
}
