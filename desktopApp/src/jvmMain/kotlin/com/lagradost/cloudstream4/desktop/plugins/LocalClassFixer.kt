package com.lagradost.cloudstream4.desktop.plugins

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.tree.ClassNode
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * dex2jar records classes declared inside a function (Kotlin "local classes", named Outer$function$Name) as if they
 * were ordinary member classes of Outer, and drops their EnclosingMethod record. Kotlin reflection then cannot find
 * them ("Unresolved class"), which breaks Jackson parsing into such classes, e.g. MegaRepo's repository list.
 * This rewrites those records the way the Kotlin compiler originally wrote them.
 */
object LocalClassFixer {
    /** Fixes [jar] in place; returns how many classes were corrected. */
    fun fix(jar: File): Int {
        var fixed = 0
        val tmp = File(jar.path + ".fix")
        ZipFile(jar).use { zin ->
            // Method names per class, to restore which function a local class belongs to
            val methods = HashMap<String, List<Pair<String, String>>>()
            for (entry in zin.entries()) if (entry.name.endsWith(".class")) {
                val node = ClassNode().also { ClassReader(zin.getInputStream(entry).use { it.readBytes() }).accept(it, ClassReader.SKIP_CODE) }
                methods[node.name] = node.methods.map { it.name to it.desc }
            }
            ZipOutputStream(tmp.outputStream().buffered()).use { zout ->
                for (entry in zin.entries()) {
                    var bytes = zin.getInputStream(entry).use { it.readBytes() }
                    if (entry.name.endsWith(".class")) fixClass(bytes) { owner -> methods[owner].orEmpty() }?.let { bytes = it; fixed++ }
                    zout.putNextEntry(ZipEntry(entry.name)); zout.write(bytes); zout.closeEntry()
                }
            }
        }
        if (fixed > 0) tmp.copyTo(jar, overwrite = true)
        tmp.delete()
        return fixed
    }

    /** Returns rewritten bytes, or null when the class needs no change. */
    internal fun fixClass(bytes: ByteArray, methodsOf: (String) -> List<Pair<String, String>> = { emptyList() }): ByteArray? {
        val node = ClassNode().also { ClassReader(bytes).accept(it, 0) }
        var changed = false
        for (inner in node.innerClasses) {
            val outer = inner.outerName ?: continue
            val simple = inner.innerName ?: continue
            // A real member class is named Outer$Simple; anything else under Outer is local to one of its functions
            if (inner.name == "$outer$$simple") continue
            inner.outerName = null
            if (inner.name == node.name && node.outerClass == null) {
                node.outerClass = outer
                // Kotlin names a function's local class Outer$function$Name; Kotlin reflection identifies it by that
                // function, so record it (only when it really exists, or Java reflection would reject the class)
                val function = inner.name.removePrefix("$outer$").removeSuffix("$$simple").substringBefore('$')
                methodsOf(outer).firstOrNull { it.first == function }?.let { (name, desc) -> node.outerMethod = name; node.outerMethodDesc = desc }
            }
            changed = true
        }
        if (!changed) return null
        return ClassWriter(0).also { node.accept(it) }.toByteArray()
    }
}
