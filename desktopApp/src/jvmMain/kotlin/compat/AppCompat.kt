// Same-named classes the Android app exposes to plugins (com.lagradost.cloudstream3.*), re-implemented for desktop.
@file:Suppress("unused")

package com.lagradost.cloudstream3.plugins

import android.content.Context
import android.content.res.Resources

/** The Context-aware plugin base used by most community plugins. */
abstract class Plugin : BasePlugin() {
    @Throws(Throwable::class)
    open fun load(context: Context) {
        // Plugins that only implement the cross-platform load() are covered by this default
        load()
    }

    var resources: Resources? = null

    /** Settings UI hook; unused on desktop until plugin settings screens are supported. */
    var openSettings: ((context: Context) -> Unit)? = null
}
