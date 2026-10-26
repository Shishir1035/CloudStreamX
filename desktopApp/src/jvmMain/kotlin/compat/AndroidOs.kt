@file:Suppress("unused", "FunctionName")

package android.os

import java.util.Timer
import java.util.TimerTask
import javax.swing.SwingUtilities

/** The "main thread" on desktop is the UI event thread. */
class Looper private constructor() {
    companion object {
        private val main = Looper()
        @JvmStatic fun getMainLooper(): Looper = main
        @JvmStatic fun myLooper(): Looper? = if (SwingUtilities.isEventDispatchThread()) main else null
    }
    fun getThread(): Thread = Thread.currentThread()
}

/** Posts work to the UI thread, optionally delayed. */
open class Handler() {
    constructor(looper: Looper) : this()
    constructor(looper: Looper, callback: Callback?) : this()

    fun interface Callback { fun handleMessage(msg: Any?): Boolean }

    private val pending = HashMap<Runnable, TimerTask>()

    open fun post(r: Runnable): Boolean { SwingUtilities.invokeLater(r); return true }

    open fun postDelayed(r: Runnable, delayMillis: Long): Boolean {
        val task = object : TimerTask() { override fun run() { synchronized(pending) { pending.remove(r) }; SwingUtilities.invokeLater(r) } }
        synchronized(pending) { pending[r] = task }
        timer.schedule(task, delayMillis)
        return true
    }

    open fun removeCallbacks(r: Runnable) { synchronized(pending) { pending.remove(r) }?.cancel() }

    companion object { private val timer = Timer("handler", true) }
}
