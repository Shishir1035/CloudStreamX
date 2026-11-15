package com.lagradost.cloudstream4.desktop.player

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.io.RandomAccessFile
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.channels.Channels
import java.nio.channels.SocketChannel

/** Playback position reported by mpv, in milliseconds. */
data class PlaybackState(val positionMs: Long, val durationMs: Long)

/**
 * Listens to a running mpv over its JSON IPC (unix socket on Linux/macOS, named pipe on Windows) and reports
 * position/duration so the app can save resume points. Runs on its own thread; stops when mpv exits.
 */
class MpvIpc private constructor(private val pipePath: String) {
    @Volatile private var position = 0.0
    @Volatile private var duration = 0.0

    fun state() = PlaybackState((position * 1000).toLong(), (duration * 1000).toLong())

    /** Blocks until mpv closes the connection; [onUpdate] fires at most about once a second. */
    private fun listen(process: Process, onReady: ((String) -> Unit) -> Unit, onUpdate: (PlaybackState) -> Unit) {
        val started = System.currentTimeMillis()
        val conn = connect(process) ?: return
        System.err.println("mpv-ipc: connected after ${System.currentTimeMillis() - started} ms")
        val (input, output) = conn
        try {
            fun observe(id: Int, property: String) = output.write("""{"command":["observe_property",$id,"$property"]}""".plus("\n").toByteArray())
            observe(1, "time-pos")
            observe(2, "duration")
            output.flush()
            var last = 0L
            var ready = false
            val send: (String) -> Unit = { json -> synchronized(output) { output.write((json + "\n").toByteArray()); output.flush() } }
            input.bufferedReader().forEachLine { line ->
                val obj = runCatching { Json.parseToJsonElement(line).jsonObject }.getOrNull() ?: return@forEachLine
                if (obj["event"]?.jsonPrimitive?.contentOrNull != "property-change") return@forEachLine
                val value = obj["data"]?.jsonPrimitive?.doubleOrNull ?: return@forEachLine
                if (!ready) { ready = true; runCatching { onReady(send) } }
                if (position == 0.0 && duration == 0.0) System.err.println("mpv-ipc: first playback data after ${System.currentTimeMillis() - started} ms (${obj["name"]?.jsonPrimitive?.contentOrNull})")
                when (obj["name"]?.jsonPrimitive?.contentOrNull) {
                    "time-pos" -> position = value
                    "duration" -> duration = value
                }
                val now = System.currentTimeMillis()
                if (now - last >= 1000) { last = now; onUpdate(state()) }
            }
        } catch (_: Exception) {
            // mpv closed the pipe; the last known state is still in this object
        }
    }

    private fun connect(process: Process): Pair<java.io.InputStream, java.io.OutputStream>? {
        repeat(100) { // mpv creates the socket a moment after it starts
            if (!process.isAlive) return null
            runCatching {
                if (System.getProperty("os.name").startsWith("Windows")) {
                    val pipe = RandomAccessFile(pipePath, "rw")
                    return java.io.FileInputStream(pipe.fd) to java.io.FileOutputStream(pipe.fd)
                }
                if (File(pipePath).exists()) {
                    val ch = SocketChannel.open(StandardProtocolFamily.UNIX).also { it.connect(UnixDomainSocketAddress.of(pipePath)) }
                    return Channels.newInputStream(ch) to Channels.newOutputStream(ch)
                }
            }
            Thread.sleep(100)
        }
        return null
    }

    companion object {
        /**
         * Where mpv's control socket goes. Anyone who can connect to it can make mpv run commands, so on Linux it
         * lives in the per-user runtime folder (only this user can enter it) instead of the shared /tmp, and the
         * name is random so it cannot be guessed or pre-created.
         */
        fun newPipePath(runtimeDir: String? = System.getenv("XDG_RUNTIME_DIR")): String {
            val id = "cloudstream-mpv-${ProcessHandle.current().pid()}-${java.util.UUID.randomUUID()}"
            if (System.getProperty("os.name").startsWith("Windows")) return "\\\\.\\pipe\\$id"
            val dir = runtimeDir?.let(::File)?.takeIf { it.isDirectory && it.canWrite() } ?: File(System.getProperty("java.io.tmpdir"))
            return File(dir, "$id.sock").path
        }

        /**
         * Attaches to [process] (started with `--input-ipc-server=[pipePath]`) and returns the final playback state
         * once mpv exits. [onReady] runs once playback has started and may send further mpv commands (JSON lines);
         * [onUpdate] receives periodic updates while playing.
         */
        fun track(process: Process, pipePath: String, onReady: ((String) -> Unit) -> Unit = {}, onUpdate: (PlaybackState) -> Unit): PlaybackState {
            val ipc = MpvIpc(pipePath)
            ipc.listen(process, onReady, onUpdate)
            process.waitFor()
            if (!pipePath.startsWith("\\\\")) File(pipePath).delete()
            return ipc.state()
        }
    }
}
