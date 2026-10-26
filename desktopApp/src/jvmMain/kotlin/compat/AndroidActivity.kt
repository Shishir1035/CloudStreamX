@file:Suppress("unused", "FunctionName")

package android.view

import android.content.Context
import android.content.ContextWrapper

/** Base of Activity; carries no theme on desktop. */
open class ContextThemeWrapper : ContextWrapper(null)
