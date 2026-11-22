import com.android.build.api.dsl.ApplicationExtension
import java.io.File
import java.net.URI
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    // Kept on the script classpath so the Android target can be enabled with
    // -PenableAndroid=true without making it mandatory for desktop builds.
    alias(libs.plugins.androidApplication) apply false
}

val enableAndroid = providers.gradleProperty("enableAndroid")
    .map { it.toBoolean() }
    .getOrElse(false)

if (enableAndroid) {
    // Opt-in: desktop users do not need an Android SDK installed.
    apply(plugin = "com.android.application")
}

val generatedDopResources = layout.buildDirectory.dir("generated/dopResources")
val generatedAssets = layout.buildDirectory.dir("generated/packaging")

/**
 * Linux installers need a Linux `ciadpi`, which is not stored in the repository.
 * With `-PdownloadByeDpi=true` the official ByeDPI release is downloaded and
 * unpacked into the generated resources during the build. The runtime itself
 * never downloads anything. CI enables this flag for the Linux job.
 */
val downloadByeDpi = providers.gradleProperty("downloadByeDpi")
    .map { it.toBoolean() }
    .getOrElse(false)
val byedpiVersion = providers.gradleProperty("byedpiVersion").getOrElse("0.17.3")
val hostIsLinux = System.getProperty("os.name").orEmpty().lowercase().contains("linux")

/**
 * jpackage reads its @argfile as UTF-8 while the plugin writes it with the
 * platform charset. Copy installer icons into the (ASCII) build directory so
 * packaging also works when the project lives in a non-ASCII folder.
 */
val prepareAssets = tasks.register("prepareAssets") {
    group = "distribution"
    description = "Copies installer icons into the build directory"

    val sourceDir = layout.projectDirectory.dir("src/desktopMain/resources")
    val outputDir = generatedAssets
    inputs.dir(sourceDir)
    outputs.dir(outputDir)

    doLast {
        val destination = outputDir.get().asFile.apply { mkdirs() }
        listOf("icon.ico", "icon.png").forEach { name ->
            val source = sourceDir.file(name).asFile
            if (source.isFile) {
                source.copyTo(File(destination, name), overwrite = true)
            }
        }
    }
}

/**
 * Copies the user-supplied ByeDPI binary, the preset list and the TGWSproxy project
 * from `dop/` into the desktop resource tree. Nothing is downloaded or compiled.
 *
 * The TGWSproxy Python project is packed into a single zip so it can be extracted
 * into the per-user runtime directory on first launch (a jar cannot execute files).
 */
