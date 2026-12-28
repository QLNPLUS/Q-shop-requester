# Requester optional UI — workspace2 experiment

Targets Minecraft 1.20.1 Forge and 1.21.1 NeoForge only. Use the matching
experimental QShop build and Sightplane UI Library with the workspace1 API.
The matching library is optional. If absent, incompatible, disabled by the
QShop client preference, too small to fit safely, or the native slot binding
cannot be proven, Requester uses its original interface. Neither the Sightplane
host nor the Config Mod is required. The library remains unnecessary on servers.

## Design

- A single title header and two equal page tabs belong to both the stock and
  settings pages. Its already-inset content band uses the shared below-title rule, with a peer gap between the tab bottoms and the rule. Storage and player inventory are the two ordinary UI Lib
  container panes: side by side when possible, otherwise vertically stacked.
  The hotbar remains with the player inventory. Header and pane rectangles are passed once, before any content, to the shared UI Lib scene-glass batch (standard Gaussian, tint and physical frame), without a second FIELD panel. No additional stock card,
  corner motif, faux item slot, or simulated trade status is introduced.
- Settings are one bordered glass body with plain sections rather than a
  rectangle for every row. Ownership and the selected order form the first
  group: actual owner avatar/name/status, existing Claim action, real selected
  item and offer/shop/tab, and the native Choose trade flow. The second group
  holds the original interval editor plus the unit and the three existing
  notification/access settings. Labels are left aligned, checkbox states are
  right aligned, and input/unit share a row height. Interactive controls use the common 36px preferred height and 28px compact minimum, converted at the actual GUI scale and never reduced below the native text editor requirement. The compatible mode constructs the library's real UiTextField EditBox; its own input frame is the only input fill, and original responders/filter/permissions still own the actual value. The original mode retains the original EditBox. Settings groups reserve measured shared section-header bands where they fit; this never changes the canonical stock slot map. The two groups share the
  UI Lib pane gutter in wide view; narrow view stacks them. The shared formal panel header draws the full content-width rule **below** each title (one physical pixel); each following section starts after its standard peer gap. Title markers, slot frames and settings labels/actions are anchored to the same content edge, without double inset. Section gaps use
  the common semantic token, or the existing peer gap if needed to preserve
  every control in an exceptionally compact viewport.
- The merchant roster selects the same real server-supplied shop records and
  order. One bordered panel, no per-row translucent panel, equal-width footer
  controls, common glyphs, heading and separator. The picker provides its actual pane receipt to the QShop root glass lifecycle and does not call the native full-screen blur in the compatible path. The actual title, trailing page control and content rows are projected exactly once from the committed QShop zoom into screen coordinates before shared paint, including the one-pixel full-width rule. The real item icon and original native Button hit-testing remain in their original local matrix. The roster grows in height to accommodate the same control tokens and reverts to the original modal if neither supported height fits. Native Buttons still own
  their entire hit rectangles, scrolling, keyboard navigation, narration,
  previous/next/cancel and selection callbacks.

## Safety and source isolation

The menu, real inventory handlers, slot IDs/types/order, prices, owner and
permission checks, packets, world data and server behavior have not changed.
The shared QShop native-slot adapter has an opaque client capture token. It
validates identical Slot references and current coordinates, installs all 60
positions atomically, verifies the actual fields, and restores every original
coordinate when opted out or removed. A failed restoration closes the screen
rather than allowing a mixed visible/input geometry. Resize re-applies a
verified complete map; a transition during native quick-craft closes safely.
The settings page does not forward mouse dragging, release or hover into its
hidden inventory. The original screen remains the fallback.

The platform `src/main/java` screens remain the unchanged reusable native
baseline. UI2 overlays live only in the two supported platforms'
`src/sightplaneClient/java` source trees. Their shared presentation helpers
live in `common/src/sightplaneClient/java`. The early 1.21.4/5/8 adapters
continue to consume the original sources, never the experimental clients.
A Gradle check verifies that only one chosen screen class enters each target.

## Local verification

Build checks include 44,945 workspace-receipt assertions from 21 real UI Lib
geometry outputs (19 side by side, 2 stacked), including all 60 native slot
hit bounds, both pages, settings control geometry, roster and invalid receipts.
`python tools/verify-requester-presentation.py` checks fresh JVM optional API
fixtures: absent, old, UI1-only host, UI2-controls1 host lacking the newer glass/input contract, UI2-controls2 host lacking the below-rule contract, enabled/off-on, and an incompatible
runtime failure with restoration still available. The shared native-slot
adapter was separately exercised with real mapped Forge/NeoForge Slot classes
and against the production-reobfuscated Forge SRG coordinate field names.
The additional shared-library measureBelow geometry smoke exercised 300 title bands including the roster and the real trailing tab controls, with deterministic width fixtures (not a rendered glyph measurement). Actual Minecraft graphical, multiplayer and transaction acceptance is the
separate integrated QA gate, not inferred from these checks.
