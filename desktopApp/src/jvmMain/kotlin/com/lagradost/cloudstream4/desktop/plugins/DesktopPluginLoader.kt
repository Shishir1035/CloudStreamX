package com.lagradost.cloudstream4.desktop.plugins

import android.content.Context
import com.lagradost.cloudstream3.APIHolder
import com.lagradost.cloudstream3.CloudStreamApp
import com.lagradost.cloudstream3.CommonActivity
import com.lagradost.cloudstream3.plugins.BasePlugin
import com.lagradost.cloudstream3.plugins.Plugin
import com.lagradost.cloudstream3.utils.extractorApis
import com.lagradost.cloudstream3.utils.AppUtils.parseJson
import com.lagradost.cloudstream4.desktop.compat.DesktopContext
import java.io.File
import java.net.URLClassLoader
import java.util.zip.ZipFile

/** Desktop counterpart of the Android PluginManager.loadPlugin: .cs3 -> jar -> classloader -> BasePlugin.load(). */
class DesktopPluginLoader(private val cacheDir: File, private val context: Context = DesktopContext()) {
    class Loaded(val manifest: BasePlugin.Manifest, val plugin: BasePlugin, val loader: URLClassLoader)

    private val loaded = java.util.concurrent.ConcurrentHashMap<String, Loaded>()
    private val locks = java.util.concurrent.ConcurrentHashMap<String, Any>()
    private val stubs = AndroidStubLoader(javaClass.classLoader)

    init { NewPipeDownloader.install() }

    /** Safe to call from several threads: different plugins load in parallel, the same plugin only once. */
    fun load(cs3: File): Loaded {
        val path = cs3.absolutePath
        loaded[path]?.let { return it }
        synchronized(locks.computeIfAbsent(path) { Any() }) {
            loaded[path]?.let { return it }
            return loadNow(cs3).also { loaded[path] = it }
        }
    }

    private fun loadNow(cs3: File): Loaded {
        val manifest = readManifest(cs3)
        val className = manifest.pluginClassName ?: error("No pluginClassName in ${cs3.name}")
        val loader = URLClassLoader(arrayOf(DexConverter.toJar(cs3, cacheDir).toURI().toURL()), stubs)
        val plugin = loader.loadClass(className).getDeclaredConstructor().newInstance() as BasePlugin
        plugin.filename = cs3.absolutePath
        CloudStreamApp.context = context
        CommonActivity.activity = context as? android.app.Activity
        if (plugin is Plugin) plugin.load(context) else plugin.load()
        return Loaded(manifest, plugin, loader)
    }

    fun unload(cs3: File) {
        val entry = loaded.remove(cs3.absolutePath) ?: return
        runCatching { entry.plugin.beforeUnload() }
        val path = entry.plugin.filename
        APIHolder.apis.filter { it.sourcePlugin == path }.forEach(APIHolder::removePluginMapping)
        APIHolder.allProviders.withLock { APIHolder.allProviders.removeAll { it.sourcePlugin == path } }
        extractorApis.withLock { extractorApis.removeAll { it.sourcePlugin == path } }
        entry.loader.close()
    }

    private fun readManifest(cs3: File): BasePlugin.Manifest = ZipFile(cs3).use { zip ->
        val entry = zip.getEntry("manifest.json") ?: error("No manifest.json in ${cs3.name}")
        parseJson<BasePlugin.Manifest>(zip.getInputStream(entry).bufferedReader().readText())
    }
}
