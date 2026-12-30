# Requester 26.2, 26.3 and 26.4 (Beta 1)

Each `platforms/<loader>-<mc>` is a standalone Java 25 project. Build one JAR
for each exact Minecraft/loader pair. Keep the existing projects and the
common module present in the checkout: they are source inputs, not binary
dependencies to install. Only the Requester, QShop and normal loader/API
JARs for the chosen target belong in the game instance.

| Minecraft | Fabric Loader / API | NeoForge | Jade Fabric / NeoForge (optional) |
|---|---|---|---|
| 26.2 | 0.20.1 / 0.161.2+26.2 | 26.2.0.95 | ue8CO97w / GBES6etT |
| 26.3 | 0.20.1 / 0.169.4+26.3 | 26.3.0.118 | 71CTWqdE / dVB8U7Td |
| 26.4 | 0.20.1 / 0.169.4+26.4 | 26.4.0.31-beta | b5M4b86v / eVIimVHY |

**Jade compatibility:** Do not install Jade 26.4.1 with NeoForge 26.4.0.31-beta.
That combination fails during Jade client initialization. The Jade artifact in
the table is a compile-only input, not a required runtime dependency.

The matching QShop core for this beta is `2.3.3-beta.1`.
Build and check from the target project directory, for example:

```powershell
cd platforms/fabric-26.4
$jar = 'D:/examples/qshop-fabric-26.4-2.3.3-beta.1.jar'
.\gradlew.bat build "-PqshopJar=$jar" "-PqshopJarSha256=<expected SHA-256>"
```

Substitute the actual JAR and its known digest. The SHA check is optional;
the loader and Minecraft metadata checks are always run. Supply
`-PrequesterJadeJar=<file>` for an offline build with a local, SHA-checked
Jade JAR; otherwise Gradle resolves the target-specific Modrinth file.
Set `CI=true` to use NeoForge's prepatched Minecraft binaries. Gradle
`build` includes the shared interval and automation checks and the native
loader checks. Build output: `build/libs/qshop-requester-<loader>-<mc>-2.1.1-beta.1.jar`.
Do not distribute a QA mod, a development world, or combined JARs.

## Source layout

- `sources.gradle` selects one version of each native class before compilation.
  It reuses compatible 26.1.2 sources, the small existing Fabric 1.21.1
  helper set, shared UI, resources and Java-only business rules. There is no
  source rewriting, version detection at runtime, or copy of QShop in the JAR.
- `262` vs `263-264` handles input key codes, removal of the legacy block
  codec override and NeoForge config scope. `262-263` vs `264` covers GUI
  extraction, slot widgets, menu registration and block sounds. The 26.4
  Settings page removes the slot widgets, not just the slot artwork.
- NeoForge uses native transaction-capable container wrappers. Sided
  automation can insert into the supply slots from above/the sides and
  extract only from the purchased slots below. Internal trades use unrestricted
  wrappers on those same containers; the two inventories are not duplicated.
- The Requester picker keeps stable IDs, validates against the live shop,
  and filters for both owner and viewer. A hidden parent vetoes an explicitly
  shown child. Missing quest/stage providers must **not** authorize a gated
  purchase. This branch adds no KubeJS or FTB integration. Jade is optional;
  compiling its plugin does not by itself validate in-game tooltip rendering.

## Release checks beyond compilation

On a fresh world for each target, run the paired JARs on a dedicated server.
Check independent supply/purchase hoppers, stack components, offer reorder
and deletion, blocked requirements and hidden tabs. Verify a mixed debit
against the wallet and both inventories, including insufficient funds,
full output and personal-limit replay; stop, restart the same world, and verify
no duplicate delivery. Exercise the native client picker and Settings tab
with an owner and a second player; verify correct slot focus on page changes.
This series does not promise cross-version save conversion.
