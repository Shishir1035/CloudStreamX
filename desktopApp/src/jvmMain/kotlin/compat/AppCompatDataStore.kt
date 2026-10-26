@file:OptIn(com.lagradost.cloudstream3.InternalAPI::class)
@file:Suppress("unused")

package com.lagradost.cloudstream3.utils

import android.content.Context
import android.content.SharedPreferences
import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream3.utils.AppUtils.toJsonLiteral

private const val PREFERENCES_NAME = "rebuild_preference"

/** Key/value helpers with the same names and JSON-in-SharedPreferences format as the Android app. */
object DataStore {
    fun Context.getSharedPrefs(): SharedPreferences = getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun getFolderName(folder: String, path: String): String = "$folder/$path"

    fun Context.getKeys(folder: String): List<String> {
        val fixed = folder.trimEnd('/') + "/"
        return getSharedPrefs().getAll().keys.filter { it.startsWith(fixed) }
    }

    fun Context.removeKey(folder: String, path: String) = removeKey(getFolderName(folder, path))

    fun Context.containsKey(folder: String, path: String): Boolean = containsKey(getFolderName(folder, path))

    fun Context.containsKey(path: String): Boolean = getSharedPrefs().contains(path)

    fun Context.removeKey(path: String) {
        getSharedPrefs().takeIf { it.contains(path) }?.edit()?.remove(path)?.apply()
    }

    fun Context.removeKeys(folder: String): Int {
        val keys = getKeys("$folder/")
        getSharedPrefs().edit().also { e -> keys.forEach { e.remove(it) } }.apply()
        return keys.size
    }

    fun <T> Context.setKey(path: String, value: T) {
        getSharedPrefs().edit().putString(path, value?.toJsonLiteral()).apply()
    }

    fun <T> Context.setKey(folder: String, path: String, value: T) = setKey(getFolderName(folder, path), value)

    fun <T : Any> Context.getKey(path: String, valueType: Class<T>): T? = try {
        parseJson(getSharedPrefs().getString(path, null) ?: return null, valueType.kotlin)
    } catch (_: Exception) {
        null
    }

    fun <T : Any> String.toKotlinObject(valueType: Class<T>): T = parseJson(this, valueType.kotlin)

    inline fun <reified T : Any> Context.getKey(path: String, defVal: T?): T? = try {
        val json = getSharedPrefs().getString(path, null) ?: return defVal
        parseJson<T>(json)
    } catch (_: Exception) {
        null
    }

    inline fun <reified T : Any> Context.getKey(path: String): T? = getKey(path, null)
    inline fun <reified T : Any> Context.getKey(folder: String, path: String): T? = getKey(getFolderName(folder, path), null)
    inline fun <reified T : Any> Context.getKey(folder: String, path: String, defVal: T?): T? = getKey(getFolderName(folder, path), defVal) ?: defVal
}
