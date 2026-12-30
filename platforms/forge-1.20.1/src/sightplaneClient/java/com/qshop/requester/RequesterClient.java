package com.qshop.requester;

import com.qshop.requester.client.RequesterPickerClient;
import com.qshop.requester.client.RequesterExternalUi;
import com.qshop.requester.client.RequesterScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

import java.util.UUID;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = RequesterMod.MODID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RequesterClient {
    private static final long REPLY_TIMEOUT_MS = 10000L;
    private static ActivePicker active;

    private RequesterClient() {}

    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {MenuScreens.register(RequesterMod.REQUESTER_MENU.get(), RequesterScreen::new);RequesterExternalUi.register();});
    }

    private static final class ActivePicker {
        final RequesterScreen origin;
        final boolean hosted;
        final UUID token = UUID.randomUUID();
        Screen current;
        Screen list;
        String requestedShop = "";
        long replyBy;
        boolean busy;
        ActivePicker(RequesterScreen origin,boolean hosted) { this.origin = origin;this.hosted=hosted;this.current = origin; }
        void waiting() { busy = true; replyBy = net.minecraft.Util.getMillis() + REPLY_TIMEOUT_MS; }
    }

    public static void applyState(RequesterNetwork.State p) {
        Minecraft mc = Minecraft.getInstance();
        Object actual=RequesterExternalUi.originalFor(mc.screen);
        RequesterScreen screen = actual instanceof RequesterScreen candidate ? candidate
                : active != null && mc.screen == active.current ? active.origin : null;
        if (screen != null && p.menu().matches(screen.getMenu())) screen.applyState(p);
    }

    public static void beginShopSelection(RequesterScreen origin) {
        Minecraft mc = Minecraft.getInstance();
        boolean hosted=mc.screen!=origin&&RequesterExternalUi.originalFor(mc.screen)==origin&&RequesterExternalUi.activeModal(origin)==origin;
        if (active != null || mc.screen != origin&&!hosted || !menuStillOpen(origin)
                || !RequesterQShopBridge.available()) return;
        ActivePicker session = new ActivePicker(origin,hosted);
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
        return active==session&&menuStillOpen(session.origin)&&
                (session.hosted?RequesterExternalUi.originalFor(Minecraft.getInstance().screen)==session.origin&&RequesterExternalUi.activeModal(session.origin)==session.current
                    :Minecraft.getInstance().screen==session.current);
    }

    public static void applyPickerList(RequesterNetwork.PickerList p) {
        ActivePicker session = current(p.menu(), p.token());
        if (session == null || session.current != session.origin || !session.busy) return;
        if (!RequesterQShopBridge.available()) { finish(session, true, true); return; }
        session.busy = false;
        session.list = RequesterPickerClient.list(p.shops(), id -> openShop(session, id),
                () -> finish(session, true, true));
        session.origin.pauseForPicker();
        if(!show(session,session.list))finish(session,true,true);
    }

    private static boolean show(ActivePicker session, Screen screen) {
        if(session.hosted){
            if(screen==session.list&&session.current!=session.origin&&session.current!=session.list){
                if(!RequesterExternalUi.popModalChild(session.origin,session.current)||RequesterExternalUi.activeModal(session.origin)!=screen)return false;
            }else if(!RequesterExternalUi.pushModalChild(session.origin,screen))return false;
            session.current=screen;return true;
        }
        session.current=screen;
        Minecraft.getInstance().setScreen(screen);return true;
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
        if(!show(session, RequesterPickerClient.shop(p.view(),
                (shop, tab, entry) -> choose(session, shop, tab, entry), () -> back(session))))finish(session,true,true);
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
        if(!show(session,session.list))finish(session,true,true);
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
        if(restore&&same&&session.hosted){
            if(session.current!=session.origin)RequesterExternalUi.popModalChild(session.origin,session.current);
            if(RequesterExternalUi.activeModal(session.origin)==session.list)RequesterExternalUi.popModalChild(session.origin,session.list);
        }else if(restore&&same&&Minecraft.getInstance().screen!=session.origin){
            Minecraft.getInstance().setScreen(session.origin);
        }
    }

    /** A genuine host removal is not a presentation switch. Cancel only a live
     * same-menu session; never send a second native container-close request. */
    public static void cancelForRealClose(RequesterScreen origin) {
        ActivePicker session=active;
        if(session!=null&&session.origin==origin)finish(session,false,true);
    }

    private static void notice(String key) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        Component message = Component.translatable("qshop_requester.message." + key);
        if (!RequesterNotices.tryAcceptLocal(message)) player.displayClientMessage(message, true);
    }

    @SubscribeEvent
    public static void checkPickerLifecycle(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || active == null) return;
        ActivePicker session = active;
        if (!currentSurface(session)) {
            finish(session, false, true);
        } else if (session.busy && net.minecraft.Util.getMillis() > session.replyBy) {
            finish(session, true, true);
            notice("picker_timeout");
        }
    }
}
