package com.xtoxray.client;

import com.xtoxray.XtoXray;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;

public final class ModBranding {
    private static String cached;

    private ModBranding() {
    }

    public static void render(Screen screen, GuiGraphics graphics) {
        Font font = Minecraft.getInstance().font;
        String name = "X To Xray ";
        String version = version();
        int x = 2;
        int y = screen.height - 20;
        graphics.drawString(font, name, x, y, 0xFFFFFF55, true);
        graphics.drawString(font, version, x + font.width(name), y, 0xFF808080, true);
    }

    private static String version() {
        if (cached == null) {
            cached = FabricLoader.getInstance().getModContainer(XtoXray.MOD_ID)
                    .map(c -> c.getMetadata().getVersion().getFriendlyString())
                    .orElse("dev");
        }
        return cached;
    }
}
