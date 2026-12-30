# Changelog

## [2.1.4]

- Optionally routes short Requester purchase results, access-denied messages and picker feedback to Bubble-anyway when the client supports its business-notice API.
- Retains existing notification settings and original chat/actionbar fallback without Bubble. If both notification channels are enabled, the two messages carry one event ID.
- No new mod dependency, server packet, trade behavior or command-output change.

## [2.1.1-beta.1] - 2026-12-14

### Minecraft 26.2, 26.3 and 26.4 · Fabric and NeoForge

- Added six targets for the Requester. Pick an offer in QShop without buying it, then automate purchases into the output slots. Selected offers keep their identity across reordering. Hidden offers and unmet requirements pause purchases.
- Updated the selector and Settings inputs for 26.3 and 26.4 and localized the shop and category names in offer previews.
- Install QShop 2.3.3-beta.1 for the **same Minecraft version and loader**, and install both mods on the client and server. Use Java 25 and add Fabric API on Fabric. KubeJS and FTB integrations are not supported on these six targets.
- Do not use Jade 26.4.1 with NeoForge 26.4.0.31-beta: Jade fails during client startup.

---

### Minecraft 26.2、26.3、26.4 · Fabric 和 NeoForge

- 新增六个平台。通过 QShop 选择交易时不会立即购买；启用后，收购箱自动将购得的物品放入输出槽。商店重排后仍能找到原交易，交易被隐藏或条件不满足时会暂停收购。
- 适配 26.3、26.4 的鼠标与键盘输入，交易预览中的商店名和分类名使用客户端语言。
- 客户端与服务端均需安装相同游戏版本和加载器的 QShop 2.3.3-beta.1 和收购箱，使用 Java 25。Fabric 另需 Fabric API。这六个平台暂不支持 KubeJS 和 FTB 联动。
- NeoForge 26.4.0.31-beta 请勿安装 Jade 26.4.1，该组合会在 Jade 初始化时导致客户端启动失败。

## [2.1.0]

### Added

- Choose an offer from QShop's native shop and category screens without making a purchase. The Requester keeps the chosen offer's stable identity when shops or offers are reordered.
- New Settings tabs and clearer owner, claim, and interval controls. The Requester now has a spruce crate model with a delivery slot and a pickup drawer.

### Changed

- The selector and automated trading honor QShop's Requester visibility and requirements. Offline trading continues for a public offer or when FTB Quests can verify the owner's completion; uncertain, revoked, hidden, or stale targets pause without taking currency or items.
- Requires the matching loader's QShop 2.3.0 or later, below 3.0. Update Requester on both the client and server. Existing storage and legacy target loading are preserved.

### 新增

- 使用 QShop 原生商店与分类界面选择交易，选择时不会发起购买。商店或条目重新排序后，收购箱仍按稳定标识识别已选交易。
- 更新设置标签、所有者信息、认领按钮与交易间隔输入。收购箱换用带投递口和取货抽屉的云杉木箱模型。

### 调整

- 选择器与自动交易遵守 QShop 的收购箱可见性和资格要求。公开交易，或 FTB Quests 能确认所有者已完成任务的交易，可以在离线时继续；资格不明、被撤销、交易被隐藏或目标失效时暂停，不扣货币或物品。
- 需要对应加载器的 QShop 2.3.0 或更高版本（低于 3.0）。客户端和服务端的收购箱都需更新，现有存档和旧目标读取方式保留。

## [2.0.1] - 2026-12-09

### Fixed

- Forge 1.20.1 / NeoForge 1.21.1: offline and command-backed Requester trades use the same live QShop quote for affordability, payment or payout, and market volume. Random Market V2 no longer settles at the base price after the market has moved.
- If funds are insufficient at the live quote, or the market is still catching up, the Requester does not deduct items or currency or record a purchase against limits.
- Requires QShop 2.2.0 or later, below 3.0. Existing Requester block settings, player data, and packet protocol are unchanged.

### 修复

- Forge 1.20.1 / NeoForge 1.21.1：离线及带指令的收购箱交易使用同一次 QShop 实时报价检查余额、扣款或发放货币，并记录成交量。随机市场 V2 波动后，不再按基础价结算。
- 余额不足以支付实时报价，或市场仍在补算时，不扣除物品或货币，也不累计限购次数。
- 需要 QShop 2.2.0 或更高版本（低于 3.0）。收购箱设置、玩家数据与通信协议不变。

## [2.0.0] - 2026-12-08

### Added

