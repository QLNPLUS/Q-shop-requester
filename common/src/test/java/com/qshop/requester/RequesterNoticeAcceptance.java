package com.qshop.requester;

import java.util.UUID;
import java.util.function.UnaryOperator;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

/** Shared acceptance contract, exercised against the genuine platform component codec. */
final class RequesterNoticeAcceptance {
    private static final String PREFIX = "bubbleanyway.notice.v1/qshop_requester/";

    static void verify(UnaryOperator<Component> roundTrip) {
        verify(roundTrip, true);
    }

    /** Uses actual game Component classes, without claiming a codec round trip. */
    static void verifyStructure() {
        verify(UnaryOperator.identity(), false);
    }

    private static void verify(UnaryOperator<Component> roundTrip, boolean serialized) {
        Component original = Component.translatable("qshop_requester.message.trade_failed",
                Component.translatable("qshop_requester.message.failure.no_space"))
                .withStyle(ChatFormatting.RED);
        Component marked = RequesterNotices.mark(original);
        Component decoded = roundTrip.apply(marked);
        check(marked.getString().equals(original.getString()), "invisible marker");
        check(decoded.getString().equals(original.getString()), "native fallback");
        check(original.getStyle().getInsertion() == null, "original component unchanged");
        check(decoded.getStyle().equals(Style.EMPTY), "no inherited root style");
        check(decoded.getSiblings().size() == 2, "isolated prefix and original");
        Component marker = decoded.getSiblings().get(0);
        check(marker.getString().isEmpty() && marker.getSiblings().isEmpty(), "empty marker");
        check(decoded.getSiblings().get(1).equals(original), "localization and formatting retained");
        String first = envelope(marked);
        String second = envelope(RequesterNotices.mark(original));
        check(first != null && first.startsWith(PREFIX), "version and source");
        check(UUID.fromString(first.substring(PREFIX.length())).toString().equals(first.substring(PREFIX.length())), "UUID");
        check(first.equals(envelope(decoded)), "ID survives genuine serialization");
        check(!first.equals(second), "new event has a new ID");
        check(!RequesterNotices.tryAcceptLocal(original), "optional receiver absent: fallback");
        System.out.println("Requester optional business notice acceptance passed: 12 checks ("
                + (serialized ? "native codec" : "structure only; runtime codec requires game loader") + ")");
    }

    private static String envelope(Component message) {
        return message.getSiblings().get(0).getStyle().getInsertion();
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError("Requester notice: " + label);
    }
}
