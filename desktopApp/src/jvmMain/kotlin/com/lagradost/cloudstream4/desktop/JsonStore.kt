package com.lagradost.cloudstream4.desktop

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** A single value persisted as pretty JSON; writes are atomic so a crash never corrupts user data. */
class JsonStore<T>(private val file: File, private val serializer: KSerializer<T>, private val default: () -> T) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    @Synchronized
    fun read(): T = runCatching { json.decodeFromString(serializer, file.readText()) }.getOrElse { default() }

    @Synchronized
    fun write(value: T) {
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp").apply { writeText(json.encodeToString(serializer, value)) }
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    @Synchronized
    fun update(transform: (T) -> T): T = transform(read()).also(::write)
}
