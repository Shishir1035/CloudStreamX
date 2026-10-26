// Desktop stand-ins for android.* so Android-built plugins can load on a plain JVM.
// Only what plugins actually touch at load/run time is implemented; see tools/inspect-plugin.sh.
@file:Suppress("unused", "FunctionName")

package android.content

import android.content.res.Resources
import java.io.File

interface SharedPreferences {
    fun getAll(): Map<String, *>
    fun getString(key: String, defValue: String?): String?
    fun getStringSet(key: String, defValues: Set<String>?): Set<String>?
    fun getInt(key: String, defValue: Int): Int
    fun getLong(key: String, defValue: Long): Long
    fun getFloat(key: String, defValue: Float): Float
    fun getBoolean(key: String, defValue: Boolean): Boolean
    fun contains(key: String): Boolean
    fun edit(): Editor

    interface Editor {
        fun putString(key: String, value: String?): Editor
        fun putStringSet(key: String, values: Set<String>?): Editor
        fun putInt(key: String, value: Int): Editor
        fun putLong(key: String, value: Long): Editor
        fun putFloat(key: String, value: Float): Editor
        fun putBoolean(key: String, value: Boolean): Editor
        fun remove(key: String): Editor
        fun clear(): Editor
        fun commit(): Boolean
        fun apply()
    }
}

abstract class Context {
    abstract fun getSharedPreferences(name: String?, mode: Int): SharedPreferences
    abstract fun getFilesDir(): File
    abstract fun getCacheDir(): File
    abstract fun getPackageName(): String
    abstract fun getResources(): Resources
    open fun getApplicationContext(): Context = this
    open fun getString(resId: Int): String = getResources().getString(resId)
    /** Intents with ACTION_VIEW open the default browser; others are ignored. */
    open fun startActivity(intent: Intent) {
        if (intent.getAction() == Intent.ACTION_VIEW) intent.getData()?.toString()?.let { runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(it)) } }
    }
    open fun getClassLoader(): ClassLoader = javaClass.classLoader

    companion object {
        const val MODE_PRIVATE = 0
    }
}

open class ContextWrapper(private var base: Context?) : Context() {
    fun getBaseContext(): Context? = base
    protected open fun attachBaseContext(newBase: Context?) { base = newBase }
    private fun b() = base ?: error("No base context")
    override fun getSharedPreferences(name: String?, mode: Int) = b().getSharedPreferences(name, mode)
    override fun getFilesDir() = b().getFilesDir()
    override fun getCacheDir() = b().getCacheDir()
    override fun getPackageName() = b().getPackageName()
    override fun getResources() = b().getResources()
}
