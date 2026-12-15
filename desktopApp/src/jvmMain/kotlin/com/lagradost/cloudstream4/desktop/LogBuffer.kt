package com.lagradost.cloudstream4.desktop

import java.io.OutputStream
import java.io.PrintStream

/** Keeps the most recent console output (extension and app logging) so it can be shown and copied from Settings. */
object LogBuffer {
    private const val MAX_LINES = 3000
    private val lines = ArrayDeque<String>()
    @Volatile private var installed = false

    /** Mirrors System.out/err into the buffer while still printing to the real console. */
    @Synchronized fun install() {
        if (installed) return
        installed = true
        System.setOut(tee(System.out)); System.setErr(tee(System.err))
    }

    @Synchronized fun text(): String = lines.joinToString("\n")

    @Synchronized fun clear() = lines.clear()

    @Synchronized private fun add(line: String) { lines.addLast(line.take(2000)); while (lines.size > MAX_LINES) lines.removeFirst() }

    private fun tee(original: PrintStream): PrintStream {
        val pending = StringBuilder()
        val sink = object : OutputStream() {
            override fun write(b: Int) {
                original.write(b)
                if (b == '\n'.code) { add(pending.toString().trimEnd('\r')); pending.setLength(0) } else if (pending.length < 2000) pending.append(b.toChar())
            }
        }
        return PrintStream(sink, true, "UTF-8")
    }
}
