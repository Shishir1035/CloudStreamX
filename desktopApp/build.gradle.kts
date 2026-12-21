import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import java.nio.file.Files as NioFiles
import java.nio.file.StandardCopyOption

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
            // The YouTube extension and trailer extractors call NewPipe; the app has to give it an HTTP transport
            implementation(libs.newpipeextractor)
        }
        jvmTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

// Upstream pins Jackson 2.13.1 because newer minors crash old Android TVs. That release has known denial-of-service
// bugs when parsing hostile JSON (CVE-2020-36518, CVE-2022-42003, CVE-2022-42004), and providers parse JSON from
// arbitrary websites. The desktop takes the last 2.13 patch release instead: same API, so extensions are unaffected.
configurations.matching { it.name.startsWith("jvm") && it.name.endsWith("Classpath") }.configureEach {
    resolutionStrategy.eachDependency {
        if (requested.group == "com.fasterxml.jackson.core") useVersion("2.13.5")
    }
}

// Libraries :shared pulls in that the desktop app never loads: Coil image loading (and the Ktor HTTP client it
// brings) and Compose preview tooling. Extensions do not use them either (the Android app ships no Ktor client).
configurations.matching { it.name == "jvmRuntimeClasspath" }.configureEach {
    exclude(group = "io.coil-kt.coil3")
    exclude(module = "ui-tooling-desktop")
    exclude(module = "ui-tooling-data-desktop")
}

// One version for every package and the About page: the same number the Android app carries (libs.versions.toml)
val appVersion: String = (findProperty("appVersion") as String?) ?: libs.versions.versionName.get()
tasks.withType<Jar>().matching { it.name == "jvmJar" }.configureEach {
    manifest { attributes("Implementation-Version" to appVersion) }
}

// JVM settings for the packaged app: short GC pauses keep scrolling smooth; System.gc() (called by some libraries)
// must not trigger a stop-the-world full collection.
val appJvmArgs = listOf(
    "--enable-native-access=ALL-UNNAMED", "-XX:+UseG1GC", "-XX:MaxGCPauseMillis=10",
    "-XX:+ExplicitGCInvokesConcurrent", "-XX:MetaspaceSize=96m",
)

/**
 * Rewrites every jar under [dir] with its entries stored instead of deflated. Jars are zip files, and an already
 * compressed jar barely shrinks again inside an xz/7z package; stored jars let the package compressor work on the
 * class files themselves (roughly halves the download). Java reads stored jars just as well (slightly faster).
 */
fun storeJarsIn(dir: File) {
    dir.walkTopDown().filter { it.isFile && it.extension == "jar" }.forEach { jar ->
        val tmp = File(jar.path + ".tmp")
        ZipFile(jar).use { zin ->
            ZipOutputStream(tmp.outputStream().buffered()).use { zout ->
                for (e in zin.entries()) {
                    val bytes = if (e.isDirectory) ByteArray(0) else zin.getInputStream(e).use { it.readBytes() }
                    val entry = ZipEntry(e.name).apply {
                        method = ZipEntry.STORED
                        size = bytes.size.toLong(); compressedSize = bytes.size.toLong()
                        crc = CRC32().apply { update(bytes) }.value
                        time = e.time
                    }
                    zout.putNextEntry(entry); zout.write(bytes); zout.closeEntry()
                }
            }
        }
        NioFiles.move(tmp.toPath(), jar.toPath(), StandardCopyOption.REPLACE_EXISTING)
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
        jvmArgs += appJvmArgs
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "CloudStreamX"
            packageVersion = appVersion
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
val storeLinuxJars by tasks.registering {
    dependsOn("createDistributable")
    val appDir = layout.buildDirectory.dir("compose/binaries/main/app/CloudStreamX/lib/app").map { it.asFile }
    notCompatibleWithConfigurationCache("rewrites jars in place")
    doLast { storeJarsIn(appDir.get()) }
}

tasks.register<Exec>("packageLinuxTarball") {
    group = "distribution"
    description = "Packages the Linux app image as CloudStream-linux-x64.tar.xz"
    dependsOn(storeLinuxJars)
    val out = layout.buildDirectory.file("distributions/CloudStream-linux-x64.tar.xz")
    val src = layout.buildDirectory.dir("compose/binaries/main/app")
    environment("XZ_OPT", "-9e -T0")
    doFirst { out.get().asFile.parentFile.mkdirs() }
    commandLine("tar", "-C", src.get().asFile.absolutePath, "-cJf", out.get().asFile.absolutePath, "CloudStreamX")
}

// ---- Windows build, cross-assembled on Linux ----
// jpackage cannot target Windows from Linux, so the zip is assembled by hand: app jars with Windows
// Skiko natives swapped in, a Temurin Windows JRE, and a launcher. Output: CloudStream-windows-x64.zip
// The newest Temurin 17 for Windows: the API answers with the download link and its SHA-256
val winJdkApi = "https://api.adoptium.net/v3/assets/latest/17/hotspot?os=windows&architecture=x64&image_type=jdk"
// 7-Zip's installer stub comes from one fixed LZMA SDK release, so its hash is pinned here. Bump both together.
val lzmaSdkUrl = "https://www.7-zip.org/a/lzma2600.7z"
val lzmaSdkSha256 = "6b7d0c8ed1a67112d5337e4532ecdcb9fd2eab8b1f6bb54199f9b6a627b506cc"

/**
 * Downloads [url] to [to] and fails unless its SHA-256 is [sha256]. Everything fetched here ends up inside the
 * packages users install, so a truncated or swapped download must stop the build instead of being shipped.
 */
fun downloadVerified(url: String, sha256: String, to: File) {
    val digest = MessageDigest.getInstance("SHA-256")
    uri(url).toURL().openStream().use { input ->
        DigestOutputStream(to.outputStream(), digest).use { input.copyTo(it) }
    }
    val actual = digest.digest().joinToString("") { "%02x".format(it) }
    if (!actual.equals(sha256, ignoreCase = true)) {
        to.delete()
        error("Checksum mismatch for $url: expected $sha256, got $actual")
    }
}

fun jsonFrom(url: String): Any = groovy.json.JsonSlurper().parseText(uri(url).toURL().readText())
val winBuildDir = layout.buildDirectory.dir("windows")
// jlink must come from the same JDK version as the modules it links (17, matching the Windows JDK downloaded below)
val localJdk: File = javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(17)) }
    .get().metadata.installationPath.asFile