val prepareByeDPI = tasks.register("prepareByeDPI") {
    group = "distribution"
    description = "Copies dop/ciadpi, dop/presets.js and dop/tg-ws-proxy into desktop resources"

    val dopDir = rootProject.layout.projectDirectory.dir("dop")
    val outputDir = generatedDopResources
    inputs.dir(dopDir)
    inputs.property("downloadByeDpi", downloadByeDpi)
    inputs.property("byedpiVersion", byedpiVersion)
    outputs.dir(outputDir)

    doLast {
        val source = dopDir.asFile
        val outRoot = outputDir.get().asFile
        outRoot.deleteRecursively()
        val dest = outRoot.resolve("dop")
        dest.mkdirs()

        if (!source.isDirectory) {
            logger.warn("prepareByeDPI: $source does not exist; desktop resources will be empty")
            return@doLast
        }

        listOf("ciadpi.exe", "ciadpi", "presets.js", "byedpi.bat").forEach { name ->
            val file = source.resolve(name)
            if (file.isFile) {
                val copy = file.copyTo(dest.resolve(name), overwrite = true)
                if (name == "ciadpi") {
                    copy.setExecutable(true, false)
                }
            }
        }

        val linuxBinary = dest.resolve("ciadpi")
        if (downloadByeDpi && hostIsLinux && !linuxBinary.isFile) {
            val assetVersion = byedpiVersion.replaceFirst(Regex("^0\\."), "")
            val url = "https://github.com/hufrea/byedpi/releases/download/v$byedpiVersion/" +
                "byedpi-$assetVersion-x86_64.tar.gz"
            logger.lifecycle("prepareByeDPI: downloading ByeDPI $byedpiVersion for Linux from $url")
            val archive = File(outRoot, "byedpi-linux.tar.gz")
            val extracted = File(outRoot, "byedpi-linux").apply { mkdirs() }
            try {
                URI(url).toURL().openStream().use { input ->
                    archive.outputStream().use { output -> input.copyTo(output) }
                }
                val tar = ProcessBuilder(
                    "tar", "-xzf", archive.absolutePath, "-C", extracted.absolutePath
                ).inheritIO().start()
                if (!tar.waitFor(60, TimeUnit.SECONDS) || tar.exitValue() != 0) {
                    throw GradleException("tar failed for $url")
                }
                val binary = extracted.walkTopDown()
                    .firstOrNull { it.isFile && it.name == "ciadpi" }
                    ?: throw GradleException("ciadpi not found in $url")
                binary.copyTo(linuxBinary, overwrite = true).setExecutable(true, false)
                logger.lifecycle("prepareByeDPI: Linux ciadpi ${linuxBinary.length()} bytes")
            } finally {
                archive.delete()
                extracted.deleteRecursively()
            }
        }

        val tgProject = source.resolve("tg-ws-proxy")
        if (tgProject.isDirectory) {
            val zipFile = dest.resolve("tg-ws-proxy.zip")
            ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
                tgProject.walkTopDown()
                    .filter { it.isFile }
                    .forEach { file ->
                        val relative = file.toRelativeString(tgProject).replace('\\', '/')
                        val excluded = relative.startsWith("tests/") ||
                            relative.startsWith("docs/") ||
                            relative.startsWith("packaging/") ||
                            relative.startsWith(".github/") ||
                            relative.split('/').any { it == "__pycache__" } ||
                            relative.endsWith(".pyc") ||
                            relative in setOf(
                                ".dockerignore",
                                ".gitattributes",
                                ".gitignore",
                                "Dockerfile",
                                "macos.py",
                            )
                        if (!excluded) {
                            zip.putNextEntry(ZipEntry("tg-ws-proxy/$relative"))
                            file.inputStream().use { input -> input.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
            }
            logger.lifecycle("prepareByeDPI: packed ${zipFile.length()} bytes of TGWSproxy")
        } else {
            listOf("tgwsproxy", "tgwsproxy.exe").forEach { name ->
                val file = source.resolve(name)
                if (file.isFile) {
                    file.copyTo(dest.resolve(name), overwrite = true)
                    if (!name.endsWith(".exe")) dest.resolve(name).setExecutable(true, false)
                }
            }
        }

        logger.lifecycle("prepareByeDPI: resources ready in $dest")
    }
}

/**
 * Convenience entry points: one command per OS instead of remembering every
 * jpackage target. The actual work is still done by the Compose plugin.
 */
tasks.register("packageWindows") {
    group = "distribution"
    description = "Builds MSI and EXE installers (must run on Windows)"
    dependsOn(tasks.matching { it.name == "packageMsi" || it.name == "packageExe" })
    doFirst {
        if (!System.getProperty("os.name").orEmpty().lowercase().contains("win")) {
            throw GradleException("packageWindows must run on Windows")
        }
    }
}

tasks.register("packageLinux") {
    group = "distribution"
    description = "Builds DEB and AppImage packages (must run on Linux)"
    dependsOn(tasks.matching { it.name == "packageDeb" || it.name == "packageAppImage" })
    doFirst {
        if (!hostIsLinux) {
            throw GradleException("packageLinux must run on Linux; use the CI workflow or a Linux machine")
        }
        val ciadpi = rootProject.layout.projectDirectory.dir("dop").file("ciadpi").asFile
        if (!ciadpi.isFile && !downloadByeDpi) {
            logger.warn(
                "packageLinux: dop/ciadpi is missing. The package will start without Aether. " +
                    "Add the Linux ByeDPI binary to dop/ or run with -PdownloadByeDpi=true."
            )
        }
    }
}

kotlin {
    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    if (enableAndroid) {
        androidTarget {
            compilerOptions {
                jvmTarget.set(JvmTarget.JVM_17)
            }
        }
    }

    sourceSets {
        val commonMain by getting {
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.material3)
                implementation(compose.materialIconsExtended)
                implementation(compose.ui)
                implementation(libs.kotlinx.coroutines.core)
                // The ported Android UI reads and writes JSON backups.
                implementation("org.json:json:20240303")
                implementation("com.google.zxing:core:3.5.3")
            }
        }

        val desktopMain by getting {
            resources.srcDir(generatedDopResources)
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.kotlinx.coroutines.swing)
            }
        }

        val desktopTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }

        if (enableAndroid) {
            val androidMain by getting {
                dependencies {
                    implementation(libs.androidx.activity.compose)
                }
            }
        }
    }
}

if (enableAndroid) {
    extensions.configure<ApplicationExtension> {
        namespace = "com.localbypass.app"
        compileSdk = 35
        buildToolsVersion = "34.0.0"

        defaultConfig {
            applicationId = "com.localbypass.app"
            minSdk = 24
            targetSdk = 35
            versionCode = 11407
            versionName = "1.14.7"
        }

        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_17
            targetCompatibility = JavaVersion.VERSION_17
        }

        sourceSets.getByName("main") {
            manifest.srcFile("src/androidMain/AndroidManifest.xml")
        }
    }
}

tasks.matching {
    it.name == "createDistributable" ||
        it.name == "runDistributable" ||
        it.name.startsWith("package")
}.configureEach {
    dependsOn(prepareAssets)
}

tasks.matching { it.name == "desktopProcessResources" }.configureEach {
    dependsOn(prepareByeDPI)
}
tasks.matching { it.name == "packageDistributionForCurrentOS" }.configureEach {
    dependsOn(prepareByeDPI)
}
tasks.matching { it.name == "createDistributable" }.configureEach {
    dependsOn(prepareByeDPI)
}

compose.desktop {
    application {
        mainClass = "com.localbypass.app.MainKt"
        jvmArgs += listOf("-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8")

        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb, TargetFormat.AppImage)
            packageName = "LocalBypass"
            packageVersion = "1.14.8"
            description = "LocalBypass"
            copyright = "(c) 2026 LocalBypass"
            vendor = "LocalBypass"

            modules(
                "java.desktop",
                "java.prefs",
                "java.management",
                "java.logging",
                "jdk.unsupported",
            )

            windows {
                menuGroup = "LocalBypass"
                shortcut = true
                dirChooser = true
                perUserInstall = true
                upgradeUuid = "7f1f0e5a-4a4f-4a1c-9f7e-1140714b0001"
                iconFile.set(layout.buildDirectory.file("generated/packaging/icon.ico"))
            }

            linux {
                packageName = "localbypass"
                debMaintainer = "localbypass@users.noreply.github.com"
                menuGroup = "Network"
                appCategory = "Network"
                shortcut = true
                iconFile.set(layout.buildDirectory.file("generated/packaging/icon.png"))
            }
        }
    }
}
