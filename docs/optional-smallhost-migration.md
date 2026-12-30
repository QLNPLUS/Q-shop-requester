# Optional Sightplane SMALL-container integration (client experiment)

This client-only experiment targets Minecraft 1.20.1 Forge and 1.21.1 NeoForge.
It calls the real Sightplane host `dev.coverstep.ExternalContainerUi` v1 API via
cached MethodHandles; neither UI Lib nor host is a required mod dependency.
The common dependencies for the candidate are QShop font1 (fae3dfb) and
Sightplane SMALL host r2 / UI Lib (ee6c00c), using the manifest from
`smallhost1r2-freeze-ee6c00c`. Public release binaries and
other MultiVersion source paths are untouched.

- Valid matching host + enabled theme + native, proven slots: the ordinary
  host SMALL storage and player inventory profile is the actual presentation.
  Layout, edit presets, scroll and slot projection are owned by the host.
- Host absent, unsupported, disabled, rejected profile or non-native topology:
  the already implemented standalone UI Lib container remains available.
  If UI Lib/QShop theme is absent or off, native stock GUI behavior remains.
- Settings are a second-level fixed responsive overlay delegated to the same
  original screen, not another free-layout window. It uses the approved
  shared-geometry form, density/font-scale choices, one centered panel glass,
  full-width formal titles, and actual native EditBox. It has no item panes,
  no slot-remapping lease, no persisted free-layout position. Closing it
  reveals the same live host canvas and native menu. Host rejects input
  through the overlay and verifies all live slot identities/coordinates at
  modal boundaries; it may safely refuse an unsuitable modal.
- Settings forms keep the existing ownership and server validation semantics.
  A genuine container close keeps the original settlement/close path; neither
  opening nor returning from a modal issues a native container close.
- Unclaimed/offline avatar fallback uses Minecraft's actual loader-specific
  DefaultPlayerSkin asset API instead of a guessed Steve path. A known online
  owner's actual PlayerInfo remains preferred.

Current freeze: production source changes are limited to client screens,
presentation-only adapters, optional client routing, tests and isolated
platform source selection; no server menu, block entity, packet format,
permission, persistence or transaction implementation changed. Actual loaded
game tests and screenshots are independently coordinated with integrated QA;
the CPU receipts are not substitutes for that game acceptance.
## Requester topology and selection

The descriptor is exactly 67 ints: version 1, width 9, height 3,
24 native storage slots, 27 visual-cell indices, 36 real player-slot indices.
Each 9-cell row is purchased IDs 0–11 in cols 0–3, a hole -1 in col 4,
supplied IDs 12–23 in cols 5–8. No fake slot. The purchased slot class and
handler retain their native no-place restriction; supply is still the original
handler, and player backpack/hotbar stay native indices 24–50 and 51–59.
Admission compares exact class, menu identity, slot index, handler/container
identity, native local slot index and original coordinates. Carry/drag refuse.

The same client screen receives real server state packets while the host is
active through the originalFor API. Existing Requester picker token, actual
same-menu stable shop/tab/entry UUID callbacks and server authorization are
preserved. Merchant and QShop picker screens are nested host modal children.
Back/cancel/select return to retained settings; true close cancels a live
same-menu picker token, not the native container. The separate readonly
QShop Inspector upgrade is implemented by core and is compatible with these
existing callbacks.

Both endpoint builds passed (including Forge reobfuscation). Actual shared
geometry per endpoint: 764,716 checks; 378 independent item layouts (342 wide,
36 stacked), 84 scrolling, 54 safe no-fit, 1,386 roster cases and 432 centered
settings modals with zero slot coordinates. Native automation 13 checks,
interval 25,099; Neo parity 33, picker rules 24 and settings header 1,980.
All 38 non-client production class bytes per endpoint match density3-font1
frozen artifact exactly (RequesterClient is explicitly client-only).