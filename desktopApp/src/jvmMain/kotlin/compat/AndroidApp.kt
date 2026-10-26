@file:Suppress("unused", "FunctionName")

package android.app

import android.view.ContextThemeWrapper
import javax.swing.SwingUtilities

/** Extensions only keep references to the Activity (to show dialogs); there is no Android activity on desktop. */
open class Activity : ContextThemeWrapper() {
    open fun runOnUiThread(action: Runnable) { if (SwingUtilities.isEventDispatchThread()) action.run() else SwingUtilities.invokeLater(action) }
    open fun isFinishing(): Boolean = false
    open fun isDestroyed(): Boolean = false
}
