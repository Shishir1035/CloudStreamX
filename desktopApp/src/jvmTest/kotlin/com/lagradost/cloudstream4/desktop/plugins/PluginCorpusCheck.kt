package com.lagradost.cloudstream4.desktop.plugins

import com.lagradost.cloudstream4.desktop.compat.DesktopContext
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test

/**
 * Compatibility survey, not a pass/fail test. Loading a plugin RUNS its code, so only point this at
 * plugins you trust: set CS3_CORPUS=<dir of .cs3 files> and it loads each, printing which fail and the
 * missing class/method behind each failure. Does nothing when the variable is unset.
 */
class PluginCorpusCheck {
    @Test
    fun survey() {
        val dir = System.getenv("CS3_CORPUS")?.let(::File)?.takeIf { it.isDirectory } ?: return
        val work = createTempDirectory("corpus").toFile()
        val loader = DesktopPluginLoader(File(work, "cache"), DesktopContext(File(work, "prefs")))
        val failures = sortedMapOf<String, MutableList<String>>()
        val files = dir.listFiles { f -> f.extension == "cs3" }!!.sortedBy { it.name }
        for (f in files) {
            runCatching { loader.load(f) }.onFailure {
                var root: Throwable = it
                while (root.cause != null && root.cause !== root) root = root.cause!!
                failures.getOrPut("${root.javaClass.simpleName}: ${root.message}") { mutableListOf() } += f.nameWithoutExtension
            }
        }
        println("CORPUS ${files.size - failures.values.sumOf { it.size }}/${files.size} loaded")
        failures.forEach { (why, names) -> println("CORPUS FAIL x${names.size} $why  <- ${names.take(4)}") }
    }
}
