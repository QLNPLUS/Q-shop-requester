# Build an existing loader / Minecraft target

The default local and CI development entry is `python build_mod.py` from the checkout root. The same command works on Windows and Linux, from any working directory when invoked by path. It selects an actual Stonecutter node and then runs the original loader wrapper's **clean, check and build**, followed by inspection of the effective native project/compiler. It never publishes, changes versions or modifies release receipts.

```sh
python build_mod.py list
python build_mod.py plan fabric-1.21.4
python build_mod.py build fabric-1.21.4
# Addons require a matching *released Core* for this exact loader/MC:
python build_mod.py build fabric-1.21.4 --core /path/to/locked-core.jar
```

Set `JAVA25_HOME` for the outer wrapper. Set `JAVA17_HOME`, `JAVA21_HOME`, `JAVA25_HOME`, or pass `--jdk` for the selected native compiler. A Java 25 controller does **not** upgrade an older mod's bytecode. Use Python 3.11+ and the native project's normal Maven repositories. For an existing local pinned input use `--jade` or `--maven-mirror`. `--offline` applies to both Gradle layers after dependencies have been cached.

For migrations expected to preserve behavior, use `verify` instead of `build`. It additionally checks every class/resource within the candidate against the frozen release (only the legacy manifest timestamp exceptions documented in [SHADOW-ENTRY](SHADOW-ENTRY.md)). Use `--reference /path/to/released-product.jar` and, for addons, `--core /path/to/matching-core.jar`; or use a portable input store:

```sh
python build_mod.py verify fabric-1.21.4 --artifacts /path/to/jars
```

The store is read-only: `core/<locked-name>.jar`, `requester/<locked-name>.jar`, `sellbox/<locked-name>.jar`. No specific drive, QA tree or sibling checkout is a project dependency. Only the selected files are opened; wrong filenames alone cannot satisfy the SHA check. A normal development build deliberately does **not** require new code to reproduce an old release.

**Source of truth:** the native platform directories determine supported nodes; the release lock pins reference bytes, not a second build registry. Six direct roots and eighteen derived targets preserve their own wrappers, JDK and loader source transforms. Early 1.21.4/5/8, later 1.21.10/11 and 26.x are selected individually. Do not infer their source roots from version ordering or the name of a shared script: `plan` prints the exact node's real route. No extra MC targets are created.

**Rollback and CI:** the original `multiversion/native_entry.py` commands and all individual native Gradle wrappers still work independently, including when the outer controller is unavailable. Normal pull requests check the native registry and all Stonecutter selectors, then run a real representative controller build. The read-only “Check Stonecutter build controller” workflow can build any supported target manually, including optional release-payload verification. Historical baseline checks and gated publishing remain separate; this workflow cannot upload a release.
