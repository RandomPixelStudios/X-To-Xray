package com.xtoxray.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Gives all screens the input events of 1.21.9, also on older versions. */
abstract class InputScreen extends Screen {
    protected InputScreen(Component title) {
        super(title);
    }

    //#if >=1.21.6
    /** For screens that draw below their widgets. The game has already drawn the background. */
    protected void backgroundFirst(GuiGraphics gge, int mouseX, int mouseY, float delta) {
    }
    //#else
    //$ private boolean backgroundDrawn;
    //$
    //$ /** For screens that draw below their widgets: Screen.render would draw the background over it. */
    //$ protected void backgroundFirst(GuiGraphics gge, int mouseX, int mouseY, float delta) {
    //$     renderBackground(gge, mouseX, mouseY, delta);
    //$     backgroundDrawn = true;
    //$ }
    //$
    //$ @Override
    //$ public void renderBackground(GuiGraphics gge, int mouseX, int mouseY, float delta) {
    //$     if (!backgroundDrawn) super.renderBackground(gge, mouseX, mouseY, delta);
    //$     backgroundDrawn = false;
    //$ }
    //#endif
    //#if <1.21.9
    //$
    //$ public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
    //$     return super.mouseClicked(event.x(), event.y(), event.button());
    //$ }
    //$
    //$ public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
    //$     return super.mouseDragged(event.x(), event.y(), event.button(), deltaX, deltaY);
    //$ }
    //$
    //$ public boolean mouseReleased(MouseButtonEvent event) {
    //$     return super.mouseReleased(event.x(), event.y(), event.button());
    //$ }
    //$
    //$ public boolean keyPressed(KeyEvent event) {
    //$     return super.keyPressed(event.key(), event.scancode(), event.modifiers());
    //$ }
    //$
    //$ @Override
    //$ public final boolean mouseClicked(double x, double y, int button) {
    //$     return mouseClicked(new MouseButtonEvent(x, y, new com.xtoxray.compat.MouseButtonInfo(button, 0)), false);
    //$ }
    //$
    //$ @Override
    //$ public final boolean mouseDragged(double x, double y, int button, double deltaX, double deltaY) {
    //$     return mouseDragged(new MouseButtonEvent(x, y, new com.xtoxray.compat.MouseButtonInfo(button, 0)), deltaX, deltaY);
    //$ }
    //$
    //$ @Override
    //$ public final boolean mouseReleased(double x, double y, int button) {
    //$     return mouseReleased(new MouseButtonEvent(x, y, new com.xtoxray.compat.MouseButtonInfo(button, 0)));
    //$ }
    //$
    //$ @Override
    //$ public final boolean keyPressed(int key, int scancode, int modifiers) {
    //$     return keyPressed(new KeyEvent(key, scancode, modifiers));
    //$ }
    //#endif
}
