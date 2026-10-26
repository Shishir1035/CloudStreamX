@file:Suppress("unused", "FunctionName")

package android.content.res

/** Plugins that ship resources (requiresResources) are not supported on desktop; lookups return empty values. */
open class Resources {
    open fun getString(id: Int): String = ""
    open fun getIdentifier(name: String?, defType: String?, defPackage: String?): Int = 0
}
