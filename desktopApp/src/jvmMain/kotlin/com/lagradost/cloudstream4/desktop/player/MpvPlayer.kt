package com.lagradost.cloudstream4.desktop.player

import com.lagradost.cloudstream4.desktop.catalog.PlayLink
import com.lagradost.cloudstream4.desktop.catalog.SubtitleItem
import java.io.File

/** Plays a link by launching mpv, forwarding the referer/headers the provider requires. */
object MpvPlayer {
    /** Extra mpv options applied to every playback (user setting; tests use it to run without a window). */
    @Volatile var extraArguments: List<String> = emptyList()

    /** Finds mpv: an app-bundled copy first (Windows installs), then PATH. */
    fun findExecutable(bundledDir: File? = null): String? {
        val exe = if (System.getProperty("os.name").startsWith("Windows")) "mpv.exe" else "mpv"
        bundledDir?.let { File(it, exe) }?.takeIf { it.canExecute() }?.let { return it.absolutePath }
        val path = System.getenv("PATH").orEmpty().split(File.pathSeparator)
        return path.map { File(it, exe) }.firstOrNull { it.canExecute() }?.absolutePath
    }

    /** Builds the mpv argument list; kept pure so it can be tested without mpv installed. */
    fun arguments(
        link: PlayLink,
        subtitles: List<SubtitleItem>,
        title: String,
        startSeconds: Long = 0,
    ): List<String> = buildList {
        add("--force-media-title=$title")
        add("--save-position-on-quit=no")
        if (startSeconds > 0) add("--start=$startSeconds")
        link.headers.entries.firstOrNull { it.key.equals("user-agent", true) }?.let { add("--user-agent=${it.value}") }
        if (link.referer.isNotBlank()) add("--referrer=${link.referer}")
        val extra = link.headers.filterKeys { !it.equals("user-agent", true) && !it.equals("referer", true) }
        if (extra.isNotEmpty()) add("--http-header-fields=" + extra.entries.joinToString(",") { "${it.key}: ${it.value.replace(",", "\\,")}" })
        subtitles.forEach { add("--sub-file=${it.url}") }
        add("--")
        add(link.url)
    }

    /** Plays a plain url (trailers); mpv resolves site links itself when yt-dlp is installed. */
    fun playUrl(url: String, title: String, bundledDir: File? = null): Process {
        val mpv = findExecutable(bundledDir) ?: error("mpv not found. Install mpv (https://mpv.io) and make sure it is on PATH.")
        return ProcessBuilder(mpv, "--force-media-title=$title", "--", url).inheritIO().start()
    }

    /** Starts mpv and returns the process, or throws if mpv is not installed. */
    fun play(link: PlayLink, subtitles: List<SubtitleItem>, title: String, startSeconds: Long = 0, bundledDir: File? = null): Process =
        start(arguments(link, subtitles, title, startSeconds), null, bundledDir)

    /**
     * Plays and reports progress: returns the final position/duration after mpv exits.
     * [onProgress] is called about once a second while playing so resume points survive a crash.
     */
    fun playTracked(
        link: PlayLink, subtitles: List<SubtitleItem>, title: String, startSeconds: Long = 0, bundledDir: File? = null,
        onProgress: (PlaybackState) -> Unit,
    ): PlaybackState {
        val pipe = MpvIpc.newPipePath()
        val process = start(arguments(link, subtitles, title, startSeconds), pipe, bundledDir)
        return MpvIpc.track(process, pipe, onProgress)
    }

    /** A running playback: stop it, or wait for its final state. */
    class Session internal constructor(private val process: Process) {
        fun stop() { process.destroy() }
        val isAlive: Boolean get() = process.isAlive
    }

    /**
     * Starts playback without blocking. With [windowId] mpv draws inside that native window (embedded player),
     * otherwise it opens its own. [onEnd] receives the final position/duration after mpv exits.
     */
    fun startSession(
        link: PlayLink, subtitles: List<SubtitleItem>, title: String, startSeconds: Long = 0, windowId: Long? = null, bundledDir: File? = null,
        onProgress: (PlaybackState) -> Unit, onEnd: (PlaybackState) -> Unit,
    ): Session {
        val pipe = MpvIpc.newPipePath()
        val embed = windowId?.let { listOf("--wid=$it") }.orEmpty()
        val process = start(embed + arguments(link, subtitles, title, startSeconds), pipe, bundledDir)
        Thread({ onEnd(MpvIpc.track(process, pipe, onProgress)) }, "mpv-session").apply { isDaemon = true; start() }
        return Session(process)
    }

    private fun start(args: List<String>, ipcPath: String?, bundledDir: File?): Process {
        val mpv = findExecutable(bundledDir) ?: error("mpv not found. Install mpv (https://mpv.io) and make sure it is on PATH.")
        val ipc = ipcPath?.let { listOf("--input-ipc-server=$it") }.orEmpty()
        return ProcessBuilder(listOf(mpv) + extraArguments + ipc + args).inheritIO().start()
    }
}
