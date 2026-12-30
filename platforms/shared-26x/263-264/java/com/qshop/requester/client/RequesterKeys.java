package com.qshop.requester.client;

import net.minecraft.client.input.KeyEvent;

final class RequesterKeys {
    // SDL uses the physical key for InputConstants; keycode() is the layout-dependent shortcut.
    static int code(KeyEvent event) { return event.input(); }
}
