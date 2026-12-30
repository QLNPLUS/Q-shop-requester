package com.qshop.requester;

import com.qshop.requester.client.RequesterPickerClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import java.util.function.Consumer;
import java.util.function.Function;
import com.qshop.requester.client.RequesterScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.UUID;

public final class RequesterClient implements ClientModInitializer {
    private static final long REPLY_TIMEOUT_MS = 10000L;
    private static ActivePicker active;

    @Override public void onInitializeClient() {
        MenuScreens.register(RequesterMod.REQUESTER_MENU, RequesterScreen::new);
        ClientTickEvents.END_CLIENT_TICK.register(client -> checkPickerLifecycle());
        RequesterNetwork.bindClientTransport((id, buf) -> {
            if (ClientPlayNetworking.canSend(id)) ClientPlayNetworking.send(id, buf);
            else buf.release();
        });
        client("state", RequesterNetwork.State::decode, RequesterClient::applyState);
        client("picker_list", RequesterNetwork.PickerList::decode, RequesterClient::applyPickerList);
        client("picker_view", RequesterNetwork.PickerView::decode, RequesterClient::applyPickerView);
        client("picker_reply", RequesterNetwork.PickerReply::decode, RequesterClient::applyPickerReply);
    }

    private static <T> void client(String path, Function<FriendlyByteBuf, T> decode, Consumer<T> apply) {
        ClientPlayNetworking.registerGlobalReceiver(RequesterNetwork.id(path), (client, handler, buf, reply) -> {
            if (buf.readableBytes() > 1_048_576) return;
            final T packet;
            try {
                packet = decode.apply(buf);
                if (buf.isReadable()) return;
            } catch (RuntimeException malformed) {
                return;
            }
            client.execute(() -> { if (client.getConnection() == handler) apply.accept(packet); });
        });
    }

    private static final class ActivePicker {
        final RequesterScreen origin;
        final UUID token = UUID.randomUUID();
        Screen current;
        Screen list;
        String requestedShop = "";
        long replyBy;
        boolean busy;
        ActivePicker(RequesterScreen origin) { this.origin = origin; this.current = origin; }
        void waiting() { busy = true; replyBy = net.minecraft.Util.getMillis() + REPLY_TIMEOUT_MS; }
    }

    public static void applyState(RequesterNetwork.State p) {
        Minecraft mc = Minecraft.getInstance();
        RequesterScreen screen = mc.screen instanceof RequesterScreen candidate ? candidate
                : active != null && mc.screen == active.current ? active.origin : null;
        if (screen != null && p.menu().matches(screen.getMenu())) screen.applyState(p);
    }

    public static void beginShopSelection(RequesterScreen origin) {
        Minecraft mc = Minecraft.getInstance();
        if (active != null || mc.screen != origin || !menuStillOpen(origin)
                || !RequesterQShopBridge.available()) return;
        ActivePicker session = new ActivePicker(origin);
        active = session;
        session.waiting();
        origin.setPickerPending(true);
        RequesterNetwork.pickerAction(origin.getMenu(), session.token, RequesterNetwork.Operation.START, "");
    }

    private static boolean menuStillOpen(RequesterScreen origin) {
        var player = Minecraft.getInstance().player;
        return player != null && player.containerMenu == origin.getMenu();
    }

    private static ActivePicker current(RequesterNetwork.MenuRef menu, UUID token) {
        return active != null && active.token.equals(token) && menu.matches(active.origin.getMenu())
                && currentSurface(active) ? active : null;
    }

    private static boolean currentSurface(ActivePicker session) {
        return active == session && Minecraft.getInstance().screen == session.current
                && menuStillOpen(session.origin);
    }

