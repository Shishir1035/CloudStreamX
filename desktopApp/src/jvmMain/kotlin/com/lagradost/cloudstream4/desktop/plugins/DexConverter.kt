package com.lagradost.cloudstream4.desktop.plugins

import com.googlecode.d2j.dex.Dex2jar
import java.io.File
import java.util.zip.ZipFile

/** Turns the Dalvik bytecode inside a `.cs3` plugin into a plain JVM jar, cached next to the plugin. */
object DexConverter {
    private const val CONVERTER_VERSION = 3

    private fun sha256(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input -> val buf = ByteArray(8192); while (true) { val n = input.read(buf); if (n < 0) break; digest.update(buf, 0, n) } }
        return digest.digest().take(8).joinToString("") { "%02x".format(it) }
    }

    /** Returns the converted jar, reusing the cache while the `.cs3` file has not changed. */
    fun toJar(cs3: File, cacheDir: File): File {
        cacheDir.mkdirs()
        // CONVERTER_VERSION changes whenever the translation options do, so old cached jars are not reused
        val jar = File(cacheDir, "${cs3.nameWithoutExtension}-v$CONVERTER_VERSION-${sha256(cs3)}.jar")
        if (jar.exists()) return jar
        val dex = ZipFile(cs3).use { zip ->
            val entry = zip.getEntry("classes.dex") ?: error("No classes.dex in ${cs3.name}")
            zip.getInputStream(entry).use { it.readBytes() }
        }
        // Write to a temp name first so a crash never leaves a half-written jar that looks cached
        val tmp = File(cacheDir, "${jar.name}.tmp")
        // Keep names exactly as compiled: Kotlin uses "-" in names (e.g. Result.constructor-impl) and renaming breaks those calls
        Dex2jar.from(dex).skipDebug().dontSanitizeNames(true).to(tmp.toPath())
        LocalClassFixer.fix(tmp)
        tmp.renameTo(jar)
        return jar
    }
}
