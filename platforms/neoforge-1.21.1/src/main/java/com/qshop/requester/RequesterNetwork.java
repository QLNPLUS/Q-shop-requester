package com.qshop.requester;

import com.qshop.net.OpenShopPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.WeakHashMap;

public final class RequesterNetwork {
    // This local prototype changes only Requester's channel; QShop ordinary trade protocol stays untouched.
    private static final String PROTOCOL = "6";
    private static final int MAX_SHOPS = 1024;
    private static final int MAX_VIEW_ROWS = 1024;
    private static final int MAX_VIEW_TABS = 256;
    private static final long SESSION_TICKS = 20 * 60 * 10;
    // Main-server-thread only; the menu instance is the lifecycle owner.
    private static final WeakHashMap<RequesterMenu, PickerSession> PICKING = new WeakHashMap<>();

    private RequesterNetwork() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(RequesterNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL);
        registrar.playToClient(State.TYPE, State.STREAM_CODEC, State::handle);
        registrar.playToServer(Controls.TYPE, Controls.STREAM_CODEC, Controls::handle);
        registrar.playToServer(Claim.TYPE, Claim.STREAM_CODEC, Claim::handle);
        registrar.playToServer(PickerAction.TYPE, PickerAction.STREAM_CODEC, PickerAction::handle);
        registrar.playToClient(PickerList.TYPE, PickerList.STREAM_CODEC, PickerList::handle);
        registrar.playToClient(PickerView.TYPE, PickerView.STREAM_CODEC, PickerView::handle);
        registrar.playToServer(PickerChoice.TYPE, PickerChoice.STREAM_CODEC, PickerChoice::handle);
        registrar.playToClient(PickerReply.TYPE, PickerReply.STREAM_CODEC, PickerReply::handle);
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String id) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RequesterMod.MODID, id));
    }

    private static void toPlayer(ServerPlayer player, CustomPacketPayload packet) {
        PacketDistributor.sendToPlayer(player, packet);
    }

    private static void toServer(CustomPacketPayload packet) { PacketDistributor.sendToServer(packet); }

    private static void onClient(IPayloadContext context, Runnable action) {
        context.enqueueWork(action);
    }

    private static void onServer(IPayloadContext context, java.util.function.Consumer<ServerPlayer> action) {
        if (context.player() instanceof ServerPlayer player) context.enqueueWork(() -> action.accept(player));
    }

    public static void sendState(ServerPlayer player, RequesterBlockEntity box) {
        if (!(player.containerMenu instanceof RequesterMenu menu)
                || menu.box() != box || !menu.stillValid(player)) return;
        boolean edit = box.canEdit(player);
        boolean compatible = RequesterQShopBridge.available();
        TargetPreview preview = null;
        // Never serialize the saved IDs; the only selected target sent is an authorized name/icon summary.
        if (edit && compatible) {
            RequesterTarget target = box.resolveTarget();
            if (RequesterQShopBridge.visible(player.getServer(), box.owner(), target)
                    && (player.getUUID().equals(box.owner())
                        || RequesterQShopBridge.visible(player.getServer(), player.getUUID(), target))) {
                var e = target.entry();
                ItemStack icon = !e.displayItem.isEmpty() ? e.displayItem.copy() : ItemStack.EMPTY;
                if (icon.isEmpty()) {
                    for (ItemStack stack : e.effectiveRewardItems()) {
                        if (!stack.isEmpty()) { icon = stack.copy(); break; }
                    }
                }
                if (icon.isEmpty()) {
                    for (ItemStack stack : e.effectivePayItems()) {
                        if (!stack.isEmpty()) { icon = stack.copy(); break; }
                    }
                }
                toSingle(icon);
                preview = new TargetPreview(target.shop().displayNameOrId(), target.tab().displayName(),
                        e.displayNameOrItem(), icon);
            }
        }
        toPlayer(player, new State(MenuRef.of(menu), box.intervalTicks(), box.showActionBarNotification(),
                box.showChatNotification(), box.enabled(), box.ownerOnlyOpen(), box.owner(), box.ownerName(),
                edit, box.owner() == null || edit, compatible, edit && box.hasConfiguredTarget(), preview));
    }

    private static void toSingle(ItemStack icon) {
        if (!icon.isEmpty()) icon.setCount(1);
    }

    public static void broadcastState(MinecraftServer server, RequesterBlockEntity box) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) sendState(player, box);
    }

    private static Context bound(ServerPlayer player, MenuRef ref, boolean edit) {
        if (!(player.containerMenu instanceof RequesterMenu menu)) return null;
        boolean samePos = menu.pos().equals(ref.pos());
        boolean sameBox = samePos && player.serverLevel().getBlockEntity(menu.pos()) == menu.box();
        if (!RequesterPickerRules.matchingMenu(ref.id(), menu.containerId, samePos, sameBox,
                sameBox && menu.stillValid(player), !edit || menu.box().canEdit(player))) return null;
        return new Context(menu, menu.box());
    }

    private static void tellDenied(ServerPlayer player) {
        player.displayClientMessage(RequesterNotices.mark(Component.translatable("qshop_requester.message.not_owner")), true);
    }

    public static void sendControls(RequesterMenu menu, int intervalTicks, boolean actionBar,
                                    boolean chat, boolean ownerOnlyOpen) {
        toServer(new Controls(MenuRef.of(menu), intervalTicks, actionBar, chat, ownerOnlyOpen));
    }

    public static void sendClaimOwner(RequesterMenu menu) { toServer(new Claim(MenuRef.of(menu))); }

    public static void pickerAction(RequesterMenu menu, UUID session, Operation operation, String shop) {
        toServer(new PickerAction(MenuRef.of(menu), session, operation, shop));
    }

    public static void pickerChoice(RequesterMenu menu, UUID session, String shop, String tab, String entry) {
        toServer(new PickerChoice(MenuRef.of(menu), session, shop, tab, entry));
    }

    private record Context(RequesterMenu menu, RequesterBlockEntity box) {}
    private record PickerSession(UUID token, UUID owner, long deadline, String openShop) {
        PickerSession at(String shop) { return new PickerSession(token, owner, deadline, shop); }
    }

    public record MenuRef(BlockPos pos, int id) {
        static MenuRef of(RequesterMenu menu) { return new MenuRef(menu.pos(), menu.containerId); }
        public boolean matches(RequesterMenu menu) { return id == menu.containerId && pos.equals(menu.pos()); }
        void encode(RegistryFriendlyByteBuf b) { b.writeBlockPos(pos); b.writeVarInt(id); }
        static MenuRef decode(RegistryFriendlyByteBuf b) { return new MenuRef(b.readBlockPos(), b.readVarInt()); }
    }

    private static String displayText(String value) {
        if (value == null) return "";
        return value.codePoints().limit(128)
                .collect(StringBuilder::new, (s, c) -> s.appendCodePoint(Character.isISOControl(c) ? ' ' : c),
                        StringBuilder::append).toString();
    }

    public record TargetPreview(String shop, String tab, String offer, ItemStack icon) {
        void encode(RegistryFriendlyByteBuf b) {
            b.writeUtf(displayText(shop), 256); b.writeUtf(displayText(tab), 256);
            b.writeUtf(displayText(offer), 256); ItemStack.OPTIONAL_STREAM_CODEC.encode(b, icon);
        }
        static TargetPreview decode(RegistryFriendlyByteBuf b) {
            return new TargetPreview(b.readUtf(256), b.readUtf(256), b.readUtf(256), ItemStack.OPTIONAL_STREAM_CODEC.decode(b));
        }
    }

    public record State(MenuRef menu, int interval, boolean actionBar, boolean chat,
                        boolean enabled, boolean ownerOnly, UUID owner, String ownerName,
                        boolean canEdit, boolean canClaim, boolean compatible, boolean hasSavedTarget,
                        TargetPreview preview) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<State> TYPE = RequesterNetwork.type("state");
        static final StreamCodec<RegistryFriendlyByteBuf, State> STREAM_CODEC =
                CustomPacketPayload.codec(State::encode, State::decode);
        @Override public CustomPacketPayload.Type<State> type() { return TYPE; }

        static void encode(State p, RegistryFriendlyByteBuf b) {
            p.menu.encode(b); b.writeVarInt(p.interval); b.writeBoolean(p.actionBar); b.writeBoolean(p.chat);
            b.writeBoolean(p.enabled); b.writeBoolean(p.ownerOnly);
            b.writeBoolean(p.owner != null); if (p.owner != null) b.writeUUID(p.owner);
            b.writeUtf(displayText(p.ownerName), 256);
            b.writeBoolean(p.canEdit); b.writeBoolean(p.canClaim);
            b.writeBoolean(p.compatible); b.writeBoolean(p.hasSavedTarget);
            b.writeBoolean(p.preview != null); if (p.preview != null) p.preview.encode(b);
        }
        static State decode(RegistryFriendlyByteBuf b) {
            return new State(MenuRef.decode(b), b.readVarInt(), b.readBoolean(), b.readBoolean(),
                    b.readBoolean(), b.readBoolean(), b.readBoolean() ? b.readUUID() : null, b.readUtf(256),
                    b.readBoolean(), b.readBoolean(), b.readBoolean(), b.readBoolean(),
                    b.readBoolean() ? TargetPreview.decode(b) : null);
        }
        static void handle(State p, IPayloadContext ctx) {
            onClient(ctx, () -> RequesterClient.applyState(p));
        }
    }

    public record Controls(MenuRef menu, int interval, boolean actionBar, boolean chat, boolean ownerOnly) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Controls> TYPE = RequesterNetwork.type("controls");
        static final StreamCodec<RegistryFriendlyByteBuf, Controls> STREAM_CODEC =
                CustomPacketPayload.codec(Controls::encode, Controls::decode);
        @Override public CustomPacketPayload.Type<Controls> type() { return TYPE; }

        static void encode(Controls p, RegistryFriendlyByteBuf b) {
            p.menu.encode(b); b.writeVarInt(p.interval); b.writeBoolean(p.actionBar);
            b.writeBoolean(p.chat); b.writeBoolean(p.ownerOnly);
        }
        static Controls decode(RegistryFriendlyByteBuf b) {
            return new Controls(MenuRef.decode(b), b.readVarInt(), b.readBoolean(), b.readBoolean(), b.readBoolean());
        }
        static void handle(Controls p, IPayloadContext ctx) {
            onServer(ctx, player -> {
                Context scope = bound(player, p.menu, true);
                if (scope == null) { tellDenied(player); return; }
                scope.box.updateControls(p.interval, p.actionBar, p.chat, p.ownerOnly);
                broadcastState(player.getServer(), scope.box);
            });
        }
    }

    public record Claim(MenuRef menu) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<Claim> TYPE = RequesterNetwork.type("claim");
        static final StreamCodec<RegistryFriendlyByteBuf, Claim> STREAM_CODEC =
                CustomPacketPayload.codec(Claim::encode, Claim::decode);
        @Override public CustomPacketPayload.Type<Claim> type() { return TYPE; }

        static void encode(Claim p, RegistryFriendlyByteBuf b) { p.menu.encode(b); }
        static Claim decode(RegistryFriendlyByteBuf b) { return new Claim(MenuRef.decode(b)); }
        static void handle(Claim p, IPayloadContext ctx) {
            onServer(ctx, player -> {
                Context scope = bound(player, p.menu, false);
                if (scope == null || scope.box.owner() != null && !scope.box.canEdit(player)) {
                    tellDenied(player); return;
                }
                scope.box.setOwner(player.getUUID(), player.getGameProfile().getName());
                PICKING.remove(scope.menu);
                broadcastState(player.getServer(), scope.box);
            });
        }
    }

    public enum Operation { START, OPEN, BACK, CANCEL }
    public enum Reply { SELECTED, DENIED, UNSUPPORTED, NO_SHOPS, UNAVAILABLE, TOO_LARGE }

    public record PickerAction(MenuRef menu, UUID token, Operation operation, String shop) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<PickerAction> TYPE = RequesterNetwork.type("picker_action");
        static final StreamCodec<RegistryFriendlyByteBuf, PickerAction> STREAM_CODEC =
                CustomPacketPayload.codec(PickerAction::encode, PickerAction::decode);
        @Override public CustomPacketPayload.Type<PickerAction> type() { return TYPE; }

        static void encode(PickerAction p, RegistryFriendlyByteBuf b) {
            p.menu.encode(b); b.writeUUID(p.token); b.writeEnum(p.operation); b.writeUtf(p.shop, 128);
        }
        static PickerAction decode(RegistryFriendlyByteBuf b) {
            return new PickerAction(MenuRef.decode(b), b.readUUID(), b.readEnum(Operation.class), b.readUtf(128));
        }
        static void handle(PickerAction p, IPayloadContext ctx) {
            onServer(ctx, viewer -> {
                Context scope = bound(viewer, p.menu, true);
                if (scope == null || scope.box.owner() == null) {
                    toPlayer(viewer, new PickerReply(p.menu, p.token, Reply.DENIED)); return;
                }
                if (!RequesterQShopBridge.available()) {
                    toPlayer(viewer, new PickerReply(p.menu, p.token, Reply.UNSUPPORTED)); return;
                }
                UUID owner = scope.box.owner();
                long now = viewer.serverLevel().getGameTime();
                if (p.operation == Operation.START) {
                    List<ShopCard> shops = RequesterQShopBridge.shops(viewer, owner);
                    if (shops.isEmpty() || shops.size() > MAX_SHOPS) {
                        PICKING.remove(scope.menu);
                        toPlayer(viewer, new PickerReply(p.menu, p.token,
                                shops.isEmpty() ? Reply.NO_SHOPS : Reply.TOO_LARGE));
                        return;
                    }
                    PICKING.put(scope.menu, new PickerSession(p.token, owner, now + SESSION_TICKS, ""));
                    toPlayer(viewer, new PickerList(p.menu, p.token, shops));
                    return;
                }
                PickerSession session = PICKING.get(scope.menu);
                if (!matches(session, p.token, owner, now)) {
                    toPlayer(viewer, new PickerReply(p.menu, p.token, Reply.DENIED)); return;
                }
                if (p.operation == Operation.CANCEL) { PICKING.remove(scope.menu); return; }
                if (p.operation == Operation.BACK) { PICKING.put(scope.menu, session.at("")); return; }
                OpenShopPacket view = RequesterQShopBridge.shop(viewer, owner, p.shop);
                if (view == null || view.editing || view.refresh || !p.shop.equals(view.shopId)) {
                    toPlayer(viewer, new PickerReply(p.menu, p.token, Reply.UNAVAILABLE)); return;
                }
                if (!bounded(view)) {
                    toPlayer(viewer, new PickerReply(p.menu, p.token, Reply.TOO_LARGE)); return;
                }
                PICKING.put(scope.menu, session.at(view.shopId));
                toPlayer(viewer, new PickerView(p.menu, p.token, view));
            });
        }
    }

    private static boolean matches(PickerSession session, UUID token, UUID owner, long now) {
        return session != null && RequesterPickerRules.sessionMatches(
                session.token, token, session.owner, owner, now, session.deadline);
    }

    private static boolean bounded(OpenShopPacket view) {
        return view.tabs.size() <= MAX_VIEW_TABS
                && view.tabs.stream().mapToLong(tab -> tab.entries.size()).sum() <= MAX_VIEW_ROWS;
    }

    public record ShopCard(String id, String name, ItemStack icon) {
        void encode(RegistryFriendlyByteBuf b) { b.writeUtf(id, 128); b.writeUtf(displayText(name), 256); ItemStack.OPTIONAL_STREAM_CODEC.encode(b, icon); }
        static ShopCard decode(RegistryFriendlyByteBuf b) { return new ShopCard(b.readUtf(128), b.readUtf(256), ItemStack.OPTIONAL_STREAM_CODEC.decode(b)); }
    }

    public record PickerList(MenuRef menu, UUID token, List<ShopCard> shops) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<PickerList> TYPE = RequesterNetwork.type("picker_list");
        static final StreamCodec<RegistryFriendlyByteBuf, PickerList> STREAM_CODEC =
                CustomPacketPayload.codec(PickerList::encode, PickerList::decode);
        @Override public CustomPacketPayload.Type<PickerList> type() { return TYPE; }

        static void encode(PickerList p, RegistryFriendlyByteBuf b) {
            p.menu.encode(b); b.writeUUID(p.token); b.writeVarInt(p.shops.size());
            for (ShopCard shop : p.shops) shop.encode(b);
        }
        static PickerList decode(RegistryFriendlyByteBuf b) {
            MenuRef menu = MenuRef.decode(b); UUID token = b.readUUID(); int size = b.readVarInt();
            if (size < 0 || size > MAX_SHOPS) throw new IllegalArgumentException("Requester shop count");
            List<ShopCard> shops = new ArrayList<>(size);
            for (int i = 0; i < size; i++) shops.add(ShopCard.decode(b));
            return new PickerList(menu, token, List.copyOf(shops));
        }
        static void handle(PickerList p, IPayloadContext ctx) {
            onClient(ctx, () -> RequesterClient.applyPickerList(p));
        }
    }

    public record PickerView(MenuRef menu, UUID token, OpenShopPacket view) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<PickerView> TYPE = RequesterNetwork.type("picker_view");
        static final StreamCodec<RegistryFriendlyByteBuf, PickerView> STREAM_CODEC =
                CustomPacketPayload.codec(PickerView::encode, PickerView::decode);
        @Override public CustomPacketPayload.Type<PickerView> type() { return TYPE; }

        static void encode(PickerView p, RegistryFriendlyByteBuf b) {
            p.menu.encode(b); b.writeUUID(p.token); OpenShopPacket.encode(p.view, b);
        }
        static PickerView decode(RegistryFriendlyByteBuf b) {
            return new PickerView(MenuRef.decode(b), b.readUUID(), OpenShopPacket.decode(b));
        }
        static void handle(PickerView p, IPayloadContext ctx) {
            onClient(ctx, () -> RequesterClient.applyPickerView(p));
        }
    }

    public record PickerChoice(MenuRef menu, UUID token, String shop, String tab, String entry) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<PickerChoice> TYPE = RequesterNetwork.type("picker_choice");
        static final StreamCodec<RegistryFriendlyByteBuf, PickerChoice> STREAM_CODEC =
                CustomPacketPayload.codec(PickerChoice::encode, PickerChoice::decode);
        @Override public CustomPacketPayload.Type<PickerChoice> type() { return TYPE; }

        static void encode(PickerChoice p, RegistryFriendlyByteBuf b) {
            p.menu.encode(b); b.writeUUID(p.token); b.writeUtf(p.shop, 128);
            b.writeUtf(p.tab, 36); b.writeUtf(p.entry, 36);
        }
        static PickerChoice decode(RegistryFriendlyByteBuf b) {
            return new PickerChoice(MenuRef.decode(b), b.readUUID(), b.readUtf(128), b.readUtf(36), b.readUtf(36));
        }
        static void handle(PickerChoice p, IPayloadContext ctx) {
            onServer(ctx, viewer -> {
                Context scope = bound(viewer, p.menu, true);
                if (scope == null || !RequesterQShopBridge.available()) {
                    toPlayer(viewer, new PickerReply(p.menu, p.token, Reply.DENIED)); return;
                }
                PickerSession session = PICKING.get(scope.menu);
                UUID owner = scope.box.owner();
                if (!matches(session, p.token, owner, viewer.serverLevel().getGameTime())
                        || !p.shop.equals(session.openShop)) {
                    toPlayer(viewer, new PickerReply(p.menu, p.token, Reply.DENIED)); return;
                }
                RequesterTarget target = RequesterTarget.stable(p.shop, p.tab, p.entry);
                // Recheck policy, requirements, limits and exact stable identities against the live projection.
                OpenShopPacket view = RequesterQShopBridge.shop(viewer, owner, p.shop);
                if (target == null || view == null || !bounded(view) || view.editing
                        || !p.shop.equals(view.shopId)
                        || view.tabs.stream().noneMatch(tab -> p.tab.equals(tab.uuid)
                        && tab.entries.stream().anyMatch(entry -> p.entry.equals(entry.uuid)))) {
                    toPlayer(viewer, new PickerReply(p.menu, p.token, Reply.UNAVAILABLE)); return;
                }
                scope.box.setPickerTarget(target);
                PICKING.remove(scope.menu);
                toPlayer(viewer, new PickerReply(p.menu, p.token, Reply.SELECTED));
                broadcastState(viewer.getServer(), scope.box);
            });
        }
    }

    public record PickerReply(MenuRef menu, UUID token, Reply result) implements CustomPacketPayload {
        static final CustomPacketPayload.Type<PickerReply> TYPE = RequesterNetwork.type("picker_reply");
        static final StreamCodec<RegistryFriendlyByteBuf, PickerReply> STREAM_CODEC =
                CustomPacketPayload.codec(PickerReply::encode, PickerReply::decode);
        @Override public CustomPacketPayload.Type<PickerReply> type() { return TYPE; }

        static void encode(PickerReply p, RegistryFriendlyByteBuf b) {
            p.menu.encode(b); b.writeUUID(p.token); b.writeEnum(p.result);
        }
        static PickerReply decode(RegistryFriendlyByteBuf b) {
            return new PickerReply(MenuRef.decode(b), b.readUUID(), b.readEnum(Reply.class));
        }
        static void handle(PickerReply p, IPayloadContext ctx) {
            onClient(ctx, () -> RequesterClient.applyPickerReply(p));
        }
    }
}
