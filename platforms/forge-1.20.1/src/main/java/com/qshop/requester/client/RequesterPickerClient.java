package com.qshop.requester.client;

import com.qshop.api.QShopAddonApi;
import com.qshop.client.RequesterShopListScreen;
import com.qshop.client.ShopScreen;
import com.qshop.net.OpenShopPacket;
import com.qshop.requester.RequesterNetwork;
import net.minecraft.client.gui.screens.Screen;

import java.util.List;
import java.util.function.Consumer;

/** Loaded only after the matching QShop picker API has been detected. */
public final class RequesterPickerClient {
    private RequesterPickerClient() {}

    public static Screen list(List<RequesterNetwork.ShopCard> shops, Consumer<String> onOpen, Runnable onCancel) {
        return RequesterShopListScreen.create(shops.stream()
                .map(card -> new QShopAddonApi.RequesterShop(card.id(), card.name(), card.icon())).toList(),
                card -> onOpen.accept(card.id()), onCancel);
    }

    public static Screen shop(OpenShopPacket view, Choice onSelected, Runnable onCancel) {
        return ShopScreen.requesterPicker(view,
                picked -> onSelected.select(picked.shopId(), picked.tabUuid(), picked.entryUuid()), onCancel);
    }

    @FunctionalInterface
    public interface Choice { void select(String shop, String tab, String entry); }
}
