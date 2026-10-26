package com.lagradost.cloudstream4.desktop.plugins

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.lang.invoke.MethodType
import kotlin.test.Test

/**
 * Static compatibility report: given refs.json (every android/androidx/cloudstream3 member an extension's bytecode
 * references, produced with javap), lists the ones the desktop app cannot satisfy. Runs no extension code.
 * Set COMPAT_REFS=<refs.json>.
 */
class CompatGapReport {
    @Test
    fun report() {
        val file = System.getenv("COMPAT_REFS")?.let(::File)?.takeIf { it.exists() } ?: return
        val data = Json.parseToJsonElement(file.readText()) as JsonObject
        val loader = javaClass.classLoader
        val missingByOwner = sortedMapOf<String, MutableSet<String>>()
        val users = HashMap<String, MutableSet<String>>()
        for ((plugin, list) in data) for (e in list.jsonArray) {
            val (kind, owner, name, desc) = (e as JsonArray).map { it.jsonPrimitive.content }
            val cls = runCatching { Class.forName(owner.replace('/', '.'), false, loader) }.getOrNull()
            val problem = when {
                cls == null -> "(class missing)"
                kind == "Class" -> null
                kind == "Field" -> name.takeIf { n -> cls.fields.none { it.name == n } && cls.declaredFields.none { it.name == n } && !hasProperty(cls, n) }?.let { "field $it" }
                name == "<init>" -> runCatching { MethodType.fromMethodDescriptorString(desc, loader).parameterList().toTypedArray<Class<*>>().let { cls.getDeclaredConstructor(*it) } }.exceptionOrNull()?.let { "constructor $desc" }
                else -> runCatching {
                    val params = MethodType.fromMethodDescriptorString(desc, loader).parameterList().toTypedArray<Class<*>>()
                    generateSequence(cls as Class<*>?) { it.superclass }.plus(cls.interfaces.toList()).any { c -> runCatching { c!!.getDeclaredMethod(name, *params) }.isSuccess } || runCatching { cls.getMethod(name, *params) }.isSuccess
                }.getOrDefault(false).let { found -> if (found) null else "method $name$desc" }
            }
            if (problem != null) { missingByOwner.getOrPut(owner) { sortedSetOf() } += problem; users.getOrPut(owner) { sortedSetOf() } += plugin }
        }
        println("GAP ${missingByOwner.size} classes with missing members")
        for ((owner, probs) in missingByOwner) println("GAP $owner  <- ${users[owner]}\n      ${probs.joinToString("\n      ")}")
    }

    private fun hasProperty(cls: Class<*>, n: String) = runCatching { cls.getDeclaredField(n) }.isSuccess
}
