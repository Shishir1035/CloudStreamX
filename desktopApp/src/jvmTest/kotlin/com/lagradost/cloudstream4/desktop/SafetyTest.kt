package com.lagradost.cloudstream4.desktop

import com.lagradost.cloudstream4.desktop.player.MpvOptions
import com.lagradost.cloudstream4.desktop.repo.secureUri
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class SafetyTest {
    @Test
    fun extraMpvArgsCannotRunProgramsOrScripts() {
        val args = MpvOptions.safeExtraArgs("--volume=70 --script=/tmp/x.lua --input-commands=run,calc --include=a --scripts=/x --ytdl-raw-options=exec=1 --wid=5 --profile=gpu-hq")
        assertEquals(listOf("--volume=70", "--profile=gpu-hq"), args)
    }

    @Test
    fun corruptJsonFileIsKeptNotOverwritten() {
        val dir = createTempDirectory("js").toFile()
        val file = File(dir, "data.json").apply { writeText("{broken") }
        val store = JsonStore(file, MapSerializer(String.serializer(), String.serializer())) { emptyMap() }
        assertEquals(emptyMap(), store.read())
        store.write(mapOf("a" to "b"))
        assertEquals("{broken", File(dir, "data.json.bad").readText())
        assertEquals(mapOf("a" to "b"), store.read())
    }

    @Test
    fun plainHttpRepositoriesAreRefused() {
        assertFailsWith<IllegalArgumentException> { secureUri("http://evil.example/repo.json") }
        assertTrue(secureUri("https://ok.example/repo.json").scheme == "https")
    }
}
