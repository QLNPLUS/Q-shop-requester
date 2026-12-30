package com.qshop.requester;

import com.qshop.api.QShopAddonApi;
import com.qshop.net.OpenShopPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;

/** Link the new public picker only after both sides can identify its exact API. */
public final class RequesterQShopBridge {
    private static final boolean AVAILABLE = hasApi();

    private RequesterQShopBridge() {}

    private static boolean hasApi() {
        try { return QShopAddonApi.requesterPickerProtocol() == 1; }
        catch (LinkageError incompatiblePublicRelease) { return false; }
    }

    public static boolean available() { return AVAILABLE; }

    static boolean visible(MinecraftServer server, UUID owner, RequesterTarget target) {
        return AVAILABLE && owner != null && target != null && RequesterTarget.supported(target.entry())
                && QShopAddonApi.isRequesterOfferVisible(server, owner, target.shop().id,
                target.tabIndex(), target.entryIndex());
    }

    static List<RequesterNetwork.ShopCard> shops(ServerPlayer viewer, UUID owner) {
        if (!AVAILABLE || owner == null) return List.of();
        return QShopAddonApi.listRequesterPickerShops(viewer, owner, RequesterTarget::supported).stream()
                .map(card -> new RequesterNetwork.ShopCard(card.id(), card.displayName(), card.icon())).toList();
    }

    static OpenShopPacket shop(ServerPlayer viewer, UUID owner, String shopId) {
        return AVAILABLE && owner != null
                ? QShopAddonApi.requesterPicker(viewer, owner, shopId, RequesterTarget::supported)
                : null;
    }
}
