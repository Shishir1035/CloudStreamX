import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.kotlin.serialization)
}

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

compose.desktop {
    application {
        mainClass = "com.lagradost.cloudstream4.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "CloudStream"
            packageVersion = "1.0.0"
            // Plugins are arbitrary third-party code that may need any JDK module, so ship the full runtime
            includeAllModules = true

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
// Portable Linux build: the self-contained app folder (bundled Java runtime) as a tar.gz
tasks.register<Tar>("packageLinuxTarball") {
    group = "distribution"
    description = "Packages the Linux app image as CloudStream-linux-x64.tar.gz"
    val image = tasks.named("createDistributable")
    dependsOn(image)
    from(layout.buildDirectory.dir("compose/binaries/main/app"))
    // The archive otherwise drops the execute bit, leaving a launcher that cannot start
    filesMatching(listOf("**/bin/*", "**/lib/runtime/lib/jexec", "**/lib/runtime/lib/jspawnhelper")) {
        permissions { unix("rwxr-xr-x") }
    }
    compression = Compression.GZIP
    archiveFileName.set("CloudStream-linux-x64.tar.gz")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}

// ---- Windows build, cross-assembled on Linux ----
// jpackage cannot target Windows from Linux, so the zip is assembled by hand: app jars with Windows
// Skiko natives swapped in, a Temurin Windows JRE, and a launcher. Output: CloudStream-windows-x64.zip
val winJreUrl = "https://api.adoptium.net/v3/binary/latest/17/ga/windows/x64/jre/hotspot/normal/eclipse"
val winBuildDir = layout.buildDirectory.dir("windows")

val downloadWindowsJre by tasks.registering {
    val jreDir = winBuildDir.map { it.dir("jre") }
    val url = winJreUrl
    outputs.dir(jreDir)
    notCompatibleWithConfigurationCache("downloads at execution time")
    doLast {
        val target = jreDir.get().asFile.also { it.deleteRecursively(); it.mkdirs() }
        val zip = File(target.parentFile, "jre.zip")
        uri(url).toURL().openStream().use { input -> zip.outputStream().use { input.copyTo(it) } }
        ZipFile(zip).use { z ->
            z.entries().asSequence().forEach { e ->
                // The archive has one top-level folder like jdk-17.0.x-jre; flatten it
                val rel = e.name.substringAfter('/', "")
                if (rel.isEmpty() || e.isDirectory) return@forEach
                val out = File(target, rel).also { it.parentFile.mkdirs() }
                z.getInputStream(e).use { i -> out.outputStream().use { i.copyTo(it) } }
            }
        }
        zip.delete()
    }
}

val stageWindowsApp by tasks.registering(Sync::class) {
    dependsOn(downloadWindowsJre, "jvmJar")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    into(winBuildDir.map { it.dir("CloudStream") })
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
    from(project.file("src/windows-launcher")) { into("") }
}

tasks.register<Zip>("packageWindowsZip") {
    group = "distribution"
    description = "Portable Windows x64 build (unzip, run CloudStream.bat), assembled on Linux"
    from(stageWindowsApp)
    archiveFileName.set("CloudStream-windows-x64.zip")
    destinationDirectory.set(layout.buildDirectory.dir("distributions"))
}
