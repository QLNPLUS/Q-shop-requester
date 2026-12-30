package com.qshop.requester;

import com.qshop.shop.Shop;
import com.qshop.shop.ShopEntry;
import com.qshop.shop.ShopManager;
import com.qshop.shop.ShopTab;

import javax.annotation.Nullable;
import java.util.List;

/** Resolved live Q-shop target; the UUIDs are the persistent identity. */
public record RequesterTarget(Shop shop, ShopTab tab, ShopEntry entry,
                              int tabIndex, int entryIndex) {
    static boolean supported(ShopEntry entry) { return entry != null && !entry.isEmptyTrade(); }

    @Nullable
    private static Shop uniqueShop(List<Shop> shops, String canonical) {
        if (canonical == null) return null;
        Shop result = null;
        for (Shop shop : shops) {
            if (shop.uuid == null || !canonical.equals(shop.uuid.toString())) continue;
            if (result != null) return null;
            result = shop;
        }
        return result;
    }

    @Nullable
    static RequesterTarget stable(String shopId, String tabUuid, String entryUuid) {
        Shop shop = ShopManager.get(shopId);
        if (shop == null || !shopId.equals(shop.id) || shop.uuid == null
                || uniqueShop(ShopManager.all(), shop.uuid.toString()) != shop) return null;
        return within(shop, tabUuid, entryUuid);
    }

    @Nullable
    public static RequesterTarget resolve(String shopUuid, String tabUuid, String entryUuid) {
        return resolveIn(ShopManager.all(), shopUuid, tabUuid, entryUuid);
    }

    @Nullable
    static RequesterTarget resolveIn(List<Shop> shops, String shopUuid, String tabUuid, String entryUuid) {
        Shop shop = uniqueShop(shops, RequesterPickerRules.canonicalStoredId(shopUuid));
        return within(shop, RequesterPickerRules.canonicalStoredId(tabUuid),
                RequesterPickerRules.canonicalStoredId(entryUuid));
    }

    @Nullable
    private static RequesterTarget within(Shop shop, String tabUuid, String entryUuid) {
        if (shop == null) return null;
        int ti = RequesterPickerRules.uniqueIndex(shop.tabs, t -> t.uuid, tabUuid);
        if (ti < 0) return null;
        ShopTab tab = shop.tabs.get(ti);
        int ei = RequesterPickerRules.uniqueIndex(tab.entries, e -> e.uuid, entryUuid);
        return ei < 0 ? null : new RequesterTarget(shop, tab, tab.entries.get(ei), ti, ei);
    }

}
