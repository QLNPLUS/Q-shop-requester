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
