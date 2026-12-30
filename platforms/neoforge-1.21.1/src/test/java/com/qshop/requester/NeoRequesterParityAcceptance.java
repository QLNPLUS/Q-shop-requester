package com.qshop.requester;

import com.qshop.net.ClientShopEntry;
import com.qshop.net.ClientTab;
import com.qshop.net.OpenShopPacket;
import com.qshop.shop.Shop;
import com.qshop.shop.ShopEntry;
import com.qshop.shop.ShopTab;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class NeoRequesterParityAcceptance {
    private static final UUID TOKEN = UUID.fromString("d377fa47-72c3-47bb-8ecc-00af40681025");
    private static final String SHOP_UUID = "d377fa47-72c3-47bb-8ecc-00af40681026";
    private static final String TAB_UUID = "d377fa47-72c3-47bb-8ecc-00af40681027";
    private static final String ENTRY_UUID = "d377fa47-72c3-47bb-8ecc-00af40681028";
    private static final RequesterNetwork.MenuRef MENU = new RequesterNetwork.MenuRef(new BlockPos(8, 67, 21), 19);
    private static int checks;

    private static void check(boolean value) {
        if (!value) throw new AssertionError("NeoForge Requester parity case " + (checks + 1));
        checks++;
    }

    private static <T> T roundTrip(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(),
                RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), ConnectionType.NEOFORGE);
        try {
            codec.encode(buf, value);
            T result = codec.decode(buf);
            check(buf.readableBytes() == 0);
            return result;
        } finally { buf.release(); }
    }

    private static void bootstrap() throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        // Matches ordinary NeoForge's item-stack registry sync setup in a standalone test JVM.
        var mark = net.neoforged.neoforge.registries.BaseMappedRegistry.class.getDeclaredMethod("setSync", boolean.class);
        mark.setAccessible(true);
        mark.invoke(BuiltInRegistries.ITEM, true);
        mark.invoke(BuiltInRegistries.DATA_COMPONENT_TYPE, true);
    }

    public static void main(String[] ignored) throws Exception {
        bootstrap();
        RequesterNoticeAcceptance.verify(message -> roundTrip(
                net.minecraft.network.chat.ComponentSerialization.TRUSTED_STREAM_CODEC, message));

        var controls = new RequesterNetwork.Controls(MENU, 1660, true, false, true);
        check(roundTrip(RequesterNetwork.Controls.STREAM_CODEC, controls).equals(controls));
        var claim = new RequesterNetwork.Claim(MENU);
        check(roundTrip(RequesterNetwork.Claim.STREAM_CODEC, claim).equals(claim));
        for (var operation : RequesterNetwork.Operation.values()) {
            var action = new RequesterNetwork.PickerAction(MENU, TOKEN, operation, "synthetic");
            check(roundTrip(RequesterNetwork.PickerAction.STREAM_CODEC, action).equals(action));
        }
        var choice = new RequesterNetwork.PickerChoice(MENU, TOKEN, "synthetic", TAB_UUID, ENTRY_UUID);
        check(roundTrip(RequesterNetwork.PickerChoice.STREAM_CODEC, choice).equals(choice));
        var reply = new RequesterNetwork.PickerReply(MENU, TOKEN, RequesterNetwork.Reply.SELECTED);
        check(roundTrip(RequesterNetwork.PickerReply.STREAM_CODEC, reply).equals(reply));

        var list = new RequesterNetwork.PickerList(MENU, TOKEN, List.of(
                new RequesterNetwork.ShopCard("synthetic", "Public name", new ItemStack(Items.EMERALD))));
        var decodedList = roundTrip(RequesterNetwork.PickerList.STREAM_CODEC, list);
        check(decodedList.menu().equals(MENU) && decodedList.token().equals(TOKEN));
        check(decodedList.shops().size() == 1 && decodedList.shops().getFirst().id().equals("synthetic")
                && decodedList.shops().getFirst().icon().is(Items.EMERALD));

        var state = new RequesterNetwork.State(MENU, 1660, true, false, true, false,
                TOKEN, "Test player", false, false, true, false, null);
        check(roundTrip(RequesterNetwork.State.STREAM_CODEC, state).equals(state));
        var preview = new RequesterNetwork.TargetPreview("Shop", "Tab", "Offer\n", ItemStack.EMPTY);
        state = new RequesterNetwork.State(MENU, 1660, true, false, true, false,
                TOKEN, "Test player", true, true, true, true, preview);
        var decodedState = roundTrip(RequesterNetwork.State.STREAM_CODEC, state);
        check(decodedState.hasSavedTarget() && decodedState.preview().offer().equals("Offer "));
        check(decodedState.preview().icon().isEmpty());

        var tab = new ClientTab();
        tab.uuid = TAB_UUID;
        tab.serverIndex = 4;
        var entry = new ClientShopEntry();
        entry.uuid = ENTRY_UUID;
        entry.serverIndex = 9;
        entry.displayItem = new ItemStack(Items.EMERALD);
        tab.entries.add(entry);
        var view = new OpenShopPacket("synthetic", "Synthetic Shop", "coins", ItemStack.EMPTY,
                List.of(tab), Map.of(), List.of(), false, 77, false);
        var picker = roundTrip(RequesterNetwork.PickerView.STREAM_CODEC,
                new RequesterNetwork.PickerView(MENU, TOKEN, view));
        check(!picker.view().editing && !picker.view().refresh && picker.view().balances.isEmpty());
        check(picker.view().tabs.size() == 1 && picker.view().tabs.getFirst().serverIndex == 4);
        var row = picker.view().tabs.getFirst().entries.getFirst();
        check(row.uuid.equals(ENTRY_UUID) && row.serverIndex == 9 && row.displayItem.is(Items.EMERALD));

        var shop = new Shop();
        shop.uuid = UUID.fromString(SHOP_UUID);
        var exact = new ShopTab();
        exact.uuid = TAB_UUID.toUpperCase(Locale.ROOT);
        var offer = new ShopEntry();
        offer.uuid = ENTRY_UUID.toUpperCase(Locale.ROOT);
        exact.entries.add(new ShopEntry());
        exact.entries.add(offer);
        shop.tabs.add(new ShopTab());
        shop.tabs.add(exact);
        var current = RequesterTarget.resolveIn(List.of(shop), SHOP_UUID, TAB_UUID, ENTRY_UUID);
        check(current != null && current.entry() == offer && current.tabIndex() == 1 && current.entryIndex() == 1);
        shop.tabs.removeFirst();
        exact.entries.removeFirst();
        var moved = RequesterTarget.resolveIn(List.of(shop), SHOP_UUID.toUpperCase(Locale.ROOT), TAB_UUID, ENTRY_UUID);
        check(moved != null && moved.entry() == offer && moved.tabIndex() == 0 && moved.entryIndex() == 0);
        var duplicate = new ShopEntry();
        duplicate.uuid = ENTRY_UUID;
        exact.entries.add(duplicate);
        check(RequesterTarget.resolveIn(List.of(shop), SHOP_UUID, TAB_UUID, ENTRY_UUID) == null);
        exact.entries.removeLast();
        var duplicateShop = new Shop();
        duplicateShop.uuid = shop.uuid;
        check(RequesterTarget.resolveIn(List.of(shop, duplicateShop), SHOP_UUID, TAB_UUID, ENTRY_UUID) == null);
        check(RequesterTarget.resolveIn(List.of(shop), SHOP_UUID, TAB_UUID, "missing") == null);

        RequesterPickerRulesAcceptance.main(ignored);
        com.qshop.requester.client.RequesterHeaderLayoutAcceptance.main(ignored);
        System.out.println("NeoForge Requester native parity acceptance passed: " + checks + " checks");
    }
}
