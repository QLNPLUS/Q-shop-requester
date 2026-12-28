# Formal settings V2: single-frame responsive business form

Experimental client-only upgrade from the previously frozen SMALL-host candidate.
Matching UI Lib source 584449b04c610d7130d5167760802fdd86dc0ba4 and QShop core
b2a8885edb968aa34d9b9a4b3fa1f5f210db1e72 (workspace3-formal1).
Both Forge 1.20.1 and NeoForge 1.21.1 are built. Exact previous packages,
published branches, and server/menu/network/transaction data are untouched.

## Shared geometry and visual contract

- One formal settings frame owns all outer glass, symmetric negotiated inset,
  title row, full-width one-physical-pixel divider, body, two unframed true
  columns or stacked sections, and a single scrollbar inside its right inset.
  Internal groups have no additional backdrop or individual exterior border.
- Consume the real shared UiFormalHeader and UiFormColumns receipts through
  the cached optional ShopUi API. Formal row size is the actual maximum of
  native trailing controls and heading height; title/marker/buttons orient on
  one centered row. Divider gap compact/default/comfortable = 10/12/16 physical
  px, following section = 14/18/24 nominal physical px from the committed
  shared plan. Peer gaps remain within a group.
- Two-pass geometry: first shared frame/actual column probe; owner supplies
  measured domain row minima/copy heights; shared columns commit projected
  rows and one natural scroll range; the final centered frame uses that natural
  height and verifies the same measured widths. No second per-column frame
  inset. Short column remains natural and scrolls in the same task.
- Independent UI Lib settings and retained Sightplane host SMALL settings modal
  use the same form planner; host live parent menu, item slots, profile/preset,
  scroll and real selection callbacks are unchanged. Settings owns no native
  slot writes; existing Items workspace remains independently projected.
- Actual top title and semantic nested captions are prevalidated by the same
  shared non-drawing formalHeaderFits receipt before accepting a candidate.
  The measured actual click rectangles are also the native widget rectangles.
- Old compatible core without V2 methods still uses V1; incompatible/new core
  without matching required library, absent library or opt-out uses stock.
  No hard runtime dependency on Sightplane UI Lib or host is introduced.
- Settings delegates retain original authorization and native EditBox
  responder/filter/focus/selection, business state, application/cancellation
  behavior and real close/settlement. Nothing changes authoritative payloads.

CPU proofs exercise actual matching library methods, 9 window sizes down to
600x500, GUI scales 1 through 4, three densities, global fontScale .75/1/1.5,
long-label measurements, stacked/natural-scroll and deliberately impossible
no-fit. Prior original V1 matrix also passes against the previous exact UI
Lib. Integrated game verification is coordinated separately, not inferred
from CPU fixtures.
## Requester

Keep Ownership/Target then Automation/Notifications domain groups; the
native 20-unit avatar and 16-unit target item preview preserve their previous
native media sizes. Existing displayed owner/target/status lines use the
committed column width and same library text cap. Real purchase/supply slots
and player backpack/hotbar remain IDs 0-59 and separate server slot policies.

The actual merchant roster also uses the shared formal title metrics, full
actual projected heading and centered page-label rectangle. No protocol or
merchant selection/search/page/cancel callback changed; true row and footer
buttons retain actual native hitboxes. Header/body and body/footer gaps are
semantic sections. Whole-screen legacy path remains only for unavailable or
unsafe optional presentation; no new fake list or trade execution.

Per loader:
- Prior V1 CPU: 764,716 checks, 378 layouts, 1,386 merchant rosters, 432 modal
  receipts, with original native pitch, scrolling, roles and geometry.
- Formal V2: 648 no-slot host settings modals, 528 independent workspaces,
  1,034 side-by-side, 142 stacked, 140 shared-scroll, 510 exact previously
  viable native item origin/coordinate matches, 1 safe no-fit. 1,848 actual
  fractional projected formal merchant header measurements, physical row and
  divider requirements checked. Both full builds passed, Forge reobfuscation,
  Requester automation 13, interval 25,099, Neo parity 33, picker 24 and
  settings header 1,980.
- All 38 non-client class bytes match prior SMALL-host r2 frozen JAR exactly.