package com.qshop.requester;

import com.qshop.requester.client.RequesterScreen;
import net.minecraft.client.gui.screens.MenuScreens;

final class RequesterMenus {
    static void register() {
        MenuScreens.register(RequesterMod.REQUESTER_MENU, RequesterScreen::new);
    }
}
