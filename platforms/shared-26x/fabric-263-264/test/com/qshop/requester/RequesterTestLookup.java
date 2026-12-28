package com.qshop.requester;

import net.minecraft.core.HolderLookup;
import net.minecraft.data.registries.VanillaRegistries;

final class RequesterTestLookup {
    static HolderLookup.Provider create() {
        return VanillaRegistries.createWorldLookup();
    }
    static void initializeItems() {
        // Minecraft binds prototypes after the static registry bootstrap. Use vanilla's
        // real component initializers before constructing component-tested stacks.
        net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_INITIALIZERS
                .build(RequesterTestLookup.create())
                .forEach(components -> components.apply());
    }
}
