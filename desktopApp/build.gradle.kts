import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

// JDK modules shipped with the app: what Compose, the app and typical plugins (http, json, crypto, xml, sql) use.
// Dropping the rest (compiler, jfr, jdeps, locale data...) roughly halves the download.
val runtimeModules = listOf(
    "java.base", "java.desktop", "java.logging", "java.management", "java.naming", "java.net.http", "java.prefs",
    "java.security.jgss", "java.security.sasl", "java.sql", "java.xml", "java.xml.crypto", "java.scripting",
    "jdk.unsupported", "jdk.crypto.ec", "jdk.crypto.cryptoki", "jdk.zipfs", "jdk.charsets", "jdk.naming.dns", "jdk.net",
)

kotlin {
    jvm {}
    sourceSets {
        jvmMain.dependencies {
            implementation(libs.bundles.compose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.coroutines.swing)
            implementation(libs.kotlinx.collections.immutable)
            implementation(libs.kotlinx.serialization.json)
            implementation(compose.desktop.currentOs) {
                // compose.desktop.currentOs imports the wrong material 2, so we exclude it
                exclude(group = "org.jetbrains.compose.material", module = "material")
            }
            implementation(project(":shared"))
            implementation(project(":library"))
            // Converts plugin classes.dex to a JVM jar so .cs3 plugins can run off-Android
            implementation("de.femtopedia.dex2jar:dex-translator:2.4.38")
            // Native window handle of the video surface, so mpv can render inside the app window
            implementation("net.java.dev.jna:jna:5.14.0")
            // Same OkHttp the provider network layer uses, for the Cloudflare interceptor extensions reference
            implementation("com.squareup.okhttp3:okhttp:5.3.2")
        }
        jvmTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

// java.lang.System::load has been called by org.jetbrains.skiko.LibraryLoader in an unnamed module
tasks.withType<JavaExec> {
    jvmArgs("--enable-native-access=ALL-UNNAMED")
}

compose.resources {
    // Separate from :shared's Res so desktop-only icons do not collide with it
    packageOfResClass = "com.lagradost.cloudstream4.desktop.res"
    generateResClass = always
}

compose.desktop {
    application {
        mainClass = "com.lagradost.cloudstream4.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "CloudStream"
            packageVersion = "1.0.0"
            modules(*runtimeModules.toTypedArray())

            val iconsRoot = project.file("src/desktop-icons")
            macOS {
                // iconFile.set(iconsRoot.resolve("icon-mac.icns"))
            }
            windows {
                iconFile.set(iconsRoot.resolve("icon-windows.ico"))
                // menuGroup = "Compose Examples"
                // see https://wixtoolset.org/documentation/manual/v3/howtos/general/generate_guids.html
                // upgradeUuid = ""
            }
            linux {
                iconFile.set(iconsRoot.resolve("icon-linux.png"))
                menuGroup = "AudioVideo"
                shortcut = true
                debMaintainer = "cloudstream-desktop@localhost"
                appCategory = "Video"
            }
        }

        //buildTypes.release.proguard {
        //    configurationFiles.from(project.file("rules.pro"))
        //}
    }
}
// Portable Linux build: the self-contained app folder (bundled Java runtime) as a tar.xz.
// Uses the system tar so permissions (the launcher's execute bit) are preserved exactly.
tasks.register<Exec>("packageLinuxTarball") {
    group = "distribution"
    description = "Packages the Linux app image as CloudStream-linux-x64.tar.xz"
    dependsOn("createDistributable")
    val out = layout.buildDirectory.file("distributions/CloudStream-linux-x64.tar.xz")
    val src = layout.buildDirectory.dir("compose/binaries/main/app")
    environment("XZ_OPT", "-9e -T0")
    doFirst { out.get().asFile.parentFile.mkdirs() }
    commandLine("tar", "-C", src.get().asFile.absolutePath, "-cJf", out.get().asFile.absolutePath, "CloudStream")
}

// ---- Windows build, cross-assembled on Linux ----
// jpackage cannot target Windows from Linux, so the zip is assembled by hand: app jars with Windows
// Skiko natives swapped in, a Temurin Windows JRE, and a launcher. Output: CloudStream-windows-x64.zip
val winJdkUrl = "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jdk/hotspot/normal/eclipse"
val winBuildDir = layout.buildDirectory.dir("windows")
// jlink must come from the same JDK version as the modules it links (17, matching the Windows JDK downloaded below)
val localJdk: File = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(17)) }
    .get().metadata.installationPath.asFile

