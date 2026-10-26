package com.lagradost.cloudstream4.desktop.catalog

/** Turns a provider/extension failure into something a user can act on, and logs the full trace for Settings → Logs. */
object ErrorText {
    fun of(t: Throwable): String {
        val root = generateSequence(t) { it.cause?.takeIf { c -> c !== it } }.last()
        return when (root) {
            is NoClassDefFoundError, is ClassNotFoundException ->
                "needs an Android feature the desktop app does not have yet (${root.message?.substringAfterLast('/')?.substringAfterLast('.')})"
            is NoSuchMethodError, is NoSuchFieldError -> "uses an Android function that is not available on desktop yet (${root.message})"
            is java.net.UnknownHostException -> "could not reach ${root.message} (check your internet connection)"
            is java.net.SocketTimeoutException -> "the site took too long to answer"
            is kotlinx.coroutines.TimeoutCancellationException -> "the site took too long to answer"
            is NotImplementedError -> "this extension does not support that feature"
            else -> root.message?.takeIf { it.isNotBlank() } ?: root.javaClass.simpleName
        }
    }

    fun log(where: String, t: Throwable) {
        System.err.println("ERROR $where: ${of(t)}")
        t.printStackTrace()
    }
}
