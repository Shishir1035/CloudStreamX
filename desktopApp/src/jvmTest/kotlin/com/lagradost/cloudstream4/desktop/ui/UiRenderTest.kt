package com.lagradost.cloudstream4.desktop.ui

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.lagradost.cloudstream4.desktop.ExtensionManager
import com.lagradost.cloudstream4.desktop.UserDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertTrue

/** Renders each tab off-screen (no window, no desktop capture); set UI_SHOTS=<dir> to keep the PNGs. */
@OptIn(ExperimentalComposeUiApi::class)
class UiRenderTest {
    @Test
    fun everyTabRenders() {
        val dir = createTempDirectory("ui").toFile()
        val model = AppModel(
            CoroutineScope(SupervisorJob() + Dispatchers.Default),
            ExtensionManager(File(dir, "cfg"), File(dir, "plugins"), File(dir, "cache")),
            UserDataStore(File(dir, "user.json")),
        )
        val shots = System.getenv("UI_SHOTS")?.let(::File)?.also { it.mkdirs() }
        val scene = ImageComposeScene(1280, 800, Density(1f)) { App(model) }
        try {
            for (tab in Tab.entries) {
                model.tab = tab
                var image = scene.render(0)
                repeat(3) { image = scene.render((it + 1) * 100_000_000L) }
                val png = image.encodeToData(EncodedImageFormat.PNG)!!.bytes
                assertTrue(png.size > 5_000, "$tab rendered an empty frame")
                shots?.let { File(it, "${tab.name}.png").writeBytes(png) }
            }
        } finally {
            scene.close()
        }
    }

    @Test
    fun homeWithContentRenders() {
        val dir = createTempDirectory("ui").toFile()
        val model = AppModel(
            CoroutineScope(SupervisorJob() + Dispatchers.Default),
            ExtensionManager(File(dir, "cfg"), File(dir, "plugins"), File(dir, "cache")),
            UserDataStore(File(dir, "user.json")),
            autoLoad = false,
        )
        DemoData.populate(model)
        val shots = System.getenv("UI_SHOTS")?.let(::File)?.also { it.mkdirs() }
        val scene = ImageComposeScene(1280, 800, Density(1f)) { App(model) }
        try {
            var image = scene.render(0)
            // Give the poster downloads time to land between frames
            repeat(12) { Thread.sleep(400); image = scene.render((it + 1) * 400_000_000L) }
            val png = image.encodeToData(EncodedImageFormat.PNG)!!.bytes
            assertTrue(png.size > 20_000, "home with content rendered too little")
            shots?.let { File(it, "HomeContent.png").writeBytes(png) }
        } finally {
            scene.close()
        }
    }
}
