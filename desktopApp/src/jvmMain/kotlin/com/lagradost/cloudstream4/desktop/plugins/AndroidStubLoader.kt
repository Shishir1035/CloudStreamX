package com.lagradost.cloudstream4.desktop.plugins

import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes

/**
 * Supplies empty stand-ins for Android UI classes (views, fragments, dialogs...) that extensions mention but only
 * touch from their settings screens. This lets the extension load; any call that really needs one of these classes
 * fails at that call with a clear NoSuchMethodError instead of preventing the whole extension from loading.
 * Classes we implement for real (Context, Uri, Base64...) are found in the app loader first and never stubbed.
 */
class AndroidStubLoader(parent: ClassLoader) : ClassLoader(parent) {
    override fun findClass(name: String): Class<*> {
        if (!name.startsWith("android.") && !name.startsWith("androidx.") && !name.startsWith("com.google.android.")) throw ClassNotFoundException(name)
        val bytes = generate(name.replace('.', '/'))
        return defineClass(name, bytes, 0, bytes.size)
    }

    private fun generate(internal: String): ByteArray {
        val iface = isInterface(internal)
        val cw = ClassWriter(0)
        val access = Opcodes.ACC_PUBLIC or if (iface) Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT else 0
        val superName = if (iface) "java/lang/Object" else superOf(internal)
        cw.visit(Opcodes.V11, access, internal, null, superName, null)
        if (!iface) cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null).apply {
            visitCode(); visitVarInsn(Opcodes.ALOAD, 0); visitMethodInsn(Opcodes.INVOKESPECIAL, superName, "<init>", "()V", false)
            visitInsn(Opcodes.RETURN); visitMaxs(1, 1); visitEnd()
        }
        cw.visitEnd()
        return cw.toByteArray()
    }

    private fun isInterface(n: String): Boolean {
        val inner = n.substringAfterLast('/').substringAfterLast('$')
        return n in INTERFACES || inner.matches(Regex("On\\w*Listener")) || inner.endsWith("Callback") || inner.endsWith("Watcher") || inner.endsWith("Observer")
    }

    /** Known superclasses so assignability checks between stubs behave like the real hierarchy. */
    private fun superOf(n: String): String = when {
        n in SUPERS -> SUPERS.getValue(n)
        n.endsWith("\$LayoutParams") -> if (n.startsWith("android/view/ViewGroup\$")) "java/lang/Object" else "android/view/ViewGroup\$LayoutParams"
        n.startsWith("android/widget/") && n.substringAfterLast('/') in VIEW_GROUPS -> "android/view/ViewGroup"
        n.startsWith("android/widget/") -> "android/view/View"
        else -> "java/lang/Object"
    }

    companion object {
        private val INTERFACES = setOf("android/animation/TimeInterpolator", "android/view/animation/Interpolator", "android/content/DialogInterface", "android/os/Parcelable", "android/text/Spannable", "android/text/Editable", "android/text/TextWatcher")
        private val VIEW_GROUPS = setOf("LinearLayout", "FrameLayout", "RelativeLayout", "ScrollView", "HorizontalScrollView", "GridLayout", "TableLayout", "RadioGroup", "ListView", "GridView", "AbsoluteLayout", "TableRow")
        private val SUPERS = mapOf(
            "android/view/ViewGroup" to "android/view/View",
            "android/widget/TextView" to "android/view/View",
            "android/widget/Button" to "android/widget/TextView",
            "android/widget/CompoundButton" to "android/widget/Button",
            "android/widget/CheckBox" to "android/widget/CompoundButton",
            "android/widget/Switch" to "android/widget/CompoundButton",
            "android/widget/ImageView" to "android/view/View",
            "android/widget/ImageButton" to "android/widget/ImageView",
            "android/widget/EditText" to "android/widget/TextView",
            "android/widget/ProgressBar" to "android/view/View",
            "android/webkit/WebView" to "android/view/ViewGroup",
            "android/graphics/drawable/ColorDrawable" to "android/graphics/drawable/Drawable",
            "android/graphics/drawable/GradientDrawable" to "android/graphics/drawable/Drawable",
            "android/graphics/drawable/BitmapDrawable" to "android/graphics/drawable/Drawable",
            "androidx/fragment/app/DialogFragment" to "androidx/fragment/app/Fragment",
            "androidx/appcompat/app/AppCompatDialogFragment" to "androidx/fragment/app/DialogFragment",
            "com/google/android/material/bottomsheet/BottomSheetDialogFragment" to "androidx/appcompat/app/AppCompatDialogFragment",
            "androidx/appcompat/app/AlertDialog" to "android/app/Dialog",
            "androidx/appcompat/app/AppCompatDialog" to "android/app/Dialog",
        )
    }
}
