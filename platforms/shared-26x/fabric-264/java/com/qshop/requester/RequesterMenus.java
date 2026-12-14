package com.qshop.requester;

import com.qshop.requester.client.RequesterScreen;
import net.minecraft.client.gui.screens.MenuScreens;

final class RequesterMenus {
    static void register() {
        MenuScreens.ScreenConstructor<RequesterMenu, RequesterScreen> ctor = RequesterScreen::new;
        net.minecraft.core.Registry.register(net.minecraft.client.core.registries.BuiltInClientRegistries.MENU_SCREEN,
                net.minecraft.core.registries.BuiltInRegistries.MENU.getKey(RequesterMod.REQUESTER_MENU), ctor);
    }
}