// Windows JDK modules (only the jmods folder is kept); jlink on Linux can link them into a Windows runtime
// as long as the local JDK has the same version as the downloaded one.
val downloadWindowsJmods by tasks.registering {
    val dir = winBuildDir.map { it.dir("jmods") }
    val url = winJdkUrl
    outputs.dir(dir)
    notCompatibleWithConfigurationCache("downloads at execution time")
    doLast {
        val target = dir.get().asFile.also { it.deleteRecursively(); it.mkdirs() }
        val zip = File(target.parentFile, "jdk.zip")
        uri(url).toURL().openStream().use { input -> zip.outputStream().use { input.copyTo(it) } }
        ZipFile(zip).use { z ->
            z.entries().asSequence().filter { !it.isDirectory && it.name.substringAfter('/').startsWith("jmods/") }.forEach { e ->
                val out = File(target, e.name.substringAfterLast('/'))
                z.getInputStream(e).use { i -> out.outputStream().use { i.copyTo(it) } }
            }
        }
        zip.delete()
    }
}

fun jlinkArgs(jmods: File, out: File) = listOf(
    File(localJdk, "bin/jlink").absolutePath, "--module-path", jmods.absolutePath,
    "--add-modules", runtimeModules.joinToString(","), "--output", out.absolutePath,
    "--strip-debug", "--no-header-files", "--no-man-pages", "--compress=2",
)

val jlinkWindowsRuntime by tasks.registering(Exec::class) {
    dependsOn(downloadWindowsJmods)
    val jmods = winBuildDir.map { it.dir("jmods").asFile }
    val out = winBuildDir.map { it.dir("jre").asFile }
    notCompatibleWithConfigurationCache("jlink output must not exist beforehand")
    doFirst { out.get().deleteRecursively() }
    commandLine(jlinkArgs(jmods.get(), out.get()))
    // jlink writes read-only files, which would block re-staging and cleaning
    doLast { out.get().walkTopDown().forEach { it.setWritable(true) } }
}

// Prebuilt Windows mpv (the build mpv.io's installation page points to); bundled so the app plays video out of the box.
val downloadMpvWindows by tasks.registering {
    val dir = winBuildDir.map { it.dir("mpv") }
    outputs.dir(dir)
    notCompatibleWithConfigurationCache("downloads at execution time")
    doLast {
        val api = uri("https://api.github.com/repos/shinchiro/mpv-winbuild-cmake/releases/latest").toURL().readText()
        val url = Regex("\"browser_download_url\":\\s*\"([^\"]*/mpv-x86_64-\\d+-git-[0-9a-f]+\\.7z)\"").find(api)?.groupValues?.get(1)
            ?: error("No mpv-x86_64 build found in the latest mpv-winbuild release")
        val target = dir.get().asFile.also { it.deleteRecursively(); it.mkdirs() }
        val archive = File(target.parentFile, "mpv.7z")
        uri(url).toURL().openStream().use { input -> archive.outputStream().use { input.copyTo(it) } }
        check(ProcessBuilder("7z", "x", "-y", "-o${target.absolutePath}", archive.absolutePath).inheritIO().start().waitFor() == 0) { "7z could not extract mpv" }
        archive.delete()
        check(File(target, "mpv.exe").isFile) { "mpv.exe missing after extraction" }
    }
}

