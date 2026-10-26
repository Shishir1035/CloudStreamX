@file:Suppress("unused")

package com.lagradost.cloudstream3

/** Plugins call these for user feedback; on desktop the UI layer can observe [toastListener]. */
object CommonActivity {
    @JvmStatic var toastListener: ((String) -> Unit)? = null

    @JvmStatic fun showToast(message: String?, duration: Int? = null) {
        message?.let { toastListener?.invoke(it) ?: System.err.println("Toast: $it") }
    }
}
