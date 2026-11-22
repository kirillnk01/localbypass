plugins {
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.androidApplication) apply false
}

/*
 * jlink (used by Compose Desktop packaging) reads its @argfile as UTF-8, while
 * the Compose Gradle plugin writes it with the platform charset on Windows.
 * A project located in a non-ASCII folder (for example "Проект по умолчанию")
 * therefore breaks `createDistributable`/`packageMsi`.
 *
 * Keep sources where they are and move only build outputs to an ASCII path.
 * Build outputs are cached by Gradle anyway; the final installers still appear
 * under composeApp/build/... -> see the path printed by the packaging task.
 */
val nonAsciiProjectPath = rootDir.absolutePath.any { it.code > 127 }
if (nonAsciiProjectPath) {
    val baseRoot = System.getenv("LOCALAPPDATA")
        ?.takeIf { it.isNotBlank() }
        ?.let { File(it, "LocalBypassBuild") }
        ?: File(System.getProperty("user.home"), ".localbypass-build")
    val suffix = rootDir.absolutePath.hashCode().toUInt().toString(16)
    subprojects {
        layout.buildDirectory.set(File(baseRoot, "$suffix/${project.name}"))
    }
}
