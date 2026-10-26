@file:Suppress("unused", "UNUSED_PARAMETER", "FunctionName")

package com.lagradost.cloudstream3

import android.content.Context
import com.lagradost.cloudstream3.utils.DataStore.getKeys
import com.lagradost.cloudstream3.utils.DataStore.getKey
import com.lagradost.cloudstream3.utils.DataStore.removeKey
import com.lagradost.cloudstream3.utils.DataStore.removeKeys
import com.lagradost.cloudstream3.utils.DataStore.setKey

/** Entry point plugins use for app-wide Context and key/value storage; the Android app calls this CloudStreamApp. */
class CloudStreamApp {
    companion object {
        @JvmStatic var context: Context? = null

        @JvmStatic fun <T : Any> getKeyClass(path: String, valueType: Class<T>): T? = context?.getKey(path, valueType)
        @JvmStatic fun <T : Any> setKeyClass(path: String, value: T) { context?.setKey(path, value) }
        @JvmStatic fun removeKeys(folder: String): Int? = context?.removeKeys(folder)
        @JvmStatic fun <T> setKey(path: String, value: T) { context?.setKey(path, value) }
        @JvmStatic fun <T> setKey(folder: String, path: String, value: T) { context?.setKey(folder, path, value) }
        @JvmStatic fun getKeys(folder: String): List<String>? = context?.getKeys(folder)
        @JvmStatic fun removeKey(folder: String, path: String) { context?.removeKey(folder, path) }
        @JvmStatic fun removeKey(path: String) { context?.removeKey(path) }

        inline fun <reified T : Any> getKey(path: String, defVal: T?): T? = context?.getKey(path, defVal)
        inline fun <reified T : Any> getKey(path: String): T? = context?.getKey(path)
        inline fun <reified T : Any> getKey(folder: String, path: String): T? = context?.getKey(folder, path)
        inline fun <reified T : Any> getKey(folder: String, path: String, defVal: T?): T? = context?.getKey(folder, path, defVal)
    }
}
