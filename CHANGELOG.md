# Changelog

Release notes are grouped by Minecraft loader when a release supports both Forge and NeoForge.

## Unreleased

- Forge 1.20.1 / NeoForge 1.21.1: Requester now uses one authoritative QShop quote for affordability, settlement and market volume in offline and command-backed trades. The market must be ready before items, balances or limits can change.
- These builds require QShop 2.2.0 or later (below 3.0). Earlier QShop versions do not supply the quote API. Existing Requester block settings, player data and packet protocol are unchanged.

- Forge 1.20.1 / NeoForge 1.21.1：离线及带指令的交易以同一次 QShop 报价检查余额、结算并记录成交量；市场追赶历史周期时不扣钱、不扣物品，也不计入限购。
- 修复版需要 QShop 2.2.0 或更高版本（低于 3.0）。旧版 QShop 不提供此报价接口。收购箱设置、玩家数据与通信协议不变。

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

### NeoForge 1.21.1

### Fixed

- Fixed the requester counting zero available items when a requested item carries no `custom_data` component but the same item inside the requester carries an empty one.


## [1.5.1] - 2026-10-04

### NeoForge 1.21.1

### Fixed

- Fixed compatibility with QShop 1.8.3 limit resets based on Minecraft world days.

## [1.5.0] - 2026-09-25

### NeoForge 1.21.1

### Added

- Added an optional owner-only access setting. Denied attempts show the Action Bar message `该收购箱仅归属玩家可打开`.
- Applied the supplied GUI offsets as the default layout.

### Changed

- Kept the original background on the item page and used the extended background on the settings page.

## [1.4.0] - 2026-09-01

### NeoForge 1.21.1

### Added

- Added redstone control so any adjacent redstone signal pauses automatic purchases.
- Added Chinese and English messages for every automatic trade failure status.

### Fixed

- Restored the trade interval input focus after selecting a shop entry.

## [1.3.0] - 2026-08-31

### NeoForge 1.21.1

### Changed

- Aligned the NeoForge artifact version with the Forge 1.3.0 release.

### Forge 1.20.1

- Restored requester ownership synchronization, owner display, and Claim button behavior in the Forge project.

## [1.2.1] - 2026-08-31

### NeoForge 1.21.1

### Added

- Added a shaped recipe using two iron ingots and one barrel to craft a requester.

### Fixed

- Matched requester block hardness, explosion resistance, sound, and tool requirements to the vanilla barrel.

## [1.2.0] - 2026-08-28

### NeoForge 1.21.1

### Added

- Added requester ownership information to the settings page with the owner avatar, name, and online status.
- Added a Claim button that transfers requester ownership to the player using the container.
- Added server-side ownership synchronization for all players viewing the same requester box.
- Added owner controls to the requester layout debug editor.
- Bumped the network protocol for the new owner synchronization payload.

### Changed

- Kept requester ownership changes independent from the shop entry selection list.
- Preserved requester settings and UUID-based shop, tab, and entry targets when ownership is claimed.

### Forge 1.20.1

- No Forge 1.20.1-specific change was included in this NeoForge workspace entry.

## [1.1.1] - 2026-08-27

### Changed

- Switched requester targets from numeric shop, tab, and entry indexes to stable shop, tab, and entry UUIDs.
- Added automatic migration for requester blocks created before version 1.1.1.
- Made shop reordering and entry reordering safe for existing requester targets.
- Updated the shop selection and network synchronization flow to preserve UUID-based targets.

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
