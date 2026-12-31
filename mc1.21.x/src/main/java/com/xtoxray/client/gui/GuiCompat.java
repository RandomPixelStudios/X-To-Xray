package com.xtoxray.client.gui;

import net.minecraft.client.Minecraft;

/** The mouse position in the coordinates of the screen. */
public final class GuiCompat {
    private GuiCompat() {
    }

    public static int mouseX() {
        Minecraft mc = Minecraft.getInstance();
        return (int) (mc.mouseHandler.xpos() * mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth());
    }

    public static int mouseY() {
        Minecraft mc = Minecraft.getInstance();
        return (int) (mc.mouseHandler.ypos() * mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight());
    }
}
