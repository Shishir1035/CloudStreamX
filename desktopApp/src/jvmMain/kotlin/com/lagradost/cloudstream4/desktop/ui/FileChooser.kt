package com.lagradost.cloudstream4.desktop.ui

import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import javax.swing.SwingUtilities

/** Native open/save dialogs (blocking; safe to call from any thread). */
object FileChooser {
    fun open(title: String): File? = show(title, FileDialog.LOAD, null)

    fun save(title: String, suggestedName: String): File? = show(title, FileDialog.SAVE, suggestedName)

    private fun show(title: String, mode: Int, name: String?): File? {
        var result: File? = null
        val run = {
            val dialog = FileDialog(null as Frame?, title, mode).apply { name?.let { file = it }; isVisible = true }
            result = dialog.file?.let { File(dialog.directory, it) }
        }
        if (SwingUtilities.isEventDispatchThread()) run() else SwingUtilities.invokeAndWait(run)
        return result
    }
}
