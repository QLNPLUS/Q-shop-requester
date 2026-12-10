package com.qshop.requester;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import com.qshop.shop.ShopEntryType;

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
    private final LazyOptional<IItemHandler> inputCapability = LazyOptional.of(
            () -> new RequesterItemHandler(supplied, true, false));
    private final LazyOptional<IItemHandler> outputCapability = LazyOptional.of(
            () -> new RequesterItemHandler(purchased, false, true));

    @Nullable private UUID owner;
    private String ownerName = "";
    private int intervalTicks = DEFAULT_INTERVAL_TICKS;
    private boolean actionBarNotifications = true;
    private boolean chatNotifications = true;
    private boolean enabled = true;
    private boolean ownerOnlyOpen;
    private String shopId = "";
    private int tabIndex = 0;
    private int entryIndex = 0;
    private String tabUuid = "";
    private String entryUuid = "";
    private long nextTradeTick = -1L;

    public RequesterBlockEntity(BlockPos pos, BlockState state) {
        super(RequesterMod.REQUESTER_ENTITY.get(), pos, state);
    }

    private static int tickInvocationCount = 0;
    private boolean powered = false;

    public static void serverTick(Level level, BlockPos pos, BlockState state, RequesterBlockEntity box) {
        if (!(level.getServer() != null) || level.isClientSide) return;
        // 每 tick 记录红石状态，Jade 面板直接读这个字段，避免再去触碰 level。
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
    public String shopId() { return shopId; }
    public int tabIndex() { return tabIndex; }
    public int entryIndex() { return entryIndex; }
    String tabUuid() { return tabUuid; }
    String entryUuid() { return entryUuid; }

    public ShopEntryType selectedType() {
        RequesterTarget target = RequesterTarget.resolve(this);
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
                            boolean enabled, boolean ownerOnlyOpen, String shopId,
                            int tabIndex, int entryIndex) {
        this.intervalTicks = RequesterInterval.clamp(intervalTicks);
        this.actionBarNotifications = actionBar;
        this.chatNotifications = chat;
        this.enabled = enabled;
        this.ownerOnlyOpen = ownerOnlyOpen;
        String nextShop = shopId == null ? "" : shopId.substring(0, Math.min(128, shopId.length()));
        int nextTab = Math.max(0, tabIndex);
        int nextEntry = Math.max(0, entryIndex);
        if (!this.shopId.equals(nextShop) || this.tabIndex != nextTab || this.entryIndex != nextEntry) {
            this.tabUuid = "";
            this.entryUuid = "";
        }
        this.shopId = nextShop;
        this.tabIndex = nextTab;
        this.entryIndex = nextEntry;
        this.nextTradeTick = level == null ? -1L : level.getGameTime() + this.intervalTicks;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    void updateControls(int interval, boolean actionBar, boolean chat, boolean ownerOnly) {
        int nextInterval = RequesterInterval.clamp(interval);
        if (intervalTicks == nextInterval && actionBarNotifications == actionBar
                && chatNotifications == chat && ownerOnlyOpen == ownerOnly) return;
        if (intervalTicks != nextInterval) {
            intervalTicks = nextInterval;
            nextTradeTick = level == null ? -1L : level.getGameTime() + intervalTicks;
        }
        actionBarNotifications = actionBar;
        chatNotifications = chat;
        ownerOnlyOpen = ownerOnly;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    void setPickerTarget(RequesterTarget target) {
        String nextTabUuid = RequesterPickerRules.canonicalStoredId(target.tab().uuid);
        String nextEntryUuid = RequesterPickerRules.canonicalStoredId(target.entry().uuid);
        if (nextTabUuid == null || nextEntryUuid == null) return;
        if (shopId.equals(target.shop().id) && tabUuid.equals(nextTabUuid)
                && entryUuid.equals(nextEntryUuid)) return;
        shopId = target.shop().id;
        tabUuid = nextTabUuid;
        entryUuid = nextEntryUuid;
        tabIndex = target.tabIndex();
        entryIndex = target.entryIndex();
        nextTradeTick = level == null ? -1L : level.getGameTime() + intervalTicks;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("purchased", purchased.serializeNBT());
        tag.put("supplied", supplied.serializeNBT());
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("ownerName", ownerName);
        tag.putInt("intervalTicks", intervalTicks);
        tag.putBoolean("actionBar", actionBarNotifications);
        tag.putBoolean("chat", chatNotifications);
        tag.putBoolean("enabled", enabled);
        tag.putBoolean("ownerOnlyOpen", ownerOnlyOpen);
        tag.putString("shopId", shopId);
        tag.putInt("tabIndex", tabIndex);
        tag.putInt("entryIndex", entryIndex);
        if (!tabUuid.isEmpty()) tag.putString("targetTabUuid", tabUuid);
        if (!entryUuid.isEmpty()) tag.putString("targetEntryUuid", entryUuid);
        if (nextTradeTick >= 0L) tag.putLong("nextTradeTick", nextTradeTick);
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("purchased")) purchased.deserializeNBT(tag.getCompound("purchased"));
        if (tag.contains("supplied")) supplied.deserializeNBT(tag.getCompound("supplied"));
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        ownerName = tag.getString("ownerName");
        intervalTicks = RequesterInterval.clamp(tag.getInt("intervalTicks"));
        if (!tag.contains("intervalTicks")) intervalTicks = DEFAULT_INTERVAL_TICKS;
        actionBarNotifications = !tag.contains("actionBar") || tag.getBoolean("actionBar");
        chatNotifications = !tag.contains("chat") || tag.getBoolean("chat");
        enabled = !tag.contains("enabled") || tag.getBoolean("enabled");
        ownerOnlyOpen = tag.getBoolean("ownerOnlyOpen");
        shopId = tag.getString("shopId");
        tabIndex = Math.max(0, tag.getInt("tabIndex"));
        entryIndex = Math.max(0, tag.getInt("entryIndex"));
        tabUuid = tag.getString("targetTabUuid");
        entryUuid = tag.getString("targetEntryUuid");
        nextTradeTick = tag.contains("nextTradeTick") ? tag.getLong("nextTradeTick") : -1L;
    }

    @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability != ForgeCapabilities.ITEM_HANDLER) return super.getCapability(capability, side);
        return (side == Direction.DOWN ? outputCapability : inputCapability).cast();
    }

    @Override public void invalidateCaps() {
        super.invalidateCaps();
        inputCapability.invalidate();
        outputCapability.invalidate();
    }
}
