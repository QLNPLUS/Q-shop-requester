plugins { java }
// Phase 1 selects existing native builds; no Requester Java sources are generated here.

// A read-only plan and an explicit, optional native check/build per Stonecutter node.
apply(from = rootDir.resolve("native-entry.gradle.kts"))