- Full compatibility with QShop 2.0.0: supports multi-item and multi-currency trades, dynamic pricing (real-time price settlement and trade-count volume tracking), currency symbols, and QShop's `enableDecimalCurrency` setting.

### Changed

- Updated required QShop dependency range to `[2.0.0,3.0)` and bumped the network protocol version to `5`.
- Upgraded NeoForge 1.21.1 trading backend to `QShopAddonApi#trade` with 2-line target details display.

### Fixed

- Fixed the settings tab background layout (`owner_background.png` alignment and item-tab background guard).

### 中文

- 全面适配 QShop 2.0.0：支持多物品与多货币交易、动态价格（实时动态价结算与按交易次数累计）、货币符号及 `enableDecimalCurrency` 小数开关。
- 依赖的 QShop 版本范围更新为 `[2.0.0,3.0)`，网络协议升级至 `5`。
- 修复设置页背景布局异常问题（`owner_background.png` 尺寸对齐与物品页背景保护）。

## [1.6.1] - 2026-12-07

### Fixed

- Redstone power now shuts a requester down: the request timer pauses instead of continuing to run.
- Jade shows a red `Redstone off` state instead of a green `Enabled` state while the block is powered.

### 中文

- 修复红石信号无法关停收购箱的问题：被充能时请求倒计时暂停，不再继续运行。
- 方块被充能时 Jade 显示红色「红石关停」，而不是绿色的「启用」。

## [1.6.0] - 2026-12-06

### Added

- Added a Jade overlay that shows the requester working state (enabled / disabled) and the countdown to the next request.
- The working state is colour-coded: green when enabled, red when disabled.

### 中文

- 新增 Jade 悬浮信息：显示收购箱的工作状态（启用 / 禁用）与下次请求倒计时。
- 工作状态用颜色标记：绿色 = 启用，红色 = 禁用。

## [1.5.2] - 2026-11-02

### Forge 1.20.1

### Fixed

- Fixed the requester counting zero available items when a requested item has no NBT tag but the same item inside the requester carries an empty tag.


## [1.5.1] - 2026-10-04

### Forge 1.20.1

### Fixed

- Fixed compatibility with QShop 1.8.3 limit resets based on Minecraft world days.

## [1.5.0] - 2026-09-25

### Forge 1.20.1

### Added

- Added an optional owner-only access setting. Denied attempts show the Action Bar message `该收购箱仅归属玩家可打开`.
- Applied the supplied GUI offsets as the default layout.

### Changed

- Kept the original background on the item page and used the extended background on the settings page.

## [1.4.0] - 2026-09-01

### Forge 1.20.1

### Added

- Added redstone control so any adjacent redstone signal pauses automatic purchases.
- Added Chinese and English messages for every automatic trade failure status.

### Fixed

- Restored the trade interval input focus after selecting a shop entry.

## [1.3.0] - 2026-08-31

### Forge 1.20.1

### Added

- Restored requester ownership synchronization in the Forge client menu.
- Added the owner avatar, name, online status, and Claim button to the settings page.
- Added server-side claiming that transfers ownership to the player using the requester.
- Added requester owner widgets to the Forge layout debug editor.

### Changed

- Bumped the Forge network protocol for the ownership payload.

## [1.1.1] - 2026-08-31

### Added

- Added a shaped recipe using two iron ingots and one barrel to craft a requester.

### Fixed

- Matched requester block hardness, explosion resistance, sound, and tool requirements to the vanilla barrel.

## [1.1.0] - 2026-08-26

### Added

- Changed requester target selection to show shops first and open the QShop interface for entry selection.
- Added support for BUY, SELL, BARTER, and COMMAND entries in automatic trading.
- Added online and offline handling for supplied items, currency balances, commands, and purchase limits.
- Updated the requester integration to build against QShop 1.2.2.

## [1.0.1] - 2026-08-23

### Added

- Added complete requester block properties, including wood map color, wood sounds, explosion resistance, and axe mining support.
- Added the requester block to the `mineable/axe` block tag.
- Added an explicit block particle texture for the requester block.
- Added EMI compatibility for the settings screen to prevent hidden EMI item areas from receiving hover and tooltip interactions.
- Added a CurseForge link for the QShop dependency to the project description.
- Added the `qshop_requester-common.toml` configuration file with the F8 layout debug mode disabled by default.

### Fixed

- Preserved purchased and supplied inventory contents as block drops when the requester is removed.
- Kept automatic trading limited to one shop transaction unit per configured interval.

## [1.0.0]

- Initial release of QShop Requester.