val stageWindowsApp by tasks.registering(Sync::class) {
    dependsOn(jlinkWindowsRuntime, downloadMpvWindows, "jvmJar")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    into(winBuildDir.map { it.dir("CloudStream") })
    val stageDir = winBuildDir.map { it.dir("CloudStream").asFile }
    // Files staged by an earlier run may be read-only
    doFirst { stageDir.get().walkTopDown().forEach { it.setWritable(true) } }
    val runtime = kotlin.jvm().compilations.getByName("main").runtimeDependencyFiles
    val skikoWindows = provider {
        val version = runtime.files.first { it.name.startsWith("skiko-awt-runtime-linux-x64") }.name
            .removePrefix("skiko-awt-runtime-linux-x64-").removeSuffix(".jar")
        configurations.detachedConfiguration(dependencies.create("org.jetbrains.skiko:skiko-awt-runtime-windows-x64:$version")).files
    }
    into("lib") {
        from(tasks.named("jvmJar"))
        from(runtime.filter { !it.name.startsWith("skiko-awt-runtime-linux") })
        from(skikoWindows)
    }
    into("runtime") { from(winBuildDir.map { it.dir("jre") }) }
    // mpv is the video player; shipping it means nothing else has to be installed
    into("mpv") { from(winBuildDir.map { it.dir("mpv") }); exclude("installer/**", "doc/**") }
    from(project.file("src/windows-launcher")) { into("") }
}

tasks.register<Zip>("packageWindowsZip") {
    group = "distribution"
    description = "Portable Windows x64 build (unzip, run CloudStream.bat), assembled on Linux"
    from(stageWindowsApp)
    archiveFileName.set("CloudStream-windows-x64.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}

// ---- Windows installer (self-extracting .exe) ----
// 7-Zip's installer stub (7zS2.sfx) + a config + a 7z archive = a single setup .exe, built here without any Windows tools.
// The archive holds the app folder and PowerShell scripts that copy it to %LOCALAPPDATA%\\Programs, add Start menu and
// desktop shortcuts and register an uninstaller. A real .msi needs WiX (Windows only): run `gradlew packageMsi` there.
val download7zSfx by tasks.registering {
    val sfx = winBuildDir.map { it.file("7zS2.sfx") }
    outputs.file(sfx)
    notCompatibleWithConfigurationCache("downloads at execution time")
    doLast {
        val out = sfx.get().asFile.also { it.parentFile.mkdirs() }
        val archive = File(out.parentFile, "lzma-sdk.7z")
        uri("https://www.7-zip.org/a/lzma1900.7z").toURL().openStream().use { input -> archive.outputStream().use { input.copyTo(it) } }
        check(ProcessBuilder("7z", "e", "-y", "-o${out.parentFile.absolutePath}", archive.absolutePath, "bin/7zS2.sfx").inheritIO().start().waitFor() == 0) { "7z could not extract the installer stub" }
        archive.delete()
        check(out.isFile) { "7zS2.sfx missing after extraction" }
    }
}

tasks.register("packageWindowsInstaller") {
    group = "distribution"
    description = "Builds CloudStream-Setup-x64.exe, a per-user Windows installer, on any OS that has 7z"
    dependsOn(stageWindowsApp, download7zSfx)
    notCompatibleWithConfigurationCache("runs 7z")
    val build = winBuildDir.map { it.asFile }
    val scripts = project.file("src/windows-installer")
    val outDir = layout.buildDirectory.dir("distributions").map { it.asFile }
    doLast {
        val work = build.get()
        val archive = File(work, "installer.7z").also { it.delete() }
        fun sevenZip(dir: File, vararg args: String) = check(ProcessBuilder(listOf("7z", "a", "-t7z", "-m0=lzma2", "-mx=9", "-mmt=on", archive.absolutePath) + args)
            .directory(dir).inheritIO().start().waitFor() == 0) { "7z failed" }
        sevenZip(work, "CloudStream")   // the app folder
        sevenZip(scripts, "install.ps1", "uninstall.ps1", "uninstall.cmd", "setup.cmd") // installer scripts at the archive root
        val exe = File(outDir.get().also { it.mkdirs() }, "CloudStream-Setup-x64.exe")
        exe.outputStream().use { out ->
            File(work, "7zS2.sfx").inputStream().use { it.copyTo(out) }
            File(scripts, "sfx-config.txt").inputStream().use { it.copyTo(out) }
            archive.inputStream().use { it.copyTo(out) }
        }
        archive.delete()
        println("Built ${exe.absolutePath} (${exe.length() / 1024 / 1024} MB)")
    }
}
