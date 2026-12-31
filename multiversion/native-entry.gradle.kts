// The outer build uses Stonecutter only for target selection. Keep the target's
// original loader plugins, native wrapper, Java toolchain and source transforms.
val nativeNode = project.name
val entry = rootDir.resolve("native_entry.py").absolutePath
val python = providers.gradleProperty("entryPython").orElse(if (System.getProperty("os.name").startsWith("Windows")) "python" else "python3")
tasks.register<Exec>("nativePlan") {
    group = "native entry"
    description = "Print the resolved native build for $nativeNode without building or publishing."
    commandLine(python.get(), entry, "plan", nativeNode)
}
tasks.register<Exec>("nativeCheckBuild") {
    group = "native entry"
    description = "Run native check and build, never a release, for $nativeNode."
    val args = mutableListOf(python.get(), entry, "build", nativeNode)
    mapOf("entryCore" to "--core", "entryReference" to "--reference", "entryJdk" to "--jdk",
          "entryJade" to "--jade", "entryMavenMirror" to "--maven-mirror").forEach { (key, flag) ->
        providers.gradleProperty(key).orNull?.let { args.addAll(listOf(flag, it)) }
    }
    if (providers.gradleProperty("entryOffline").orNull == "true") args.add("--offline")
    commandLine(args)
}
