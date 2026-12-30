package com.qshop.requester;

import java.lang.reflect.Method;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/**
 * Optional, transport-neutral business notice envelope. The empty, separately styled
 * first sibling is invisible to the original chat/actionbar renderers. The original
 * message retains its own localization and styling; no Bubble classes are linked.
 */
final class RequesterNotices {
    private static final String PREFIX = "bubbleanyway.notice.v1/qshop_requester/";

    private RequesterNotices() {}

    static Component mark(Component original) {
        return Component.empty()
                .append(Component.empty().withStyle(Style.EMPTY.withInsertion(PREFIX + UUID.randomUUID())))
                .append(original);
    }

    /** Called only by the physical client's local UX path, never by server senders. */
    static boolean tryAcceptLocal(Component original) {
        try {
            Method receiver = Class.forName("com.bubbleanyway.api.client.BusinessNotices")
                    .getMethod("tryAccept", Object.class);
            return Boolean.TRUE.equals(receiver.invoke(null, mark(original)));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return false;
        }
    }
}
