package com.lagradost.cloudstream4.desktop.compat

import android.content.SharedPreferences
import android.content.res.Resources
import androidx.appcompat.app.AppCompatActivity
import com.lagradost.cloudstream4.desktop.AppDirs
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** SharedPreferences persisted as one JSON file; the whole map lives in memory and is rewritten atomically on change. */
class JsonSharedPreferences(private val file: File) : SharedPreferences {
    private val json = Json { prettyPrint = true }
    private val data = LinkedHashMap<String, JsonElement>().apply {
        runCatching { (json.parseToJsonElement(file.readText()) as JsonObject).forEach { (k, v) -> put(k, v) } }
    }

    private fun prim(key: String) = data[key] as? JsonPrimitive

    @Synchronized override fun getAll(): Map<String, *> = data.mapValues { (_, v) ->
        when (v) {
            is JsonArray -> v.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.toSet()
            is JsonPrimitive -> if (v.isString) v.content else v.booleanOrNull ?: v.longOrNull ?: v.doubleOrNull
            else -> null
        }
    }
    @Synchronized override fun getString(key: String, defValue: String?) = prim(key)?.contentOrNull ?: defValue
    @Synchronized override fun getStringSet(key: String, defValues: Set<String>?) =
        (data[key] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }?.toSet() ?: defValues
    @Synchronized override fun getInt(key: String, defValue: Int) = prim(key)?.longOrNull?.toInt() ?: defValue
    @Synchronized override fun getLong(key: String, defValue: Long) = prim(key)?.longOrNull ?: defValue
    @Synchronized override fun getFloat(key: String, defValue: Float) = prim(key)?.doubleOrNull?.toFloat() ?: defValue
    @Synchronized override fun getBoolean(key: String, defValue: Boolean) = prim(key)?.booleanOrNull ?: defValue
    @Synchronized override fun contains(key: String) = key in data

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        private val puts = LinkedHashMap<String, JsonElement?>() // null value = remove
        private var clear = false
        private fun put(key: String, value: JsonElement?) = apply { puts[key] = value }
        override fun putString(key: String, value: String?) = put(key, value?.let(::JsonPrimitive))
        override fun putStringSet(key: String, values: Set<String>?) = put(key, values?.let { JsonArray(it.map(::JsonPrimitive)) })
        override fun putInt(key: String, value: Int) = put(key, JsonPrimitive(value))
        override fun putLong(key: String, value: Long) = put(key, JsonPrimitive(value))
        override fun putFloat(key: String, value: Float) = put(key, JsonPrimitive(value))
        override fun putBoolean(key: String, value: Boolean) = put(key, JsonPrimitive(value))
        override fun remove(key: String) = put(key, null)
        override fun clear() = apply { clear = true }
        override fun commit(): Boolean = synchronized(this@JsonSharedPreferences) {
            if (clear) data.clear()
            puts.forEach { (k, v) -> if (v == null) data.remove(k) else data[k] = v }
            runCatching { save() }.isSuccess
        }
        override fun apply() { commit() }
    }

    private fun save() {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp").apply { writeText(json.encodeToString(JsonObject.serializer(), JsonObject(data))) }
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

/** The Context handed to plugins (an Activity too, since many extensions cast it): prefs, files and cache map onto the app's data folders. */
class DesktopContext(private val prefsDir: File = File(AppDirs.configDir, "prefs")) : AppCompatActivity() {
    private val prefs = HashMap<String, JsonSharedPreferences>()
    private val resources = Resources()

    @Synchronized override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences =
        prefs.getOrPut(name ?: "default") { JsonSharedPreferences(File(prefsDir, "${name ?: "default"}.json")) }
    override fun getFilesDir(): File = AppDirs.dataDir
    override fun getCacheDir(): File = File(AppDirs.dataDir, "cache").apply { mkdirs() }
    override fun getPackageName(): String = "com.lagradost.cloudstream3"
    override fun getResources(): Resources = resources
}
