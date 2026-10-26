@file:Suppress("unused")

package com.lagradost.cloudstream3

import android.app.Activity

/** Plugins call these for user feedback; on desktop the UI layer can observe [toastListener]. */
object CommonActivity {
    @JvmStatic var toastListener: ((String) -> Unit)? = null

    /** The Android app's current activity; none exists on desktop, but extensions read the property. */
    var activity: Activity? = null

    fun showToast(message: String?, duration: Int? = null) {
        message?.let { toastListener?.invoke(it) ?: System.err.println("Toast: $it") }
    }
}
