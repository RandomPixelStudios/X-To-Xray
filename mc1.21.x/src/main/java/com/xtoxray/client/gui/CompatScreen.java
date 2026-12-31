package com.xtoxray.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Base of the screens, with the same methods as in the 26.x version of the mod. */
abstract class CompatScreen extends InputScreen {
    protected CompatScreen(Component title) {
        super(title);
    }

    /** Draws on top of the widgets. */
    protected abstract void drawContents(GuiGraphics gge);

    /** Returns true if the screen has drawn its own background instead of the normal one. */
    protected boolean drawOwnBackground(GuiGraphics gge) {
        return false;
    }

    @Override
    public void render(GuiGraphics gge, int mouseX, int mouseY, float delta) {
        super.render(gge, mouseX, mouseY, delta);
        drawContents(gge);
    }

    @Override
    public void renderBackground(GuiGraphics gge, int mouseX, int mouseY, float delta) {
        if (!drawOwnBackground(gge)) super.renderBackground(gge, mouseX, mouseY, delta);
    }
}
