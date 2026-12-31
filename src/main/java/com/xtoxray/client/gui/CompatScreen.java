package com.xtoxray.client.gui;

import com.xtoxray.client.VersionCompat;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A screen that renders on every supported version: before 26.4 the render methods also get the mouse position. */
abstract class CompatScreen extends Screen {
    /** Only used, and only found, before 26.4. */
    private static final class Old {
        static final MethodHandle RENDER = find("extractRenderState");
        static final MethodHandle BACKGROUND = find("extractBackground");

        private static MethodHandle find(String name) {
            try {
                return MethodHandles.privateLookupIn(CompatScreen.class, MethodHandles.lookup()).findSpecial(Screen.class, name,
                    MethodType.methodType(void.class, GuiGraphicsExtractor.class, int.class, int.class, float.class), CompatScreen.class);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("X To Xray does not support this Minecraft version", e);
            }
        }
    }

    protected CompatScreen(Component title) {
        super(title);
    }

    /** Draws on top of the widgets. */
    protected abstract void drawContents(GuiGraphicsExtractor gge);

    /** Returns true if the screen has drawn its own background instead of the normal one. */
    protected boolean drawOwnBackground(GuiGraphicsExtractor gge) {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gge) {
        super.extractRenderState(gge);
        drawContents(gge);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor gge) {
        if (!drawOwnBackground(gge)) super.extractBackground(gge);
    }

    /** Overrides at runtime before 26.4, so there is no @Override. */
    public void extractRenderState(GuiGraphicsExtractor gge, int mouseX, int mouseY, float delta) {
        try {
            Old.RENDER.invoke(this, gge, mouseX, mouseY, delta);
        } catch (Throwable e) {
            throw VersionCompat.rethrow(e);
        }
        drawContents(gge);
    }

    /** Overrides at runtime before 26.4, so there is no @Override. */
    public void extractBackground(GuiGraphicsExtractor gge, int mouseX, int mouseY, float delta) {
        if (drawOwnBackground(gge)) return;
        try {
            Old.BACKGROUND.invoke(this, gge, mouseX, mouseY, delta);
        } catch (Throwable e) {
            throw VersionCompat.rethrow(e);
        }
    }
}
