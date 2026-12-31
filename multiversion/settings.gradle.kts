pluginManagement { repositories { gradlePluginPortal(); mavenCentral(); maven("https://maven.kikugie.dev/releases") } }
plugins { id("dev.kikugie.stonecutter") version "0.10.2" }
rootProject.name = "qshop-requester-multiversion"
stonecutter { create(rootProject) {
    val native = rootDir.parentFile.resolve("platforms").listFiles().orEmpty().filter {
        it.isDirectory && it.resolve("gradlew").isFile && it.resolve("gradle.properties").isFile
    }.sortedBy { it.name }
    require(native.isNotEmpty())
    native.forEach { version(it.name, it.name.substringAfter('-')) }
    vcsVersion = "fabric-1.20.1"
} }
