plugins {
    id("com.android.application") version "9.2.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.10" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.10" apply false
    id("com.google.devtools.ksp") version "2.2.10-2.0.2" apply false
}

// On Windows with non-ASCII workspace paths (e.g. Chinese folder names), JDK 21 @argfile
// reads Gradle test worker classpaths using the OS ANSI codepage instead of UTF-8.
// Redirecting build outputs to an ASCII path on D: ensures 100% reliable unit tests & builds.
val hasNonAsciiPath = rootDir.absolutePath.any { it.code > 127 }
if (hasNonAsciiPath) {
    val asciiBuildRoot = file("E:/yancuoce_build")
    layout.buildDirectory.set(asciiBuildRoot.resolve("root"))
    subprojects {
        layout.buildDirectory.set(asciiBuildRoot.resolve(project.name))
    }
}
