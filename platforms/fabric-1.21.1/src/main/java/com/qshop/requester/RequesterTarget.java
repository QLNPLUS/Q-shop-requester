package com.qshop.requester;

import com.qshop.shop.Shop;
import com.qshop.shop.ShopEntry;
import com.qshop.shop.ShopManager;
import com.qshop.shop.ShopTab;

record RequesterTarget(Shop shop, ShopTab tab, ShopEntry entry, int tabIndex, int entryIndex) {
    static boolean supported(ShopEntry entry) {
        return entry != null && !entry.isEmptyTrade();
    }

    static RequesterTarget stable(String shopId, String tabUuid, String entryUuid) {
        Shop shop = ShopManager.get(shopId);
        if (shop == null || !shop.id.equals(shopId)) return null;
        int tabIndex = RequesterPickerRules.uniqueIndex(shop.tabs, tab -> tab.uuid, tabUuid);
        if (tabIndex < 0) return null;
        ShopTab tab = shop.tabs.get(tabIndex);
        int entryIndex = RequesterPickerRules.uniqueIndex(tab.entries, entry -> entry.uuid, entryUuid);
        return entryIndex < 0 ? null : new RequesterTarget(shop, tab, tab.entries.get(entryIndex), tabIndex, entryIndex);
    }

    static RequesterTarget resolve(RequesterBlockEntity box) {
        // This new target accepts only a stable selection. Never reinterpret a stale saved index.
        if (box.shopId().isBlank()) return null;
        return stable(box.shopId(), RequesterPickerRules.canonicalStoredId(box.tabUuid()),
                RequesterPickerRules.canonicalStoredId(box.entryUuid()));
    }
}
