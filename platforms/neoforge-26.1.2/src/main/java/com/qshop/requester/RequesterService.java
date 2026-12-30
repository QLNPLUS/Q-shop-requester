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
import com.qshop.wallet.IWallet;
import com.qshop.wallet.WalletCapability;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class RequesterService {
    public static final Identifier SOURCE = Identifier.fromNamespaceAndPath(
            RequesterMod.MODID, "auto_request");
    private static final int UNITS_PER_CYCLE = RequesterAutomation.UNITS_PER_CYCLE;
    private static final String FORGE_CAPS_KEY = "ForgeCaps";
    private static final String NEOFORGE_ATTACHMENTS_KEY = "neoforge:attachments";
    private static final String WALLET_CAPABILITY_KEY = "qshop:wallet";
    private static final Object OFFLINE_LIMIT_LOCK = new Object();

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
        RequesterTarget target = box.resolveTarget();
        if (target == null) {
            notifyFailure(box, owner, Component.translatable("qshop_requester.message.no_target"));
            return;
        }
        MinecraftServer server = owner.level().getServer();
        Shop shop = target.shop();
        ShopEntry entry = target.entry();
        if (!RequesterQShopBridge.visible(server, owner.getUUID(), target)) {
            notifyFailure(box, owner, failureReason(TradeResult.Status.REQUIREMENTS_NOT_MET));
            return;
        }
        box.migrateLegacyTarget();
        TradeResult result;
        if (entry.commands.isEmpty() && entry.type != ShopEntryType.COMMAND) {
            result = QShopAddonApi.trade(owner, box.supplied(), box.purchased(), shop.id,
                    target.tabIndex(), target.entryIndex(), UNITS_PER_CYCLE, SOURCE, box.getBlockPos());
        } else {
            result = tradeWithHandlers(box, server, owner, owner.getUUID(), shop, entry,
                    target.tabIndex(), target.entryIndex());
        }
        if (result.isSuccess()) notifySuccess(box, owner, result.getTotalItems());
        else notifyFailure(box, owner, failureReason(result.getStatus()));
    }

    private static TradeResult tradeOffline(RequesterBlockEntity box, MinecraftServer server, UUID owner) {
        RequesterTarget target = box.resolveTarget();
        if (target == null) return failure(TradeResult.Status.ENTRY_NOT_FOUND);
        if (!RequesterQShopBridge.visible(server, owner, target)) {
            return failure(TradeResult.Status.REQUIREMENTS_NOT_MET);
        }
        box.migrateLegacyTarget();
        return tradeWithHandlers(box, server, null, owner, target.shop(), target.entry(),
                target.tabIndex(), target.entryIndex());
    }

    private static TradeResult tradeWithHandlers(RequesterBlockEntity box, MinecraftServer server,
                                                  ServerPlayer onlineOwner, UUID owner, Shop shop,
                                                  ShopEntry entry, int tabIndex, int entryIndex) {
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

        // ---- 校验供给物品、支付货币(含动态价格)与输出容器空间 ----
        for (ItemStack pi : payItems) {
            units = Math.min(units, countItems(box.supplied(), pi) / pi.getCount());
        }
        if (units <= 0) return failure(TradeResult.Status.NOT_ENOUGH_ITEMS);

        for (CurrencyAmount pc : payCurrencies) {
            double bal = balance(server, onlineOwner, owner, pc.currencyId());
            int byBalance = quote.affordable(pc.currencyId(), bal, pc.amount(), units);
            units = Math.min(units, byBalance);
        }
        if (units <= 0) return failure(TradeResult.Status.NOT_ENOUGH_CURRENCY);

        if (!rewardItems.isEmpty()) {
            units = capacityUnitsAll(box.purchased(), rewardItems, units);
            if (units <= 0) return failure(TradeResult.Status.NO_SPACE);
        }

        List<ItemStack> purchasedSnapshot = snapshot(box.purchased());
        List<ItemStack> suppliedSnapshot = snapshot(box.supplied());
        Map<String, Double> oldBalances = new LinkedHashMap<>();
        double primaryTotalPrice = 0D;

        // ---- 原子扣除支付货币 ----
        for (CurrencyAmount pc : payCurrencies) {
            oldBalances.putIfAbsent(pc.currencyId(), balance(server, onlineOwner, owner, pc.currencyId()));
            double cost = quote.total(pc.currencyId(), pc.amount(), true, units);
            if (primaryTotalPrice == 0D) primaryTotalPrice = cost;
            if (cost > CurrencyMath.EPSILON
                    && !withdraw(server, onlineOwner, owner, pc.currencyId(), cost, box.getBlockPos())) {
                restoreCurrencies(server, onlineOwner, owner, oldBalances);
                return failure(TradeResult.Status.NOT_ENOUGH_CURRENCY);
            }
        }

        // ---- 原子扣除供给物品 ----
        for (ItemStack pi : payItems) {
            if (!extractItems(box.supplied(), pi, pi.getCount() * units)) {
                restore(box.supplied(), suppliedSnapshot);
                restoreCurrencies(server, onlineOwner, owner, oldBalances);
                return failure(TradeResult.Status.FAILED);
            }
        }

        // ---- 写入获得物品 ----
        for (ItemStack ri : rewardItems) {
            ItemStack output = ri.copy();
            output.setCount(ri.getCount() * units);
            if (insertItems(box.purchased(), output) != output.getCount()) {
                restore(box.purchased(), purchasedSnapshot);
                restore(box.supplied(), suppliedSnapshot);
                restoreCurrencies(server, onlineOwner, owner, oldBalances);
                return failure(TradeResult.Status.FAILED);
            }
        }

        // ---- 发放获得货币 ----
        for (CurrencyAmount rc : rewardCurrencies) {
            oldBalances.putIfAbsent(rc.currencyId(), balance(server, onlineOwner, owner, rc.currencyId()));
            double gain = quote.total(rc.currencyId(), rc.amount(), false, units);
            if (primaryTotalPrice == 0D) primaryTotalPrice = gain;
            if (gain > CurrencyMath.EPSILON
                    && !deposit(server, onlineOwner, owner, rc.currencyId(), gain, box.getBlockPos())) {
                restore(box.purchased(), purchasedSnapshot);
                restore(box.supplied(), suppliedSnapshot);
                restoreCurrencies(server, onlineOwner, owner, oldBalances);
                return failure(TradeResult.Status.FAILED);
            }
        }

        if (!finishTrade(server, onlineOwner, owner, entry, key, period, units)) {
            restore(box.purchased(), purchasedSnapshot);
            restore(box.supplied(), suppliedSnapshot);
            restoreCurrencies(server, onlineOwner, owner, oldBalances);
            return failure(TradeResult.Status.FAILED);
        }

        DynamicPricingService.recordVolume(server, owner, shop, tabIndex, entryIndex, entry, units, quote);
        if (entry.dynamicPricing != null && entry.dynamicPricing.isActive()
                && (entry.dynamicPricing.scope == DynamicPricing.Scope.GLOBAL
                || entry.dynamicPricing.hasRandomVolumeImpact()
                || (entry.dynamicPricing.isRandomMode() && entry.dynamicPricing.randomV2))) {
            ShopManager.broadcastShopUpdate(shop);
        }

        int itemsPerUnit = itemsPerUnit(entry);
        if (!entry.commands.isEmpty()) {
            executeCommands(server, onlineOwner, owner, box.ownerName(), shop, entryIndex, entry, units, primaryTotalPrice);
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

    private static boolean finishTrade(MinecraftServer server, ServerPlayer onlineOwner, UUID owner,
                                       ShopEntry entry, String key, String period, int units) {
        if (entry.playerLimit > 0) {
            if (onlineOwner != null) {
                IWallet wallet = WalletCapability.get(onlineOwner);
                if (wallet == null) return false;
                wallet.addLimitCount(key, units, period);
            } else if (!addOfflineLimit(server, owner, key, period, units)) {
                return false;
            }
        }
        if (entry.globalLimit > 0) {
            QShopSavedData data = QShopSavedData.get(server);
            data.globalCounts.addCount(key, units, period);
            data.setDirty();
        }
        return true;
    }

    private static void executeCommands(MinecraftServer server, ServerPlayer onlineOwner, UUID owner,
                                        String ownerName, Shop shop, int entryIndex, ShopEntry entry, int units, double actualTotal) {
        String playerName = onlineOwner == null
                ? (ownerName == null || ownerName.isBlank() ? owner.toString() : ownerName)
                : onlineOwner.getPlainTextName();
        int commandRuns = entry.type == ShopEntryType.COMMAND ? units : 1;
        int commandUnits = entry.type == ShopEntryType.COMMAND ? 1 : units;
        int commandItems = entry.type == ShopEntryType.COMMAND
                ? itemsPerUnit(entry) : itemsPerUnit(entry) * units;
        String commandPrice = CurrencyRegistry.format(actualTotal);
        String primary = entry.currencyId == null ? "" : entry.currencyId;
        if (primary.isEmpty()) {
            var pay = entry.effectivePayCurrencies();
            var receive = entry.effectiveRewardCurrencies();
            if (!pay.isEmpty()) primary = pay.getFirst().currencyId();
            else if (!receive.isEmpty()) primary = receive.getFirst().currencyId();
        }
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
                        .replace("%currency%", primary)
                        .replace("%multiplier%", String.valueOf(commandUnits));
                try {
                    // 26.1.2:权限由 int 等级改为 PermissionSet。旧写法 command.op ? 4 : 0
                    // 意为"op 时等级 4(OWNER),否则 0(ALL)",对应新的
                    // LevelBasedPermissionSet.OWNER / .ALL。
                    net.minecraft.server.permissions.PermissionSet perms = command.op
                            ? net.minecraft.server.permissions.LevelBasedPermissionSet.OWNER
                            : net.minecraft.server.permissions.LevelBasedPermissionSet.ALL;
                    // 26.1.2:ServerPlayer/Entity 不再实现 CommandSource,而构造器首参
                    // 要求 CommandSource。CommandSource 只有 4 个方法,这里内联实现,
                    // 把消息转发给该玩家(silent 由 withSuppressedOutput 另行处理)。
                    net.minecraft.commands.CommandSource ownerSource = new net.minecraft.commands.CommandSource() {
                        @Override public void sendSystemMessage(Component message) {
                            onlineOwner.sendSystemMessage(message);
                        }
                        @Override public boolean acceptsSuccess() { return true; }
                        @Override public boolean acceptsFailure() { return true; }
                        @Override public boolean shouldInformAdmins() { return false; }
                    };
                    CommandSourceStack source = onlineOwner == null
                            ? server.createCommandSourceStack().withPermission(perms)
                            : new CommandSourceStack(ownerSource, onlineOwner.position(),
                            onlineOwner.getRotationVector(), onlineOwner.level(),
                            perms, playerName, onlineOwner.getDisplayName(), server, onlineOwner);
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

    private static int capacityUnitsAll(IItemHandler handler, List<ItemStack> rewards, int maxUnits) {
        int low = 0;
        int high = maxUnits;
        while (low < high) {
            int mid = low + (high - low + 1) / 2;
            if (canFitAllInHandler(handler, rewards, mid)) low = mid;
            else high = mid - 1;
        }
        return low;
    }

    private static boolean canFitAllInHandler(IItemHandler handler, List<ItemStack> rewards, int units) {
        int slots = handler.getSlots();
        ItemStack[] sim = new ItemStack[slots];
        int[] limits = new int[slots];
        for (int i = 0; i < slots; i++) {
            sim[i] = handler.getStackInSlot(i).copy();
            limits[i] = handler.getSlotLimit(i);
        }
        for (ItemStack proto : rewards) {
            int rem = proto.getCount() * units;
            int maxStack = proto.getMaxStackSize();
            for (int i = 0; i < slots && rem > 0; i++) {
                if (!sim[i].isEmpty() && sameItem(sim[i], proto)) {
                    int cap = Math.min(limits[i], maxStack);
                    int add = Math.min(rem, Math.max(0, cap - sim[i].getCount()));
                    if (add > 0) {
                        sim[i].grow(add);
                        rem -= add;
                    }
                }
            }
            for (int i = 0; i < slots && rem > 0; i++) {
                if (sim[i].isEmpty()) {
                    ItemStack probe = proto.copy();
                    probe.setCount(Math.min(rem, Math.min(limits[i], maxStack)));
                    if (!handler.isItemValid(i, probe)) continue;
                    sim[i] = probe;
                    rem -= probe.getCount();
                }
            }
            if (rem > 0) return false;
        }
        return true;
    }

    private static int countItems(IItemHandler handler, ItemStack target) {
        int count = 0;
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (sameItem(stack, target)) {
                count = Math.min(Integer.MAX_VALUE, count + stack.getCount());
            }
        }
        return count;
    }

    /**
     * 判断两个物品栈是否是"同一种物品"。
     *
     * <p>{@link ItemStack#isSameItemSameComponents} 比较的是整张组件补丁(prototype + patch),
     * 因此"带一个显式空 custom_data 组件"与"完全没有该组件"会被判成不同物品。这个差异对玩家
     * 不可见:请求条目里手写/脚本生成的物品通常不带组件,而容器里被其它模组 set 过空 CustomData
     * 的同一件物品会带一个空组件,结果就是请求器判定"一件都没有",永远凑不齐。
     *
     * <p>这里先按原版严格比较,只对空 custom_data 的情况放宽;其它组件仍严格比较。
     */
    private static boolean sameItem(ItemStack a, ItemStack b) {
        if (a == null || b == null) {
            return false;
        }
        if (ItemStack.isSameItemSameComponents(a, b)) {
            return true;
        }
        if (!a.is(b.getItem())) {
            return false;
        }
        if (!isEmptyCustomData(a) || !isEmptyCustomData(b)) {
            return false;
        }
        return ItemStack.isSameItemSameComponents(withoutEmptyCustomData(a), withoutEmptyCustomData(b));
    }

    private static boolean isEmptyCustomData(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null || data.copyTag().isEmpty();
    }

    private static ItemStack withoutEmptyCustomData(ItemStack stack) {
        if (stack.get(DataComponents.CUSTOM_DATA) == null || !isEmptyCustomData(stack)) {
            return stack;
        }
        ItemStack copy = stack.copy();
        copy.remove(DataComponents.CUSTOM_DATA);
        return copy;
    }

    private static int insertItems(IItemHandler handler, ItemStack stack) {
        int remaining = stack.getCount();
        int inserted = 0;
        for (int slot = 0; slot < handler.getSlots() && remaining > 0; slot++) {
            ItemStack part = stack.copy();
            part.setCount(remaining);
            ItemStack rest = handler.insertItem(slot, part, false);
            int count = remaining - rest.getCount();
            inserted += count;
            remaining -= count;
        }
        return inserted;
    }

    private static List<ItemStack> snapshot(ItemStackHandler handler) {
        List<ItemStack> snapshot = new ArrayList<>(handler.getSlots());
        for (int slot = 0; slot < handler.getSlots(); slot++) snapshot.add(handler.getStackInSlot(slot).copy());
        return snapshot;
    }

    private static void restore(ItemStackHandler handler, List<ItemStack> snapshot) {
        if (snapshot == null) return;
        for (int slot = 0; slot < handler.getSlots() && slot < snapshot.size(); slot++) {
            handler.setStackInSlot(slot, snapshot.get(slot).copy());
        }
    }

    private static boolean extractItems(IItemHandler handler, ItemStack target, int amount) {
        int remaining = amount;
        for (int slot = 0; slot < handler.getSlots() && remaining > 0; slot++) {
            ItemStack stack = handler.getStackInSlot(slot);
            if (!sameItem(stack, target)) continue;
            ItemStack extracted = handler.extractItem(slot, Math.min(remaining, stack.getCount()), false);
            remaining -= extracted.getCount();
        }
        return remaining == 0;
    }

    private static boolean addOfflineLimit(MinecraftServer server, UUID owner, String key,
                                           String period, int amount) {
        synchronized (OFFLINE_LIMIT_LOCK) {
            if (server.getPlayerList().getPlayer(owner) != null) return false;
            Path target = server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(owner + ".dat");
            Path temp = target.resolveSibling(target.getFileName() + ".qshop-requester.tmp");
            try {
                CompoundTag playerData = NbtIo.readCompressed(target, NbtAccounter.unlimitedHeap());
                CompoundTag attachments = playerData.getCompoundOrEmpty(NEOFORGE_ATTACHMENTS_KEY);
                CompoundTag forgeCaps = playerData.getCompoundOrEmpty(FORGE_CAPS_KEY);
                CompoundTag wallet = attachments.contains(WALLET_CAPABILITY_KEY)
                        ? attachments.getCompoundOrEmpty(WALLET_CAPABILITY_KEY)
                        : forgeCaps.getCompoundOrEmpty(WALLET_CAPABILITY_KEY);
                CompoundTag limits = wallet.getCompoundOrEmpty("limits");
                CompoundTag value = limits.getCompoundOrEmpty(key);
                int count = period.equals(value.getString("period").orElse("")) ? value.getInt("count").orElse(0) : 0;
                value.putString("period", period);
                value.putInt("count", count + amount);
                limits.put(key, value);
                wallet.put("limits", limits);
                attachments.put(WALLET_CAPABILITY_KEY, wallet);
                playerData.put(NEOFORGE_ATTACHMENTS_KEY, attachments);
                NbtIo.writeCompressed(playerData, temp);
                try {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ex) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
                return true;
            } catch (IOException | RuntimeException ignored) {
                try { Files.deleteIfExists(temp); } catch (IOException ignoredCleanup) { }
                return false;
            }
        }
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
        if (box.showActionBarNotification()) owner.sendSystemMessage(message, true);
        if (box.showChatNotification()) owner.sendSystemMessage(message);
    }

    private static void notifyFailure(RequesterBlockEntity box, ServerPlayer owner, Component reason) {
        if (!box.showActionBarNotification() && !box.showChatNotification()) return;
        Component message = RequesterNotices.mark(Component.translatable("qshop_requester.message.trade_failed", reason));
        if (box.showActionBarNotification()) owner.sendSystemMessage(message, true);
        if (box.showChatNotification()) owner.sendSystemMessage(message);
    }
}
