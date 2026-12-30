# SMALL host ABI2 retention (smallhost1r3)

The previous r2 game-client observation proved initial native admission succeeds:
NeoForge Requester, SellBox block and temporary command opened with exact stock
coordinates (slot zero 8,18), registered=true, the complete 67-int admission
descriptor, and the original menu's 60 or 63 actual slots. The next game tick
the Host had actually moved slot zero to 351,31; the same stock-only descriptor
correctly refused, and the Host fell back. The old verification path conflated
one-time stock admission with retaining an already-positioned genuine menu.
Forge also recorded actual initial adoption then fallback; the opening witness
already had restored stock coordinates, so the same observation alone does not
establish its exact internal failure stage.

ABI version 2 has a required separate registerRetention(Class, Predicate)
callback. Only the matching Host is admitted; old ABI1/no host preserves the
existing independent UI Lib or stock route.

- The initial descriptor still demands actual current menu, exact real slot
  count/order/class/handler/player-inventory role identities, exact original
  stock coordinates, no carried stack/independent binding/unsafe screen.
- The retain callback rechecks current actual menu/retained origin identity,
  optional UI enablement, exact live slot class/index/handler/local/container
  role identity and no independent slot lease. It intentionally does not
  assume stock x/y, nor does it reinterpret a genuine Host's active carried
  item/quickcraft. The Host separately validates actual retained Slot
  identities and projected coordinates against its committed receipt.
- When actual Host settings are open, only the no-slot hosted modal may
  remain active; genuine nested Requester picker state is allowed. Returning
  from the entire modal (including opt-out/fallback) immediately cancels
  a still-live same-menu picker token using the existing server protocol,
  never a second native container close. The command SellBox has no modal.
- Incoming Requester state and SellBox owner/settings packets still resolve
  the retained original same-menu object, update data/editor if present,
  and do not call ordinary init, mount or any slot coordinate writer.
- Both old-visual and formal1 settings branches get the identical narrow
  ABI patch. The business/server/menu/network/packet classes and all
  production geometry classes compare byte-for-byte against their own
  previous frozen JARs. No new GUI shape, native slot authority, item/amount
  semantics or sale settlement is introduced.
- Both target loaders' full builds passed in each visual branch. Actual
  host ABI2 native retention, modal/picker/close and real profile/scroll
  remain subject to independently coordinated game acceptance, not inferred
  solely from this source fix.

Prior actual opening-witness evidence is preserved in the independent
smallhost1r2-admission-neo and -forge acceptance runs. Previous JARs and
release branches remain untouched.