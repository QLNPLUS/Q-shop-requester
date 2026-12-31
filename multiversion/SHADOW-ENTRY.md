# Stonecutter shadow build entry (stage 1)

> For current builds and CI, see [the checkout-root build controller](BUILD.md). The native commands below remain available as fallback.

The supported targets are the real native `platforms/<loader>-<exact MC>` projects. The outer Stonecutter build selects a native wrapper; it does not replace Loom, ForgeGradle or NeoForge ModDev, copy Java, or interpret loader source transformations. Six targets have direct native build files; eighteen delegate to the native scripts. Some direct projects also consume shared sources. A “source route” is the native Gradle entry script, not a claim that all Java lives in that directory.

From `multiversion/` (Python 3.11+):

```sh
python3 native_entry.py list
python3 native_entry.py plan fabric-1.21.1
python3 native_entry.py verify
python3 -m unittest -v test_native_entry
bash gradlew :fabric-1.21.1:nativePlan
```

The outer wrapper runs on JDK 25. For the actual build, select the native JDK (17 for 1.20.1, 21 for current 1.21.x, 25 for current 26.x): supply `--jdk`, `JAVA17_HOME` / `JAVA21_HOME` / `JAVA25_HOME`, or a matching `JAVA_HOME`. A stale machine-specific Gradle property cannot silently override the selection.

```sh
# Core: uses the selected target's original wrapper to run clean, check, build.
python3 native_entry.py build fabric-1.21.1 --jdk /path/to/jdk21
# Addons: production Core artifact for THIS loader and exact Minecraft version.
python3 native_entry.py build fabric-1.21.1 --core /path/to/qshop-fabric-1.21.1-2.4.3.jar --jdk /path/to/jdk21
# Equivalent via the Stonecutter node (omit entryCore for Core itself):
bash gradlew :fabric-1.21.1:nativeCheckBuild -PentryJdk=/path/to/jdk21 -PentryCore=/path/to/core.jar
```

Use the native project's normal external dependencies. Optional `--jade`, `--maven-mirror`, `--offline` correspond to `entryJade`, `entryMavenMirror`, `entryOffline`. An explicit `--reference` / `entryReference` verifies every output JAR entry against the exact locked release, permitting only the narrowly defined native manifest build timestamp on three legacy targets, not class/resource differences.

`release-inputs.lock.json` is an immutable **release receipt**, not a second target registry: its target keys must equal the native inventory. It records source revision, CF file ID, production filename, confirmed SHA-256, and the Java bytecode release read from shipped classes. Obtain the Core file from the listed repository/release tag. A renamed file with the wrong bytes, a matching version on the wrong loader, an unknown node, a missing native script or a mismatched JDK fails closed. Regenerate it from verified release receipts, not from whatever happens to be in a test directory: see `python3 refresh_release_lock.py --help`. It checks every local release JAR against the verified manifest and CF file receipt and prints canonical JSON; review the resulting diff before updating the lock. The shared adapter is maintained first in Core and mirrored byte-for-byte in the addons.

Route plans report literal reachable native Gradle scripts; conditional includes are possible inputs, not a trace of what executed. Source selection/transform behavior remains entirely native. The identical small adapter is vendored in the three independent repositories so offline builds never fetch code from another repository. No publication or release workflow, default branch, game feature or dependency declaration is changed by stage 1.

To see the *effective* source roots and compile task graph rather than potential includes, run `python3 native_entry.py inspect <node> --jdk <jdk> [--core <jar>]`. The selected native Gradle evaluates its own build and emits `STONECUTTER_NATIVE_ROUTE=<json>`. The same read-only check after `build` verifies that the resolved compiler really matches the shipped bytecode level.

### Shared picker sources (stage 3)

All 24 supported native projects already compiled the Requester picker bridge, client
picker and optional EMI toggle. They now compile the same three sources once per
target from `common/src/main/java`. Client classes stay in the client package and
retain their existing loader entrypoints; the server bridge does not import them.
The Fabric modern source selector no longer imports copies from the Fabric 1.21.1
tree. No source switch, dependency or release version is added. Network, registration,
inventory, persistence, UI rendering and the version-specific trade adapters remain
native. The native `check` includes the existing stable-ID/session picker assertions.
