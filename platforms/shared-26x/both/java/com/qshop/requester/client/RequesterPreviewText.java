package com.qshop.requester.client;

import com.qshop.requester.RequesterNetwork.TargetPreview;
import com.qshop.util.QLang;

/** Resolve display labels in the current client language, never as offer identifiers. */
final class RequesterPreviewText {
    private RequesterPreviewText() {}

    static String offer(TargetPreview preview) {
        String fallback = preview.icon().isEmpty() ? "?" : preview.icon().getHoverName().getString();
        return QLang.text(preview.offer(), null, fallback);
    }

    private static String label(String raw) {
        if (raw == null || raw.isBlank()) return "";
        // QLang treats an empty fallback as the key itself; omit unresolved labels instead.
        return QLang.text(raw, null, " ").strip();
    }

    static String location(TargetPreview preview) {
        String shop = label(preview.shop());
        String tab = label(preview.tab());
        // Legacy flat shops use the shop name for their single generated tab.
        if (shop.isBlank()) return tab.isBlank() ? "?" : tab;
        return tab.isBlank() || shop.equals(tab) ? shop : shop + " / " + tab;
    }

    static String tooltip(TargetPreview preview) {
        return location(preview) + " / " + offer(preview);
    }
}
