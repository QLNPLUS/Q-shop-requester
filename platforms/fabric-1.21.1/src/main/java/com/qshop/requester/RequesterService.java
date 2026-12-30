package com.qshop.requester;

import com.qshop.api.CurrencyMath;
import com.qshop.api.CurrencyService;
import com.qshop.api.QShopAddonApi;
import com.qshop.api.TradeResult;
import com.qshop.currency.CurrencyRegistry;
import com.qshop.data.QShopSavedData;
import com.qshop.kubejs.QShopTradeEvents;
import com.qshop.shop.CurrencyAmount;
import com.qshop.shop.DynamicPricing;
import com.qshop.shop.Shop;
import com.qshop.shop.ShopCommand;
import com.qshop.shop.ShopEntry;
import com.qshop.shop.ShopEntryType;
import com.qshop.shop.ShopManager;
import com.qshop.trade.DynamicPricingService;
import com.qshop.trade.TradeService;
import com.qshop.trade.ItemHelper;
import net.fabricmc.fabric.api.transfer.v1.item.InventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.component.DataComponents;
import com.qshop.wallet.IWallet;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class RequesterService {
    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(RequesterService.class);
    public static final ResourceLocation SOURCE = ResourceLocation.fromNamespaceAndPath(
            RequesterMod.MODID, "auto_request");
    private static final int UNITS_PER_CYCLE = RequesterAutomation.UNITS_PER_CYCLE;

    private RequesterService() {}

    public static void request(RequesterBlockEntity box) {
        if (box.owner() == null || box.getLevel() == null || box.getLevel().getServer() == null) return;
        MinecraftServer server = box.getLevel().getServer();
        ServerPlayer owner = server.getPlayerList().getPlayer(box.owner());
        if (owner != null) {
            requestOnline(box, owner);
        } else {
            tradeOffline(box, server, box.owner());
        }
    }

    private static void requestOnline(RequesterBlockEntity box, ServerPlayer owner) {
        if (box.shopId().isBlank()) {
            notifyFailure(box, owner, Component.translatable("qshop_requester.message.no_target"));
            return;
        }
        MinecraftServer server = owner.getServer();
        RequesterTarget target = RequesterTarget.resolve(box);
        if (target == null) {
            notifyFailure(box, owner, failureReason(TradeResult.Status.ENTRY_NOT_FOUND));
            return;
        }
        Shop shop = target.shop();
        ShopEntry entry = target.entry();
        if (!RequesterQShopBridge.visible(server, owner.getUUID(), target)) {
            notifyFailure(box, owner, failureReason(TradeResult.Status.REQUIREMENTS_NOT_MET));
            return;
        }

        TradeResult result;
        if (entry.commands.isEmpty() && entry.type != ShopEntryType.COMMAND) {
            result = QShopAddonApi.trade(owner, InventoryStorage.of(box.supplied(), null),
                    InventoryStorage.of(box.purchased(), null), shop.id,
                    target.tab().uuid, target.entry().uuid, UNITS_PER_CYCLE, SOURCE, box.getBlockPos());
        } else {
            result = tradeWithHandlers(box, server, owner, owner.getUUID(), shop, entry,
                    target.tabIndex(), target.entryIndex());
        }
        if (result.isSuccess()) notifySuccess(box, owner, result.getTotalItems());
        else notifyFailure(box, owner, failureReason(result.getStatus()));
    }

    private static TradeResult tradeOffline(RequesterBlockEntity box, MinecraftServer server, UUID owner) {
        if (box.shopId().isBlank()) return failure(TradeResult.Status.INVALID_ARGUMENT);
        RequesterTarget target = RequesterTarget.resolve(box);
        if (target == null) return failure(TradeResult.Status.ENTRY_NOT_FOUND);
        if (!RequesterQShopBridge.visible(server, owner, target)) {
            return failure(TradeResult.Status.REQUIREMENTS_NOT_MET);
        }
        return tradeWithHandlers(box, server, null, owner, target.shop(), target.entry(),
                target.tabIndex(), target.entryIndex());
    }

    private static TradeResult tradeWithHandlers(RequesterBlockEntity box, MinecraftServer server,
                                                  ServerPlayer onlineOwner, UUID owner, Shop shop,
                                                  ShopEntry entry, int tabIndex, int entryIndex) {
        if (Transaction.isOpen()) return failure(TradeResult.Status.FAILED);
        String key = limitKey(shop, tabIndex, entryIndex, entry);
        String period = entry.reset.periodKey(server);
        int units = availableUnits(server, owner, entry, key, period);
        if (units <= 0) return failure(TradeResult.Status.LIMIT_REACHED);
        if (onlineOwner != null && !QShopTradeEvents.postBefore(onlineOwner, shop,
                tabIndex, entryIndex, entry, UNITS_PER_CYCLE)) {
            return failure(TradeResult.Status.CANCELLED);
        }

        List<ItemStack> payItems = TradeService.mergeItems(entry.effectivePayItems());
        List<CurrencyAmount> payCurrencies = TradeService.mergeCurrencies(entry.effectivePayCurrencies());
        List<ItemStack> rewardItems = TradeService.mergeItems(entry.effectiveRewardItems());
        List<CurrencyAmount> rewardCurrencies = TradeService.mergeCurrencies(entry.effectiveRewardCurrencies());

        // Use the same native pricing side, starting volume and market multiplier for the whole cycle.
        var quote = DynamicPricingService.capture(server, owner, shop, tabIndex, entryIndex, entry);
        if (!quote.ready()) {
            return TradeResult.failure(TradeResult.Status.FAILED, UNITS_PER_CYCLE,
                    "Market history is catching up; retry on the next requester cycle");
        }

        var input = InventoryStorage.of(box.supplied(), null);
        var output = InventoryStorage.of(box.purchased(), null);
        for (ItemStack item : payItems) {
            units = Math.min(units, countItems(input, item) / item.getCount());
        }
        if (units <= 0) return failure(TradeResult.Status.NOT_ENOUGH_ITEMS);

        for (CurrencyAmount currency : payCurrencies) {
            double balance = balance(server, onlineOwner, owner, currency.currencyId());
            units = Math.min(units, quote.affordable(currency.currencyId(), balance, currency.amount(), units));
        }
        if (units <= 0) return failure(TradeResult.Status.NOT_ENOUGH_CURRENCY);

        units = capacityUnitsAll(output, rewardItems, units);
        if (units <= 0) return failure(TradeResult.Status.NO_SPACE);

        Map<String, Double> oldBalances = new LinkedHashMap<>();
        double primaryTotalPrice = 0D;
        boolean committed = false;
        // Both item legs stage in one Fabric transaction. The UUID wallet is a separate
        // authority: compensate any money already changed if the item transaction aborts.
        try {
            try (Transaction transaction = Transaction.openOuter()) {
                for (ItemStack item : payItems) {
                    if (!extractMatching(input, item, (long) item.getCount() * units, transaction)) {
                        return failure(TradeResult.Status.NOT_ENOUGH_ITEMS);
                    }
                }
                for (ItemStack item : rewardItems) {
                    long amount = (long) item.getCount() * units;
                    if (output.insert(variant(item), amount, transaction) != amount) {
                        return failure(TradeResult.Status.NO_SPACE);
                    }
                }
                for (CurrencyAmount currency : payCurrencies) {
                    String id = currency.currencyId();
                    oldBalances.putIfAbsent(id, balance(server, onlineOwner, owner, id));
                    double cost = quote.total(id, currency.amount(), true, units);
                    if (primaryTotalPrice == 0D) primaryTotalPrice = cost;
                    if (cost > CurrencyMath.EPSILON && !withdraw(server, onlineOwner, owner, id, cost, box.getBlockPos())) {
                        return failure(TradeResult.Status.NOT_ENOUGH_CURRENCY);
                    }
                }
                for (CurrencyAmount currency : rewardCurrencies) {
                    String id = currency.currencyId();
                    oldBalances.putIfAbsent(id, balance(server, onlineOwner, owner, id));
                    double gain = quote.total(id, currency.amount(), false, units);
                    if (primaryTotalPrice == 0D) primaryTotalPrice = gain;
                    if (gain > CurrencyMath.EPSILON && !deposit(server, onlineOwner, owner, id, gain, box.getBlockPos())) {
                        return failure(TradeResult.Status.FAILED);
                    }
                }
                transaction.commit();
                committed = true;
            }
        } catch (RuntimeException failure) {
            LOGGER.warn("Requester transaction at {} raised an exception (items committed: {})",
                    box.getBlockPos(), committed, failure);
            if (!committed) return failure(TradeResult.Status.FAILED);
        } finally {
            if (!committed && !oldBalances.isEmpty()) {
                restoreCurrencies(server, onlineOwner, owner, oldBalances);
            }
        }

        finishTrade(server, owner, entry, key, period, units);
        DynamicPricingService.recordVolume(server, owner, shop, tabIndex, entryIndex, entry, units, quote);
        if (entry.dynamicPricing != null && entry.dynamicPricing.isActive()
                && (entry.dynamicPricing.scope == DynamicPricing.Scope.GLOBAL
                || entry.dynamicPricing.hasRandomVolumeImpact()
                || (entry.dynamicPricing.isRandomMode() && entry.dynamicPricing.randomV2))) {
            ShopManager.broadcastShopUpdate(shop);
        }

        int itemsPerUnit = itemsPerUnit(entry);
        if (!entry.commands.isEmpty()) {
            executeCommands(server, onlineOwner, owner, shop, entryIndex, entry, units, primaryTotalPrice);
        }
        if (onlineOwner != null) {
            QShopTradeEvents.postAfter(onlineOwner, shop, tabIndex, entryIndex, entry, units,
                    itemsPerUnit * units, units < UNITS_PER_CYCLE);
        }
        return TradeResult.success(UNITS_PER_CYCLE, units, itemsPerUnit * units, primaryTotalPrice);
    }

    private static int availableUnits(MinecraftServer server, UUID owner, ShopEntry entry,
                                      String key, String period) {
        int units = UNITS_PER_CYCLE;
        if (entry.globalLimit > 0) {
            units = RequesterAutomation.capUnits(units, entry.globalLimit,
                    QShopSavedData.get(server).globalCounts.getCount(key, period));
        }
        if (entry.playerLimit > 0) {
            units = RequesterAutomation.capUnits(units, entry.playerLimit,
                    CurrencyService.INSTANCE.getLimitCount(server, owner, key, period));
        }
        return units;
    }

    private static void executeCommands(MinecraftServer server, ServerPlayer onlineOwner, UUID owner,
                                        Shop shop, int entryIndex, ShopEntry entry, int units, double actualTotal) {
        String playerName = onlineOwner == null
                ? server.getProfileCache().get(owner).map(profile -> profile.getName()).orElse(owner.toString())
                : onlineOwner.getGameProfile().getName();
        int commandRuns = entry.type == ShopEntryType.COMMAND ? units : 1;
        int commandUnits = entry.type == ShopEntryType.COMMAND ? 1 : units;
        int commandItems = entry.type == ShopEntryType.COMMAND
                ? itemsPerUnit(entry) : itemsPerUnit(entry) * units;
        String primaryCurrency = entry.currencyId == null ? "" : entry.currencyId;
        if (primaryCurrency.isEmpty()) {
            var pc = entry.effectivePayCurrencies();
            if (!pc.isEmpty()) primaryCurrency = pc.get(0).currencyId();
            else {
                var rc = entry.effectiveRewardCurrencies();
                if (!rc.isEmpty()) primaryCurrency = rc.get(0).currencyId();
            }
        }
        String commandPrice = CurrencyRegistry.format(primaryCurrency, actualTotal);
        for (int run = 0; run < commandRuns; run++) {
            for (ShopCommand command : entry.commands) {
                if (command.command == null || command.command.isBlank()) continue;
                String text = command.command
                        .replace("%player%", playerName)
                        .replace("%player_uuid%", owner.toString())
                        .replace("%shop%", shop.id)
                        .replace("%shop_uuid%", shop.uuid == null ? "" : shop.uuid.toString())
                        .replace("%entry%", String.valueOf(entryIndex))
                        .replace("%units%", String.valueOf(commandUnits))
                        .replace("%items%", String.valueOf(commandItems))
                        .replace("%price%", commandPrice)
                        .replace("%currency%", primaryCurrency)
                        .replace("%multiplier%", String.valueOf(commandUnits));
                try {
                    CommandSourceStack source = onlineOwner == null
                            ? server.createCommandSourceStack().withPermission(command.op ? 4 : 0)
                            : new CommandSourceStack(onlineOwner, onlineOwner.position(),
                            onlineOwner.getRotationVector(), onlineOwner.serverLevel(),
                            command.op ? 4 : 0, playerName, onlineOwner.getDisplayName(), server, onlineOwner);
                    if (command.silent) source = source.withSuppressedOutput();
                    server.getCommands().performPrefixedCommand(source, text);
                } catch (RuntimeException ignored) {
                    // Match Q-shop: a failed reward command does not roll back the trade.
                }
            }
        }
    }

    private static int itemsPerUnit(ShopEntry entry) {
        return entry.getCount();
    }

    private static void finishTrade(MinecraftServer server, UUID owner,
                                       ShopEntry entry, String key, String period, int units) {
        if (entry.playerLimit > 0) {
            CurrencyService.INSTANCE.getWallet(server, owner).addLimitCount(key, units, period);
        }
        if (entry.globalLimit > 0) {
            QShopSavedData data = QShopSavedData.get(server);
            data.globalCounts.addCount(key, units, period);
            data.setDirty();
        }
    }

    private static String limitKey(Shop shop, int tabIndex, int entryIndex, ShopEntry entry) {
        return entry.uuid != null && !entry.uuid.isEmpty()
                ? shop.id + "|" + entry.uuid : shop.id + "|" + tabIndex + "|" + entryIndex;
    }

    private static double balance(MinecraftServer server, ServerPlayer onlineOwner, UUID owner,
                                  String currency) {
        return onlineOwner != null ? CurrencyService.INSTANCE.getBalance(onlineOwner, currency)
                : CurrencyService.INSTANCE.getBalance(server, owner, currency);
    }

    private static boolean withdraw(MinecraftServer server, ServerPlayer onlineOwner, UUID owner,
                                    String currency, double amount, BlockPos pos) {
        if (amount <= 0) return true;
        return onlineOwner != null
                ? CurrencyService.INSTANCE.withdraw(onlineOwner, currency, amount, SOURCE, pos, false)
                : CurrencyService.INSTANCE.withdraw(server, owner, currency, amount, SOURCE, pos, false);
    }

    private static boolean deposit(MinecraftServer server, ServerPlayer onlineOwner, UUID owner,
                                   String currency, double amount, BlockPos pos) {
        if (amount <= CurrencyMath.EPSILON) return true;
        double before = balance(server, onlineOwner, owner, currency);
        double expected = CurrencyMath.add(before, amount, CurrencyRegistry.decimalsOf(currency));
        double after;
        if (onlineOwner != null) {
            after = CurrencyService.INSTANCE.deposit(onlineOwner, currency, amount, SOURCE, pos, false);
        } else {
            after = CurrencyService.INSTANCE.deposit(server, owner, currency, amount, SOURCE, pos, false);
        }
        return after + CurrencyMath.EPSILON >= expected;
    }

    private static void restoreCurrencies(MinecraftServer server, ServerPlayer onlineOwner, UUID owner,
                                          Map<String, Double> oldBalances) {
        for (Map.Entry<String, Double> kv : oldBalances.entrySet()) {
            if (onlineOwner != null) {
                CurrencyService.INSTANCE.set(onlineOwner, kv.getKey(), kv.getValue(), SOURCE, null, false);
            } else {
                CurrencyService.INSTANCE.set(server, owner, kv.getKey(), kv.getValue(), SOURCE, null, false);
            }
        }
    }

    private static int capacityUnitsAll(Storage<ItemVariant> output, List<ItemStack> rewards, int units) {
        if (rewards.isEmpty()) return units;
        int low = 0, high = units;
        while (low < high) {
            int mid = low + (high - low + 1) / 2;
            boolean fits = true;
            // No commit: every reward observes capacity staged by earlier rewards.
            try (Transaction simulation = Transaction.openOuter()) {
                for (ItemStack item : rewards) {
                    long amount = (long) item.getCount() * mid;
                    if (output.insert(variant(item), amount, simulation) != amount) { fits = false; break; }
                }
            }
            if (fits) low = mid;
            else high = mid - 1;
        }
        return low;
    }

    private static int countItems(Storage<ItemVariant> input, ItemStack target) {
        int count = 0;
        for (var view : input.nonEmptyViews()) {
            if (ItemHelper.sameItem(view.getResource().toStack(), target)) {
                count += (int) Math.min(Integer.MAX_VALUE - count, view.getAmount());
            }
        }
        return count;
    }

    private static boolean extractMatching(Storage<ItemVariant> input, ItemStack target, long amount,
                                           Transaction transaction) {
        var variants = new LinkedHashSet<ItemVariant>();
        for (var view : input.nonEmptyViews()) {
            if (ItemHelper.sameItem(view.getResource().toStack(), target)) variants.add(view.getResource());
        }
        for (ItemVariant matched : variants) {
            amount -= input.extract(matched, amount, transaction);
            if (amount == 0) return true;
        }
        return false;
    }

    private static ItemVariant variant(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.isEmpty()) return ItemVariant.of(stack);
        ItemStack normalized = stack.copy();
        normalized.remove(DataComponents.CUSTOM_DATA);
        return ItemVariant.of(normalized);
    }
    private static TradeResult failure(TradeResult.Status status) {
        return TradeResult.failure(status, UNITS_PER_CYCLE, status.name());
    }

    private static Component failureReason(TradeResult.Status status) {
        String suffix = switch (status) {
            case INVALID_ARGUMENT -> "invalid_argument";
            case SHOP_NOT_FOUND -> "shop_not_found";
            case TAB_NOT_FOUND -> "tab_not_found";
            case ENTRY_NOT_FOUND -> "entry_not_found";
            case UNSUPPORTED_ENTRY -> "unsupported_entry";
            case REQUIREMENTS_NOT_MET -> "requirements_not_met";
            case CANCELLED -> "cancelled";
            case LIMIT_REACHED -> "limit_reached";
            case NOT_ENOUGH_CURRENCY -> "not_enough_currency";
            case NOT_ENOUGH_ITEMS -> "not_enough_items";
            case NO_SPACE -> "no_space";
            case FAILED, SUCCESS -> "failed";
        };
        return Component.translatable("qshop_requester.message.failure." + suffix);
    }

    private static void notifySuccess(RequesterBlockEntity box, ServerPlayer owner, int totalItems) {
        if (!box.showActionBarNotification() && !box.showChatNotification()) return;
        Component message = RequesterNotices.mark(Component.translatable("qshop_requester.message.trade_success", totalItems));
        if (box.showActionBarNotification()) owner.displayClientMessage(message, true);
        if (box.showChatNotification()) owner.sendSystemMessage(message);
    }

    private static void notifyFailure(RequesterBlockEntity box, ServerPlayer owner, Component reason) {
        if (!box.showActionBarNotification() && !box.showChatNotification()) return;
        Component message = RequesterNotices.mark(Component.translatable("qshop_requester.message.trade_failed", reason));
        if (box.showActionBarNotification()) owner.displayClientMessage(message, true);
        if (box.showChatNotification()) owner.sendSystemMessage(message);
    }
}
