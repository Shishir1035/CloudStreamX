@file:Suppress("unused", "FunctionName")

package android.util

import java.io.PrintWriter
import java.io.StringWriter

/** Static-method facade identical to android.util.Log, routed to stderr. */
object Log {
    @JvmStatic fun v(tag: String?, msg: String?): Int = print("V", tag, msg)
    @JvmStatic fun d(tag: String?, msg: String?): Int = print("D", tag, msg)
    @JvmStatic fun i(tag: String?, msg: String?): Int = print("I", tag, msg)
    @JvmStatic fun w(tag: String?, msg: String?): Int = print("W", tag, msg)
    @JvmStatic fun e(tag: String?, msg: String?): Int = print("E", tag, msg)
    @JvmStatic fun e(tag: String?, msg: String?, tr: Throwable?): Int = print("E", tag, "$msg\n${getStackTraceString(tr)}")
    @JvmStatic fun w(tag: String?, tr: Throwable?): Int = print("W", tag, getStackTraceString(tr))
    @JvmStatic fun getStackTraceString(tr: Throwable?): String =
        if (tr == null) "" else StringWriter().also { tr.printStackTrace(PrintWriter(it)) }.toString()

    private fun print(level: String, tag: String?, msg: String?): Int {
        System.err.println("$level/$tag: $msg")
        return 0
    }
}