// Windows JDK modules (only the jmods folder is kept); jlink on Linux can link them into a Windows runtime
// as long as the local JDK has the same version as the downloaded one.
val downloadWindowsJmods by tasks.registering {
    val dir = winBuildDir.map { it.dir("jmods") }
    outputs.dir(dir)
    notCompatibleWithConfigurationCache("downloads at execution time")
    doLast {
        val target = dir.get().asFile.also { it.deleteRecursively(); it.mkdirs() }
        val zip = File(target.parentFile, "jdk.zip")
        val pkg = ((jsonFrom(winJdkApi) as List<*>).first() as Map<*, *>).let { (it["binary"] as Map<*, *>)["package"] as Map<*, *> }
        downloadVerified(pkg["link"] as String, pkg["checksum"] as String, zip)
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
    // No --compress: the 7z installer compresses raw modules far better than jlink's zip does
    "--strip-debug", "--no-header-files", "--no-man-pages",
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
        val release = jsonFrom("https://api.github.com/repos/shinchiro/mpv-winbuild-cmake/releases/latest") as Map<*, *>
        val asset = (release["assets"] as List<*>).map { it as Map<*, *> }
            .firstOrNull { Regex("/mpv-x86_64-\\d+-git-[0-9a-f]+\\.7z$").containsMatchIn(it["browser_download_url"] as String) }
            ?: error("No mpv-x86_64 build found in the latest mpv-winbuild release")
        // GitHub publishes each release file's digest as "sha256:<hex>"
        val sha256 = (asset["digest"] as? String)?.removePrefix("sha256:") ?: error("The mpv release does not publish a checksum")
        val target = dir.get().asFile.also { it.deleteRecursively(); it.mkdirs() }
        val archive = File(target.parentFile, "mpv.7z")
        downloadVerified(asset["browser_download_url"] as String, sha256, archive)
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
    val stagedLib = winBuildDir.map { it.dir("CloudStream/lib").asFile }
    notCompatibleWithConfigurationCache("rewrites jars in place")
    val versionText = appVersion
    inputs.property("version", versionText)
    doLast {
        storeJarsIn(stagedLib.get())
        // Read by the installer for the Add/Remove Programs entry
        File(stageDir.get(), "version.txt").writeText(versionText)
    }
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
    inputs.property("sdk", lzmaSdkSha256)
    outputs.file(sfx)
    notCompatibleWithConfigurationCache("downloads at execution time")
    doLast {
        val out = sfx.get().asFile.also { it.parentFile.mkdirs() }
        val archive = File(out.parentFile, "lzma-sdk.7z")
        downloadVerified(lzmaSdkUrl, lzmaSdkSha256, archive)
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

// The deb from jpackage contains compressed jars; rebuild it with stored jars and maximum xz compression.
tasks.register("packageLinuxDeb") {
    group = "distribution"
    description = "Builds a smaller cloudstream .deb (stored jars, xz -9)"
    dependsOn("packageDeb")
    notCompatibleWithConfigurationCache("runs dpkg-deb")
    val debDir = layout.buildDirectory.dir("compose/binaries/main/deb").map { it.asFile }
    val outDir = layout.buildDirectory.dir("distributions").map { it.asFile }
    doLast {
        val deb = debDir.get().listFiles { f -> f.extension == "deb" }!!.single()
        val work = File(temporaryDir, "deb").also { it.deleteRecursively() }
        fun run(vararg cmd: String) = check(ProcessBuilder(*cmd).inheritIO().start().waitFor() == 0) { "failed: ${cmd.joinToString(" ")}" }
        run("dpkg-deb", "-R", deb.absolutePath, work.absolutePath)
        storeJarsIn(work.resolve("opt"))
        val out = File(outDir.get().also { it.mkdirs() }, deb.name)
        run("dpkg-deb", "--root-owner-group", "-Zxz", "-z9", "-b", work.absolutePath, out.absolutePath)
        println("Built ${out.absolutePath} (${out.length() / 1024 / 1024} MB)")
    }
}

// "Lite" deb: no bundled Java runtime. apt installs the distro's Java (17+) and mpv as dependencies, so the
// package itself only holds the app's jars (stored, then xz-compressed by dpkg-deb).
tasks.register("packageLinuxDebLite") {
    group = "distribution"
    description = "Builds cloudstream-lite .deb that uses the system Java and mpv"
    dependsOn("jvmJar")
    notCompatibleWithConfigurationCache("runs dpkg-deb")
    val jars = kotlin.jvm().compilations.getByName("main").runtimeDependencyFiles
    val appJar = tasks.named("jvmJar").map { it.outputs.files.singleFile }
    val icon = project.file("src/desktop-icons/icon-linux.png")
    val outDir = layout.buildDirectory.dir("distributions").map { it.asFile }
    val version = appVersion
    val jvmArgs = appJvmArgs.joinToString(" ")
    doLast {
        val root = File(temporaryDir, "root").also { it.deleteRecursively() }
        val lib = File(root, "usr/lib/cloudstreamx/lib").also { it.mkdirs() }
        (jars.files + appJar.get()).filter { it.isFile && it.extension == "jar" }.forEach { it.copyTo(File(lib, it.name), overwrite = true) }
        storeJarsIn(lib)
        File(root, "usr/bin/cloudstreamx").apply {
            parentFile.mkdirs()
            writeText("""
                |#!/bin/sh
                |# CloudStreamX (lite): runs on the system Java 17+ (JAVA_HOME or java on PATH)
                |JAVA="java"
                |[ -n "${'$'}JAVA_HOME" ] && JAVA="${'$'}JAVA_HOME/bin/java"
                |exec "${'$'}JAVA" $jvmArgs -cp "/usr/lib/cloudstreamx/lib/*" com.lagradost.cloudstream4.MainKt "${'$'}@"
                |""".trimMargin())
            setExecutable(true, false)
        }
        icon.copyTo(File(root, "usr/share/icons/hicolor/192x192/apps/cloudstreamx.png").also { it.parentFile.mkdirs() }, overwrite = true)
        File(root, "usr/share/applications/cloudstreamx.desktop").apply {
            parentFile.mkdirs()
            writeText("[Desktop Entry]\nType=Application\nName=CloudStreamX\nComment=Stream movies, series and anime\nExec=cloudstreamx\nIcon=cloudstreamx\nTerminal=false\nCategories=AudioVideo;Video;Player;\n")
        }
        val sizeKb = root.walkTopDown().filter { it.isFile }.sumOf { it.length() } / 1024
        File(root, "DEBIAN/control").apply {
            parentFile.mkdirs()
            writeText("""
                |Package: cloudstreamx-lite
                |Version: $version
                |Architecture: amd64
                |Maintainer: cloudstream-desktop@localhost
                |Installed-Size: $sizeKb
                |Depends: default-jre (>= 2:1.17) | openjdk-21-jre | openjdk-17-jre, mpv
                |Conflicts: cloudstreamx
                |Replaces: cloudstreamx
                |Section: video
                |Priority: optional
                |Description: CloudStreamX desktop (uses the system Java runtime)
                | Streams movies, series and anime through community extensions. This build relies on the
                | distribution's Java and mpv packages instead of bundling them.
                |""".trimMargin())
        }
        val out = File(outDir.get().also { it.mkdirs() }, "cloudstreamx-lite_${version}_amd64.deb")
        check(ProcessBuilder("dpkg-deb", "--root-owner-group", "-Zxz", "-z9", "-b", root.absolutePath, out.absolutePath).inheritIO().start().waitFor() == 0) { "dpkg-deb failed" }
        println("Built ${out.absolutePath} (${out.length() / 1024 / 1024} MB)")
    }
}

// Same bytecode target as :library, so the app runs on any Java 17+ runtime (the bundled Windows runtime and the
// distro Java used by the lite deb are 17); without this it followed the build JDK (21) and could not start there.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile>().configureEach {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.fromTarget(libs.versions.jvmTarget.get())) }
}

