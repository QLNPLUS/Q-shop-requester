# Independent shared font scale (density3-font1, experimental)

The client-only optional presentation consumes ShopUi.fontRoleTokensPx, fontRoleTokens(localScale), densityCandidates, and formalHeaderHeight. Ui Lib alone owns the preference (0.75–1.50, default 1.0) and its semantic role caps. The default physical body/button/description cap is 18, heading 24 and description line 25. There is no addon-local scale, alternate static cap, or forced shrink to make a control fit.

Both physical and effective projected role receipts participate in the layout key, in addition to density. A change in physical typography masked by integer rounding of the density body cap still remeasures geometry. Native EditBox receives the same committed body cap. A quickcraft lease is not moved during a transition; the native menu closes rather than permitting mixed positions.

The shared formalBandForTransform reserves the heading and actual trailing-control ink before subsequent native screen coordinate rounding. This matters for the prior GUI4 / local zoom 1.1266 / font 0.75 issue: independently rounded heading bands could be 24px before the shared correction, insufficient for 18px title + 6px gap + 1px line. Geometry tests now verify the actual transformed screen-space band and trailing gap, not merely the pre-rounded logical dimensions.

Canonical library fixtures (actual frozen JAR SHA-256, not a reimplementation):
- Forge 1.20.1: D5986365EDF7BB061BB453C5F033F455F303B6C8E04BF5FF8871C6A5AF793C19
- NeoForge 1.21.1: DA8587F5BC10322BBEAB636D13A814A53B773D2A3D37D737B8201DFFD6EF03FE

Requester measures Claim/Unit/Tab, Choose and toggle captions, and formal heading-width constraints using the shared localized text-width interface. If side columns would clip static controls, the settings content becomes a stacked viewport, keeping exact role sizes. Full-width real rows scroll when height is insufficient, and an off-viewport native edit input is inactive; no original slot pitch/index is changed. Long dynamic item/player names remain subject to the shared label elision contract. The native 4-slot subgroup's fixed width can constrain the title room; its real slots are not widened to simulate a text-only adjustment.

The exact CPU proof ran independently on Java17 Forge and Java21 NeoForge with the library hashes above: 762,839 assertions each, 378 safe accepted workspaces (342 side, 36 stacked), 84 scrolling stress cases, eight whole-profile alternatives, 54 safe native fallbacks. Accepted by font factor 0.75/1.0/1.50 = 132/132/114. It also verified 1,386 actual merchant projections across local zooms 0.8 / 1 / 1.1266 / 1.5, the raw-role cache-key rounding regression, the 60 native index/pitch invariants, and fully reachable settings controls. Label widths in the CPU stress matrix are measured-length budgets; actual English and Chinese UI font rendering/transactions are separate in-game acceptance.

An infeasible layout falls back to its original native screen after exhausting the shared density profiles; an unsafe slot lease closes instead. Previously frozen density2 artifacts are not overwritten.
