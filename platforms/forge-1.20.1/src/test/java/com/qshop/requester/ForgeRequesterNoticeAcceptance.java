package com.qshop.requester;

import net.minecraft.network.chat.Component;

public final class ForgeRequesterNoticeAcceptance {
    public static void main(String[] args) {
        RequesterNoticeAcceptance.verify(message ->
                Component.Serializer.fromJson(Component.Serializer.toJson(message)));
    }
}
