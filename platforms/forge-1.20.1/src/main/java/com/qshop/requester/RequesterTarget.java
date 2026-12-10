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
        if (box.shopId().isBlank()) return null;
        // Old worlds keep their existing index semantics until the owner deliberately reselects.
        if (!box.tabUuid().isEmpty() || !box.entryUuid().isEmpty()) {
            return stable(box.shopId(), RequesterPickerRules.canonicalStoredId(box.tabUuid()),
                    RequesterPickerRules.canonicalStoredId(box.entryUuid()));
        }
        Shop shop = ShopManager.get(box.shopId());
        if (shop == null) return null;
        int ti = box.tabIndex(), ei = box.entryIndex();
        if (ti < 0 || ti >= shop.tabs.size()) return null;
        ShopTab tab = shop.tabs.get(ti);
        return ei < 0 || ei >= tab.entries.size() ? null
                : new RequesterTarget(shop, tab, tab.entries.get(ei), ti, ei);
    }
}
