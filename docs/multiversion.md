# Requester multiversion integration

This is a local development line, not an active release producer. On-machine and
release target invocations belong to individual wrappers in `platforms/`. The
single-loader release workflows stay in their original branches; representative
Forge workflow sources are archived here as documentation only.

| Target | Java | Native baseline |
|---|---:|---|
| Forge 1.20.1 | 17 | `43222d486aed1101a0e6d2f61d4186cd95427a76` |
| NeoForge 1.21.1 | 21 | `3f0461b006d0a48f0901141e7fef06b28d300f3e` |
| NeoForge 26.1.2 | 25 | official Requester 1.5.2 source `d0b05bb130436b784bd53ad2178a1c4bb0214884` |
| Fabric 1.20.1 | 17 | new loader adapter; no prior released Requester Fabric line |

The Minecraft/loader bindings are kept per target: registry, block inventory
automation, packet serialization, save APIs, and GUI extraction are not
portable. Shared business rules live under `common/` and remain Java 17.
QShop-native selection, authorization and market settlement must match a paired
QShop core artifact for the corresponding target. Do not substitute a jar for a
different loader or a moving branch.

## Local build and compatibility

Each module uses its own wrapper. From that module, use the target JDK and pass
the absolute location of its exact paired QShop 2.3.0 jar:

    ./gradlew --no-daemon -PqshopJar=/absolute/path/to/paired-qshop.jar check build

Use bash for the Unix wrappers, or the individual gradlew.bat on Windows.
Forge additionally runs reobfJar and Fabric build produces the remapped
intermediary artifact, not the dev jar. The 26.1.2 and Fabric picker must pair
with the QShop build that actually exposes requesterPickerProtocol 1; a
version string alone does not make the older core's picker compatible. The
closed-when-missing guard does not use an index or unrestricted shop snapshot
to work around that requirement.

Jade is a compile-only integration and never required for runtime commerce.
Forge and NeoForge 1.21.1 retain their existing adapter. The new NeoForge
26.1.2 and Fabric 1.20.1 modules pin their publisher's optional Jade artifacts
to Modrinth version IDs Pr1h4azo and ahavHbAT, respectively. An offline
developer can pass -PrequesterJadeJar=/absolute/path/to/the/exact/official.jar.
No dependency jar is repackaged. The common tooltip rule suppresses the
countdown at configured 1-19 ticks and shows whole seconds from 20 ticks up.

## Saved state and transaction boundaries

The registry remains qshop_requester:requester (block, item, block entity, menu)
on every target. Existing Forge and 1.21.1 use their native per-target schema;
NeoForge 26.1.2 retains the original ValueIO inventory children, UUID owner,
stable target tuple and legacy shop-id/index fallback. Fabric uses the same
purchased/supplied key separation with vanilla inventories and sided Fabric
Transfer API. Fabric opens no unverified offline playerdata file: QShop's
world-owned UUID currency service and native wallet counters are authoritative.

All ports resolve the real configured target and enforce owner visibility
before taking a quote or settling, then use the once-captured native quote
for availability, payout/debit and market volume. Inputs, outputs, and limits
are distinct; an unresolved/hidden/unauthorized target leaves saved settings
intact. Ordinary QShop shopping is not used as a substitute for the scoped
picker, and selecting a view does not itself buy or sell.
