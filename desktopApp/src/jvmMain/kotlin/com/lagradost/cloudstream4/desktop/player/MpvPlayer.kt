package com.lagradost.cloudstream4.desktop.player

import com.lagradost.cloudstream4.desktop.catalog.PlayLink
import com.lagradost.cloudstream4.desktop.catalog.SubtitleItem
import java.io.File

/** Plays a link by launching mpv, forwarding the referer/headers the provider requires. */
object MpvPlayer {
    /** Extra mpv options applied to every playback (user setting; tests use it to run without a window). */
    @Volatile var extraArguments: List<String> = emptyList()

    /** Folders that may hold an mpv shipped with the app (Windows installer / portable zip). */
    private fun bundledDirs(): List<File> = buildList {
        System.getProperty("cloudstream.home")?.let { add(File(it, "mpv")); add(File(it)) }
        System.getProperty("compose.application.resources.dir")?.let { add(File(it)) }
        val lib = runCatching { File(MpvPlayer::class.java.protectionDomain.codeSource.location.toURI()).parentFile }.getOrNull()
        lib?.let { add(File(it.parentFile, "mpv")); add(File(it, "mpv")) }
    }

    /** Finds mpv: a copy shipped with the app first, then the system PATH. */
    fun findExecutable(bundledDir: File? = null): String? {
        val exe = if (System.getProperty("os.name").startsWith("Windows")) "mpv.exe" else "mpv"
        (listOfNotNull(bundledDir) + bundledDirs()).map { File(it, exe) }.firstOrNull { it.isFile }?.let { return it.absolutePath }
        val path = System.getenv("PATH").orEmpty().split(File.pathSeparator)
        return path.map { File(it, exe) }.firstOrNull { it.canExecute() }?.absolutePath
    }

    /** Builds the mpv argument list; kept pure so it can be tested without mpv installed. */
    fun arguments(
        link: PlayLink,
        title: String,
        startSeconds: Long = 0,
    ): List<String> = buildList {
        add("--force-media-title=$title")
        add("--save-position-on-quit=no")
        // Provider links are direct streams. mpv's yt-dlp hook would re-request them without the provider's headers
        // (and trip rate limits), so it is switched off here.
        add("--ytdl=no")
        // Console noise control: no per-frame status line, only warnings and errors (kept for Settings -> Logs)
        add("--term-status-msg=")
        add("--msg-level=all=warn")
        // Give up on a dead source quickly so the next one can be tried
        add("--network-timeout=15")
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
        add("--")
        add(link.url)
    }

    /** At most [limit] subtitles: the user's language first, then English, then the rest in the provider's order. */
    fun chooseSubtitles(subs: List<SubtitleItem>, preferred: String = preferredSubtitleLanguage, limit: Int = 12): List<SubtitleItem> {
        fun score(s: SubtitleItem): Int {
            val lang = s.lang.lowercase()
            return when {
                preferred.isNotBlank() && (lang.startsWith(preferred.lowercase().take(2)) || lang.contains(preferred.lowercase())) -> 0
                lang.startsWith("en") || lang.contains("english") -> 1
                else -> 2
            }
        }
        return subs.distinctBy { it.url }.sortedBy(::score).take(limit)
    }

    /** Set from the player settings (e.g. "eng"); decides which subtitles are loaded first. */
    @Volatile var preferredSubtitleLanguage: String = ""

    private fun subAddCommand(s: SubtitleItem): String {
        fun q(t: String) = kotlinx.serialization.json.JsonPrimitive(t).toString()
        return """{"command":["sub-add",${q(s.url)},"auto",${q(s.lang)},${q(s.lang.take(3).lowercase())}]}"""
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
        require(com.lagradost.cloudstream4.desktop.catalog.Catalog.isStreamUrl(url)) { "Not a playable web address: ${url.take(80)}" }
        val mpv = findExecutable(bundledDir) ?: error("mpv not found. Install mpv (https://mpv.io) and make sure it is on PATH.")
        return ProcessBuilder(mpv, "--force-media-title=$title", "--", url).inheritIO().start()
    }

    /** Starts mpv and returns the process, or throws if mpv is not installed. */
    fun play(link: PlayLink, subtitles: List<SubtitleItem>, title: String, startSeconds: Long = 0, bundledDir: File? = null): Process =
        start(arguments(link, title, startSeconds), null, bundledDir).process

    /**
     * Plays and reports progress: returns the final position/duration after mpv exits.
     * [onProgress] is called about once a second while playing so resume points survive a crash.
     */
    fun playTracked(
        link: PlayLink, subtitles: List<SubtitleItem>, title: String, startSeconds: Long = 0, bundledDir: File? = null,
        onProgress: (PlaybackState) -> Unit,
    ): PlaybackState {
        val pipe = MpvIpc.newPipePath()
        val running = start(arguments(link, title, startSeconds), pipe, bundledDir)
        return MpvIpc.track(running.process, pipe, onUpdate = onProgress)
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
        val running = start(embed + arguments(link, title, startSeconds), pipe, bundledDir)
        Thread({
            // Subtitles are added once the video is playing: passing dozens up front makes mpv download them all first
            val end = MpvIpc.track(running.process, pipe, onReady = { send -> chooseSubtitles(subtitles).forEach { send(subAddCommand(it)) } }, onUpdate = onProgress)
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