    public static void applyPickerList(RequesterNetwork.PickerList p) {
        ActivePicker session = current(p.menu(), p.token());
        if (session == null || session.current != session.origin || !session.busy) return;
        if (!RequesterQShopBridge.available()) { finish(session, true, true); return; }
        session.busy = false;
        session.list = RequesterPickerClient.list(p.shops(), id -> openShop(session, id),
                () -> finish(session, true, true));
        session.origin.pauseForPicker();
        show(session, session.list);
    }

    private static void show(ActivePicker session, Screen screen) {
        session.current = screen;
        Minecraft.getInstance().setScreen(screen);
    }

    private static void openShop(ActivePicker session, String id) {
        if (!currentSurface(session) || session.current != session.list || session.busy) return;
        session.requestedShop = id;
        session.waiting();
        RequesterNetwork.pickerAction(session.origin.getMenu(), session.token, RequesterNetwork.Operation.OPEN, id);
    }

    public static void applyPickerView(RequesterNetwork.PickerView p) {
        ActivePicker session = current(p.menu(), p.token());
        if (session == null || session.current != session.list || !session.busy
                || !session.requestedShop.equals(p.view().shopId) || p.view().editing || p.view().refresh) return;
        session.busy = false;
        show(session, RequesterPickerClient.shop(p.view(),
                (shop, tab, entry) -> choose(session, shop, tab, entry), () -> back(session)));
    }

    private static void choose(ActivePicker session, String shop, String tab, String entry) {
        if (!currentSurface(session) || session.current == session.list || session.busy
                || !session.requestedShop.equals(shop)) return;
        session.waiting();
        RequesterNetwork.pickerChoice(session.origin.getMenu(), session.token, shop, tab, entry);
    }

    private static void back(ActivePicker session) {
        if (!currentSurface(session) || session.list == null || session.current == session.list) return;
        // A confirmed selection awaiting server acknowledgement is not an unsubmitted cancel.
        if (session.busy) return;
        session.requestedShop = "";
        RequesterNetwork.pickerAction(session.origin.getMenu(), session.token, RequesterNetwork.Operation.BACK, "");
        show(session, session.list);
    }

    public static void applyPickerReply(RequesterNetwork.PickerReply p) {
        ActivePicker session = current(p.menu(), p.token());
        if (session == null) return;
        session.busy = false;
        if (p.result() == RequesterNetwork.Reply.SELECTED) {
            finish(session, true, false);
            notice("target_selected");
            return;
        }
        if (session.current == session.origin || p.result() == RequesterNetwork.Reply.DENIED) {
            finish(session, true, false);
        } else if (p.result() == RequesterNetwork.Reply.UNAVAILABLE && session.current != session.list) {
            back(session);
        }
        notice(switch (p.result()) {
            case DENIED -> "not_owner";
            case UNSUPPORTED -> "picker_incompatible";
            case NO_SHOPS -> "picker_empty";
            case TOO_LARGE -> "picker_too_large";
            default -> "target_unavailable";
        });
    }

    private static void finish(ActivePicker session, boolean restore, boolean cancel) {
        if (active != session) return;
        boolean same = currentSurface(session);
        active = null;
        session.origin.setPickerPending(false);
        if (cancel && menuStillOpen(session.origin)) {
            RequesterNetwork.pickerAction(session.origin.getMenu(), session.token, RequesterNetwork.Operation.CANCEL, "");
        }
        session.origin.resumeFromPicker();
        if (restore && same && Minecraft.getInstance().screen != session.origin) {
            Minecraft.getInstance().setScreen(session.origin);
        }
    }

    private static void notice(String key) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        Component message = Component.translatable("qshop_requester.message." + key);
        if (!RequesterNotices.tryAcceptLocal(message)) player.displayClientMessage(message, true);
    }

    private static void checkPickerLifecycle() {
        if (active == null) return;
        ActivePicker session = active;
        if (!currentSurface(session)) {
            finish(session, false, true);
        } else if (session.busy && net.minecraft.Util.getMillis() > session.replyBy) {
            finish(session, true, true);
            notice("picker_timeout");
        }
    }
}
