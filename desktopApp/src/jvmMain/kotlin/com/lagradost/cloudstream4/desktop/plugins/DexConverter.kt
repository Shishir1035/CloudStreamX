package com.lagradost.cloudstream4.desktop.plugins

import com.googlecode.d2j.dex.Dex2jar
import java.io.File
import java.util.zip.ZipFile

/** Turns the Dalvik bytecode inside a `.cs3` plugin into a plain JVM jar, cached next to the plugin. */
object DexConverter {
    /** Returns the converted jar, reusing the cache while the `.cs3` file has not changed. */
    fun toJar(cs3: File, cacheDir: File): File {
        cacheDir.mkdirs()
        val jar = File(cacheDir, "${cs3.nameWithoutExtension}-${cs3.length()}-${cs3.lastModified()}.jar")
        if (jar.exists()) return jar
        val dex = ZipFile(cs3).use { zip ->
            val entry = zip.getEntry("classes.dex") ?: error("No classes.dex in ${cs3.name}")
            zip.getInputStream(entry).use { it.readBytes() }
        }
        // Write to a temp name first so a crash never leaves a half-written jar that looks cached
        val tmp = File(cacheDir, "${jar.name}.tmp")
        Dex2jar.from(dex).skipDebug().to(tmp.toPath())
        tmp.renameTo(jar)
        return jar
    }
}
