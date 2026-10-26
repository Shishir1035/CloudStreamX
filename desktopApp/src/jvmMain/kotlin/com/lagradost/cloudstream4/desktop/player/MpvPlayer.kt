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
        // Provider links are direct streams. mpv's yt-dlp hook would re-request them without the provider's headers
        // (and trip rate limits), so it is switched off here.
        add("--ytdl=no")
        if (startSeconds > 0) add("--start=$startSeconds")
        link.headers.entries.firstOrNull { it.key.equals("user-agent", true) }?.let { add("--user-agent=${it.value}") }
        // Some providers put the referer only in the headers map, others only in the referer field
        val referer = link.referer.ifBlank { link.headers.entries.firstOrNull { it.key.equals("referer", true) }?.value.orEmpty() }
        if (referer.isNotBlank()) add("--referrer=$referer")
        val extra = link.headers.filterKeys { !it.equals("user-agent", true) && !it.equals("referer", true) }
        // One option per header: --http-header-fields splits its value on commas, which corrupts tokens that contain them
        extra.forEach { (k, v) -> add("--http-header-fields-append=$k: $v") }
        // ClearKey-encrypted DASH/HLS: ffmpeg decrypts CENC segments when given the key
        link.clearKeyHex?.let { add("--demuxer-lavf-o-add=decryption_key=$it") }
        subtitles.forEach { add("--sub-file=${it.url}") }
        add("--")
        add(link.url)
    }

    /** A started mpv whose console output is drained (so it never blocks) and kept for error reporting. */
    class Running internal constructor(val process: Process) {
        private val tail = ArrayDeque<String>()

        init {
            Thread({
                process.inputStream.bufferedReader().forEachLine { line ->
                    System.err.println("mpv: $line")
                    synchronized(tail) { tail.addLast(line); while (tail.size > 40) tail.removeFirst() }
                }
            }, "mpv-output").apply { isDaemon = true; start() }
        }

        fun output(): List<String> = synchronized(tail) { tail.toList() }
    }

    /** Picks the most useful line from mpv's output to show the user when playback failed. */
    fun failureReason(output: List<String>): String {
        val interesting = output.lastOrNull { Regex("Failed to open|HTTP error|403|404|429|Forbidden|not found|Unrecognized file format|Error when loading|Failed to recognize", RegexOption.IGNORE_CASE).containsMatchIn(it) }
            ?: output.lastOrNull { it.isNotBlank() }
        return interesting?.removePrefix("[ffmpeg/demuxer] ")?.take(200) ?: "mpv exited without playing anything"
    }

    /** Plays a plain url (trailers); mpv resolves site links itself when yt-dlp is installed. */
    fun playUrl(url: String, title: String, bundledDir: File? = null): Process {
        val mpv = findExecutable(bundledDir) ?: error("mpv not found. Install mpv (https://mpv.io) and make sure it is on PATH.")
        return ProcessBuilder(mpv, "--force-media-title=$title", "--", url).inheritIO().start()
    }

    /** Starts mpv and returns the process, or throws if mpv is not installed. */
    fun play(link: PlayLink, subtitles: List<SubtitleItem>, title: String, startSeconds: Long = 0, bundledDir: File? = null): Process =
        start(arguments(link, subtitles, title, startSeconds), null, bundledDir).process

    /**
     * Plays and reports progress: returns the final position/duration after mpv exits.
     * [onProgress] is called about once a second while playing so resume points survive a crash.
     */
    fun playTracked(
        link: PlayLink, subtitles: List<SubtitleItem>, title: String, startSeconds: Long = 0, bundledDir: File? = null,
        onProgress: (PlaybackState) -> Unit,
    ): PlaybackState {
        val pipe = MpvIpc.newPipePath()
        val running = start(arguments(link, subtitles, title, startSeconds), pipe, bundledDir)
        return MpvIpc.track(running.process, pipe, onProgress)
    }

    /** A running playback: stop it, or read mpv's output. */
    class Session internal constructor(private val running: Running) {
        fun stop() { running.process.destroy() }
        val isAlive: Boolean get() = running.process.isAlive
        fun output(): List<String> = running.output()
    }

    /**
     * Starts playback without blocking. With [windowId] mpv draws inside that native window (embedded player),
     * otherwise it opens its own. [onEnd] receives the final position/duration and mpv's output after it exits.
     */
    fun startSession(
        link: PlayLink, subtitles: List<SubtitleItem>, title: String, startSeconds: Long = 0, windowId: Long? = null, bundledDir: File? = null,
        onProgress: (PlaybackState) -> Unit, onEnd: (PlaybackState, List<String>) -> Unit,
    ): Session {
        val pipe = MpvIpc.newPipePath()
        val embed = windowId?.let { listOf("--wid=$it") }.orEmpty()
        val running = start(embed + arguments(link, subtitles, title, startSeconds), pipe, bundledDir)
        Thread({
            val end = MpvIpc.track(running.process, pipe, onProgress)
            Thread.sleep(150) // let the output reader take the last lines
            onEnd(end, running.output())
        }, "mpv-session").apply { isDaemon = true; start() }
        return Session(running)
    }

    private fun start(args: List<String>, ipcPath: String?, bundledDir: File?): Running {
        val mpv = findExecutable(bundledDir) ?: error("mpv not found. Install mpv (https://mpv.io) and make sure it is on PATH.")
        val ipc = ipcPath?.let { listOf("--input-ipc-server=$it") }.orEmpty()
        return Running(ProcessBuilder(listOf(mpv) + extraArguments + ipc + args).redirectErrorStream(true).start())
    }
}
