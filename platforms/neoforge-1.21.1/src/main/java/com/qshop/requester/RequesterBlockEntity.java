package com.qshop.requester;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import com.qshop.shop.Shop;
import com.qshop.shop.ShopEntryType;
import com.qshop.shop.ShopManager;

import javax.annotation.Nullable;
import java.util.UUID;

public final class RequesterBlockEntity extends BlockEntity {
    public static final int MAX_INTERVAL_TICKS = RequesterInterval.MAX_TICKS;
    public static final int DEFAULT_INTERVAL_TICKS = RequesterInterval.DEFAULT_TICKS;

    private final ItemStackHandler purchased = new ItemStackHandler(12) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };
    private final ItemStackHandler supplied = new ItemStackHandler(12) {
        @Override protected void onContentsChanged(int slot) { setChanged(); }
    };

    @Nullable private UUID owner;
    private String ownerName = "";
    private int intervalTicks = DEFAULT_INTERVAL_TICKS;
    private boolean actionBarNotifications = true;
    private boolean chatNotifications = true;
    private boolean enabled = true;
    private boolean powered = false;
    private boolean ownerOnlyOpen;
    private String shopUuid = "";
    private String tabUuid = "";
    private String entryUuid = "";
    // Legacy fields are read only to migrate requester blocks created before 1.1.1.
    private String legacyShopId = "";
    private int legacyTabIndex = 0;
    private int legacyEntryIndex = 0;
    private long nextTradeTick = -1L;

    public RequesterBlockEntity(BlockPos pos, BlockState state) {
        super(RequesterMod.REQUESTER_ENTITY.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RequesterBlockEntity box) {
        if (!(level.getServer() != null) || level.isClientSide) return;
        // 每 tick 记录红石状态，Jade 面板直接读这个字段。
        box.powered = level.hasNeighborSignal(pos);
        if (!box.enabled || box.powered) return;
        long now = level.getGameTime();
        if (box.nextTradeTick < 0L) {
            box.nextTradeTick = now + box.intervalTicks;
            return;
        }
        if (now >= box.nextTradeTick) {
            box.nextTradeTick = now + box.intervalTicks;
            RequesterService.request(box);
        }
    }

    public ItemStackHandler purchased() { return purchased; }
    public ItemStackHandler supplied() { return supplied; }
    @Nullable public UUID owner() { return owner; }
    public String ownerName() { return ownerName; }
    public int intervalTicks() { return intervalTicks; }
    public long nextTradeTick() { return nextTradeTick; }
    public long getGameTime() { return level == null ? -1L : level.getGameTime(); }
    public boolean showActionBarNotification() { return actionBarNotifications; }
    public boolean showChatNotification() { return chatNotifications; }
    public boolean enabled() { return enabled; }
    public boolean powered() { return powered; }
    public boolean ownerOnlyOpen() { return ownerOnlyOpen; }
    public String shopUuid() { return shopUuid; }
    public String tabUuid() { return tabUuid; }
    public String entryUuid() { return entryUuid; }

    public boolean hasConfiguredTarget() {
        return !shopUuid.isBlank() || !tabUuid.isBlank() || !entryUuid.isBlank() || !legacyShopId.isBlank();
    }

    /** Resolve old index data only if it has never had a stable tuple; reads do not rewrite the box. */
    @Nullable
    private RequesterTarget legacyTarget() {
        if (!shopUuid.isBlank() || !tabUuid.isBlank() || !entryUuid.isBlank() || legacyShopId.isBlank()) return null;
        Shop shop = ShopManager.get(legacyShopId);
        if (shop == null || shop.uuid == null
                || legacyTabIndex < 0 || legacyTabIndex >= shop.tabs.size()) return null;
        var tab = shop.tabs.get(legacyTabIndex);
        if (legacyEntryIndex < 0 || legacyEntryIndex >= tab.entries.size()) return null;
        RequesterTarget target = RequesterTarget.resolve(shop.uuid.toString(), tab.uuid,
                tab.entries.get(legacyEntryIndex).uuid);
        return target != null && target.tabIndex() == legacyTabIndex && target.entryIndex() == legacyEntryIndex
                ? target : null;
    }

    /** A successful legacy migration retains the native NeoForge UUID tuple and original timer. */
    public boolean migrateLegacyTarget() {
        RequesterTarget target = legacyTarget();
        return target != null && saveTarget(target);
    }

    @Nullable
    public RequesterTarget resolveTarget() {
        if (shopUuid.isBlank() && tabUuid.isBlank() && entryUuid.isBlank()) return legacyTarget();
        return RequesterTarget.resolve(shopUuid, tabUuid, entryUuid);
    }

    public ShopEntryType selectedType() {
        RequesterTarget target = resolveTarget();
        return target == null ? ShopEntryType.BUY : target.entry().type;
    }

    public void setOwner(UUID uuid, String name) {
        owner = uuid;
        ownerName = name == null ? "" : name;
        setChanged();
    }

    public boolean canEdit(Player player) {
        return player.hasPermissions(2) || owner != null && owner.equals(player.getUUID());
    }

    public boolean canOpen(Player player) {
        return !ownerOnlyOpen || owner == null || owner.equals(player.getUUID());
    }

    public boolean stillValid(Player player) {
        return level != null && level.getBlockState(worldPosition).is(RequesterMod.REQUESTER.get())
                && player.distanceToSqr(worldPosition.getX() + 0.5D,
                worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64D;
    }

    public void setSettings(int intervalTicks, boolean actionBar, boolean chat,
                            boolean enabled, boolean ownerOnlyOpen,
                            String shopUuid, String tabUuid, String entryUuid) {
        this.intervalTicks = RequesterInterval.clamp(intervalTicks);
        this.actionBarNotifications = actionBar;
        this.chatNotifications = chat;
        this.enabled = enabled;
        this.ownerOnlyOpen = ownerOnlyOpen;
        this.shopUuid = bounded(shopUuid);
        this.tabUuid = bounded(tabUuid);
        this.entryUuid = bounded(entryUuid);
        this.legacyShopId = "";
        this.legacyTabIndex = 0;
        this.legacyEntryIndex = 0;
        this.nextTradeTick = level == null ? -1L : level.getGameTime() + this.intervalTicks;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    void updateControls(int interval, boolean actionBar, boolean chat, boolean ownerOnly) {
        int next = RequesterInterval.clamp(interval);
        if (next == intervalTicks && actionBar == actionBarNotifications && chat == chatNotifications
                && ownerOnly == ownerOnlyOpen) return;
        if (next != intervalTicks) {
            intervalTicks = next;
            nextTradeTick = level == null ? -1L : level.getGameTime() + intervalTicks;
        }
        actionBarNotifications = actionBar;
        chatNotifications = chat;
        ownerOnlyOpen = ownerOnly;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    void setPickerTarget(RequesterTarget target) {
        if (!saveTarget(target)) return;
        nextTradeTick = level == null ? -1L : level.getGameTime() + intervalTicks;
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    private boolean saveTarget(RequesterTarget target) {
        if (target.shop().uuid == null) return false;
        String shop = target.shop().uuid.toString();
        String tab = RequesterPickerRules.canonicalStoredId(target.tab().uuid);
        String entry = RequesterPickerRules.canonicalStoredId(target.entry().uuid);
        if (tab == null || entry == null || shop.equals(shopUuid) && tab.equals(tabUuid) && entry.equals(entryUuid)) return false;
        shopUuid = shop;
        tabUuid = tab;
        entryUuid = entry;
        legacyShopId = "";
        legacyTabIndex = 0;
        legacyEntryIndex = 0;
        setChanged();
        return true;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("purchased", purchased.serializeNBT(registries));
        tag.put("supplied", supplied.serializeNBT(registries));
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("ownerName", ownerName);
        tag.putInt("intervalTicks", intervalTicks);
        tag.putBoolean("actionBar", actionBarNotifications);
        tag.putBoolean("chat", chatNotifications);
        tag.putBoolean("enabled", enabled);
        tag.putBoolean("ownerOnlyOpen", ownerOnlyOpen);
        tag.putString("shopUuid", shopUuid);
        tag.putString("tabUuid", tabUuid);
        tag.putString("entryUuid", entryUuid);
        if (shopUuid.isBlank() && !legacyShopId.isBlank()) {
            tag.putString("shopId", legacyShopId);
            tag.putInt("tabIndex", legacyTabIndex);
            tag.putInt("entryIndex", legacyEntryIndex);
        }
        if (nextTradeTick >= 0L) tag.putLong("nextTradeTick", nextTradeTick);
    }

    @Override public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("purchased")) purchased.deserializeNBT(registries, tag.getCompound("purchased"));
        if (tag.contains("supplied")) supplied.deserializeNBT(registries, tag.getCompound("supplied"));
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        intervalTicks = RequesterInterval.clamp(tag.getInt("intervalTicks"));
        if (!tag.contains("intervalTicks")) intervalTicks = DEFAULT_INTERVAL_TICKS;
        actionBarNotifications = !tag.contains("actionBar") || tag.getBoolean("actionBar");
        chatNotifications = !tag.contains("chat") || tag.getBoolean("chat");
        enabled = !tag.contains("enabled") || tag.getBoolean("enabled");
        ownerOnlyOpen = tag.getBoolean("ownerOnlyOpen");
        shopUuid = tag.getString("shopUuid");
        tabUuid = tag.getString("tabUuid");
        entryUuid = tag.getString("entryUuid");
        legacyShopId = tag.getString("shopId");
        legacyTabIndex = Math.max(0, tag.getInt("tabIndex"));
        legacyEntryIndex = Math.max(0, tag.getInt("entryIndex"));
        nextTradeTick = tag.contains("nextTradeTick") ? tag.getLong("nextTradeTick") : -1L;
    }

    private static String bounded(String value) {
        return value == null ? "" : value.substring(0, Math.min(128, value.length()));
    }

}
