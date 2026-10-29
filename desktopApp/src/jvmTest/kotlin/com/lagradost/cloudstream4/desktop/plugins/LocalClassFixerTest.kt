package com.lagradost.cloudstream4.desktop.plugins

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.tree.ClassNode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LocalClassFixerTest {
    private fun sampleWithLocalClass(): Class<*> {
        data class Local(val x: Int)
        return Local::class.java
    }

    @Test
    fun restoresLocalClassRecordsThatDex2jarBreaks() {
        val cls = sampleWithLocalClass()
        val original = ClassNode().also { ClassReader(cls.name).accept(it, 0) }
        val outer = original.outerClass
        // Simulate dex2jar: mark as a member of the outer class and drop EnclosingMethod
        val broken = ClassNode().also { ClassReader(cls.name).accept(it, 0) }.apply {
            innerClasses.first { it.name == name }.outerName = outer
            outerClass = null; outerMethod = null; outerMethodDesc = null
        }
        val brokenBytes = ClassWriter(0).also { broken.accept(it) }.toByteArray()
        val methods = ClassNode().also { ClassReader(outer.replace('/', '.')).accept(it, ClassReader.SKIP_CODE) }.methods.map { it.name to it.desc }
        val fixed = ClassNode().also { ClassReader(LocalClassFixer.fixClass(brokenBytes) { methods }!!).accept(it, 0) }
        assertNull(fixed.innerClasses.first { it.name == fixed.name }.outerName)
        assertEquals(outer, fixed.outerClass)
        assertEquals(original.outerMethod, fixed.outerMethod)
        assertEquals(original.outerMethodDesc, fixed.outerMethodDesc)
        // Ordinary member classes are left alone
        assertNull(LocalClassFixer.fixClass(ClassReader(LocalClassFixer::class.java.name).let { r -> ByteArray(0).let { r.b } }))
    }
}
