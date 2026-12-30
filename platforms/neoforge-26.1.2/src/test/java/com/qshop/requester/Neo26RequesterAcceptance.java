package com.qshop.requester;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.network.connection.ConnectionType;

public final class Neo26RequesterAcceptance {
    private static int checks;

    public static void main(String[] args) {
        // Standalone JavaExec has no active FML Loader; its real component codec requires
        // bootstrap (not available here). Check the actual Component structure instead.
        RequesterNoticeAcceptance.verifyStructure();
        var ref = new RequesterNetwork.MenuRef(new BlockPos(1, 64, 1), 13);
        var token = UUID.fromString("a57159ab-418e-4dd4-81fa-b6b7a3501475");
        exact(RequesterNetwork.Controls.STREAM_CODEC, new RequesterNetwork.Controls(ref, 1, true, false, false));
        exact(RequesterNetwork.Controls.STREAM_CODEC, new RequesterNetwork.Controls(ref, 21, true, false, true));
        exact(RequesterNetwork.PickerChoice.STREAM_CODEC,
                new RequesterNetwork.PickerChoice(ref, token, "native", token.toString(), token.toString()));
        System.out.println("NeoForge 26.1.2 Requester native codec passed: " + checks + " checks");
    }

    private static <T> void exact(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY, ConnectionType.NEOFORGE);
        try {
            codec.encode(buf, value);
            if (!codec.decode(buf).equals(value) || buf.isReadable()) throw new AssertionError(value);
            checks++;
        } finally { buf.release(); }
    }
}
