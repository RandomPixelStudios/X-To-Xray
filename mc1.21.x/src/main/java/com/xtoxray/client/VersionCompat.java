package com.xtoxray.client;

import com.xtoxray.XtoXray;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.Consumer;
import java.net.URI;
import java.util.List;
//#if >=1.21.6
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
//#else
//$ import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
//#endif
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** What differs from the 26.x version of the mod. No reflection by name: names are different in the finished jar. */
public final class VersionCompat {
    private static final int LEFT = code("key.mouse.left");
    private static final int RIGHT = code("key.mouse.right");

    private VersionCompat() {
    }

    public static int code(String name) {
        return InputConstants.getKey(name).getValue();
    }

    public static boolean isLeftMouse(MouseButtonEvent event) {
        return event.button() == LEFT;
    }

    public static boolean isRightMouse(MouseButtonEvent event) {
        return event.button() == RIGHT;
    }

    public static void setOverlayMessage(Minecraft client, Component message) {
        client.gui.setOverlayMessage(message, false);
    }

    public static Screen screen(Minecraft client) {
        return client.screen;
    }

    public static boolean isHudHidden(Minecraft client) {
        return client.options.hideGui;
    }

    public static boolean isDebugScreenShown(Minecraft client) {
        return client.gui.getDebugOverlay().showDebugScreen();
    }

    public static void registerHud(Consumer<GuiGraphics> drawer) {
        //#if >=1.21.6
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(XtoXray.MOD_ID, "tools"), (graphics, delta) -> drawer.accept(graphics));
        //#else
        //$ HudRenderCallback.EVENT.register((graphics, delta) -> drawer.accept(graphics));
        //#endif
    }

    public static ClickEvent openUrl(String url) {
        //#if >=1.21.5
        return new ClickEvent.OpenUrl(URI.create(url));
        //#else
        //$ return new ClickEvent(ClickEvent.Action.OPEN_URL, url);
        //#endif
    }

    public static ClickEvent runCommand(String command) {
        //#if >=1.21.5
        return new ClickEvent.RunCommand(command);
        //#else
        //$ return new ClickEvent(ClickEvent.Action.RUN_COMMAND, command);
        //#endif
    }

    public static HoverEvent showText(Component text) {
        //#if >=1.21.5
        return new HoverEvent.ShowText(text);
        //#else
        //$ return new HoverEvent(HoverEvent.Action.SHOW_TEXT, text);
        //#endif
    }

    /** Hotbar and main inventory, without armor. */
    public static List<ItemStack> inventory(Player player) {
        //#if >=1.21.5
        return player.getInventory().getNonEquipmentItems();
        //#else
        //$ return player.getInventory().items;
        //#endif
    }

    public static Identifier id(ResourceKey<?> key) {
        //#if >=1.21.11
        return key.identifier();
        //#else
        //$ return key.location();
        //#endif
    }

    // ---- Drawing ----

    public static void push(GuiGraphics graphics, float x, float y, float scale, float angle) {
        //#if >=1.21.6
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().rotate(angle);
        graphics.pose().scale(scale, scale);
        //#else
        //$ graphics.pose().pushPose();
        //$ graphics.pose().translate(x, y, 0);
        //$ graphics.pose().mulPose(new org.joml.Quaternionf().rotationZ(angle));
        //$ graphics.pose().scale(scale, scale, 1);
        //#endif
    }

    public static void pop(GuiGraphics graphics) {
        //#if >=1.21.6
        graphics.pose().popMatrix();
        //#else
        //$ graphics.pose().popPose();
        //#endif
    }

    public static void outline(GuiGraphics graphics, int x, int y, int width, int height, int color) {
        graphics.fill(x, y, x + width, y + 1, color);
        graphics.fill(x, y + height - 1, x + width, y + height, color);
        graphics.fill(x, y + 1, x + 1, y + height - 1, color);
        graphics.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    /** Draws a whole texture into this area. */
    public static void image(GuiGraphics graphics, Identifier texture, int x, int y, int width, int height) {
        //#if >=1.21.6
        graphics.blit(texture, x, y, x + width, y + height, 0, 1, 0, 1);
        //#elif >=1.21.2
        //$ graphics.blit(net.minecraft.client.renderer.RenderType::guiTextured, texture, x, y, 0f, 0f, width, height, width, height);
        //#else
        //$ graphics.blit(texture, x, y, 0f, 0f, width, height, width, height);
        //#endif
    }

    public static void tooltipOf(GuiGraphics graphics, Font font, List<? extends Component> lines, int x, int y) {
        tooltip(graphics, font, lines.stream().map(Component::getVisualOrderText).toList(), x, y);
    }

    public static void tooltip(GuiGraphics graphics, Font font, List<FormattedCharSequence> lines, int x, int y) {
        //#if >=1.21.6
        graphics.setTooltipForNextFrame(font, lines, x, y);
        //#else
        //$ Screen screen = Minecraft.getInstance().screen;
        //$ if (screen != null) screen.setTooltipForNextRenderPass(lines);
        //#endif
    }

    public static SoundEvent sound(String id) {
        return SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id));
    }

    public static void setVisible(AbstractWidget widget, boolean visible) {
        widget.visible = visible;
    }

    public static void render(AbstractWidget widget, GuiGraphics graphics, int mouseX, int mouseY) {
        widget.render(graphics, mouseX, mouseY, 0f);
    }

    public static boolean canRebuildSections(Minecraft client) {
        return client.levelRenderer != null;
    }

    public static void setSectionDirty(Minecraft client, int x, int y, int z) {
        client.levelRenderer.setSectionDirty(x, y, z);
    }

    public static void rebuildAllChunks(Minecraft client) {
        client.levelRenderer.allChanged();
    }
}
