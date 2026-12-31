package com.xtoxray.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Opens a screen. The 26.x version of the mod needs more here. */
public final class ScreenSwitcher {
    private ScreenSwitcher() {
    }

    public static void open(Screen screen) {
        if (screen != null) Minecraft.getInstance().setScreen(screen);
    }
}
