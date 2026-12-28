package com.qshop.requester;

import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.Containers;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import com.qshop.shop.ShopEntryType;

import javax.annotation.Nullable;
import java.util.UUID;

public final class RequesterBlockEntity extends BlockEntity {
    public static final int MAX_INTERVAL_TICKS = RequesterInterval.MAX_TICKS;
    public static final int DEFAULT_INTERVAL_TICKS = RequesterInterval.DEFAULT_TICKS;

    private final RequesterInventory purchased = new RequesterInventory(false, this::setChanged);
    private final RequesterInventory supplied = new RequesterInventory(true, this::setChanged);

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
        super(RequesterMod.REQUESTER_ENTITY, pos, state);
    }

    private boolean powered = false;

    public static void serverTick(Level level, BlockPos pos, BlockState state, RequesterBlockEntity box) {
        if (!(level.getServer() != null) || level.isClientSide()) return;
        // 每 tick 记录红石状态，Jade 面板直接读这个字段，避免再去触碰 level。
        box.powered = level.hasNeighborSignal(pos);
        if (!box.enabled || box.powered) return;
        var cycle = RequesterAutomation.cycle(level.getGameTime(), box.nextTradeTick, box.intervalTicks);
        box.nextTradeTick = cycle.nextTick();
        if (cycle.due()) RequesterService.request(box);
    }

    public RequesterInventory purchased() { return purchased; }
    public RequesterInventory supplied() { return supplied; }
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
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER) || owner != null && owner.equals(player.getUUID());
    }

    public boolean canOpen(Player player) {
        return !ownerOnlyOpen || owner == null || owner.equals(player.getUUID());
    }

    public boolean stillValid(Player player) {
        return level != null && level.getBlockState(worldPosition).is(RequesterMod.REQUESTER)
                && player.distanceToSqr(worldPosition.getX() + 0.5D,
                worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D) <= 64D;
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

    @Override protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        purchased.save(out.child("purchased"));
        supplied.save(out.child("supplied"));
        if (owner != null) out.store("owner", UUIDUtil.CODEC, owner);
        out.putString("ownerName", ownerName);
        out.putInt("intervalTicks", intervalTicks);
        out.putBoolean("actionBar", actionBarNotifications);
        out.putBoolean("chat", chatNotifications);
        out.putBoolean("enabled", enabled);
        out.putBoolean("ownerOnlyOpen", ownerOnlyOpen);
        out.putString("shopId", shopId);
        if (!tabUuid.isEmpty()) out.putString("targetTabUuid", tabUuid);
        if (!entryUuid.isEmpty()) out.putString("targetEntryUuid", entryUuid);
        if (nextTradeTick >= 0L) out.putLong("nextTradeTick", nextTradeTick);
    }

    @Override protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        in.child("purchased").ifPresent(purchased::load);
        in.child("supplied").ifPresent(supplied::load);
        owner = in.read("owner", UUIDUtil.CODEC).orElse(null);
        ownerName = in.getStringOr("ownerName", "");
        intervalTicks = RequesterInterval.clamp(in.getIntOr("intervalTicks", DEFAULT_INTERVAL_TICKS));
        actionBarNotifications = in.getBooleanOr("actionBar", true);
        chatNotifications = in.getBooleanOr("chat", true);
        enabled = in.getBooleanOr("enabled", true);
        ownerOnlyOpen = in.getBooleanOr("ownerOnlyOpen", false);
        shopId = in.getStringOr("shopId", "");
        tabUuid = in.getStringOr("targetTabUuid", "");
        entryUuid = in.getStringOr("targetEntryUuid", "");
        nextTradeTick = in.getLongOr("nextTradeTick", -1L);
    }

    // LevelChunk already checks for replacement and supplies the previous state.
    @Override public void preRemoveSideEffects(BlockPos pos, BlockState oldState) {
        if (level != null && !level.isClientSide()) {
            Containers.dropContents(level, pos, purchased);
            Containers.dropContents(level, pos, supplied);
        }
        super.preRemoveSideEffects(pos, oldState);
    }
}
