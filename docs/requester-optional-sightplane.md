# Requester optional UI (experimental)

Applies only to **Minecraft 1.20.1 Forge and 1.21.1 NeoForge** in this branch. Keep each JAR with its matching Minecraft and loader. Only the client presentation was changed. No additional required dependency, item ID, network packet, permission, price, inventory, or saved-data format is introduced.

## When it applies

Install the matched optional-UI QShop build and a compatible Sightplane UI Library to use the themed view. The client preference in QShop controls all adopting screens. Turning it off, not installing the library, or using an old host without the presentation API displays the original Requester screens. The Sightplane host and Config Mod are not required. No display library is required on the server.

The addon's typed adapter is bound **once** on the client. It checks the host's live preference when rendering, and turns itself off for the session if an incompatible API fails. No menu/network/server class loads this adapter. The addon does not duplicate UI Lib code.

For source reuse, the enhanced screens live under the two platforms' `src/sightplaneClient/java` directories; the original `src/main/java` files intentionally remain unchanged. The early NeoForge 1.21.4, 1.21.5 and 1.21.8 generators continue adapting only those original screens without a presentation bridge. Each supporting target runs `verifyRequesterPresentationSources` to catch duplicates and source leakage.

## Owned surfaces

| Entry | Rendering and layout | Unchanged interaction |
|---|---|---|
| Requester → Items | Bordered panel with library typography and slots; both purchase/supply sections, player inventory, hotbar and page tabs. | Each cell is drawn from a real active menu slot at its actual x/y. Native stack rendering, tooltips, clicks and quick-move remain in the menu. |
| Requester → Settings | Responsive owner/target and automation groups. Bordered side-by-side panels on wide windows; a single stacked panel on narrow ones. Live owner, status, target item and description, interval entry and unit, permissions and notification controls. | The original server-synchronized state determines enablement, ownership and values. Native edit box, keyboard input, draft/save behavior and network calls stay unchanged. |
| Choose Trade → Merchant picker | One bordered library modal. Items are preview icons, not invented inventory slots. Whole rows select a merchant; focus and hover are outlined, idle rows have no extra background. Previous, next, cancel, empty state and page indicator retain native behaviors. | Same native button bounds and callbacks, scroll, narration, cancellation and async selection. The actual offer picker belongs to the QShop host, via its normal requester-picker entry. |

### Layout conventions carried forward

- The settings form is split only if two full 176-unit groups, the usual pane gutter and both outer margins fit. Spacing comes from the current UI Lib tokens at the current GUI scale. If the compact form would clip tabs, switch the two section gaps *together* to the established peer-gap size. No private theme is introduced.
- The valid slot plane remains untouched. Headings are laid out around it, not vice versa. Hover and focus indicate selection without creating additional translucent row panels.
- Input hit boxes, paint and tab bounds use the same geometry; no drawing method sends a packet or calculates the price. Untranslated merchant identifiers are data, while interface labels use the host/addon translations already used by the original views.

## Verification

Both targeted Gradle builds run the multiversion Requester checks plus 2,800 compact/wide layout assertions each (GUI scales 1–4, including 320×240). NeoForge also runs the native registry/codec, picker and owner-header parity checks. `python tools/verify-requester-presentation.py` uses a fresh JVM for each optional-API fixture: missing, old binary signature, working with live off/on, and runtime linkage failure. JVM fixtures do not constitute graphical or multiplayer QA.

For in-game QA use the actual Requester block: claim or visit as an unauthorized player, check the 12 purchase/12 supply + 36 player slots, enter/leave the settings tab, edit interval and unit, open/cancel a merchant, choose an actual synced offer, and check returned state and stock on the server. Repeat with the library removed and with the presentation manually disabled. Capture both locales and a narrow and wide viewport. Publication and additional loader/version ports are separate from this experiment.
