package com.qshop.requester;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;

final class RequesterTestLookup {
    static HolderLookup.Provider create() {
        return VanillaRegistries.createWorldLookup();
    }
}
