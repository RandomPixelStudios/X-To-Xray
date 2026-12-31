package com.xtoxray.client.gui;

import com.xtoxray.client.ScreenSwitcher;
import com.xtoxray.client.VersionCompat;
import com.xtoxray.client.tools.HudContent;
import com.xtoxray.client.tools.HudLayout;
import com.xtoxray.client.tools.ToolsController;
import com.xtoxray.tools.Tool;
import com.xtoxray.tools.Tool.Setting;
import com.xtoxray.tools.ToolSettings;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Moves and scales the HUD elements with the mouse or the keyboard. Edits the working copy of
 * {@link XrayConfigScreen}, so nothing is saved here.
 */
public class HudEditorScreen extends CompatScreen {
    private static final int KEY_LEFT = VersionCompat.code("key.keyboard.left");
    private static final int KEY_RIGHT = VersionCompat.code("key.keyboard.right");
    private static final int KEY_UP = VersionCompat.code("key.keyboard.up");
    private static final int KEY_DOWN = VersionCompat.code("key.keyboard.down");
    private static final int KEY_EQUALS = VersionCompat.code("key.keyboard.equal");
    private static final int KEY_ADD = VersionCompat.code("key.keyboard.keypad.add");
    private static final int KEY_MINUS = VersionCompat.code("key.keyboard.minus");
    private static final int SCALE_STEP = 10;
    /** An element sticks to the middle of the screen within this distance. */
    private static final int SNAP = 4;
    private static final int OUTLINE = 0x80FFFFFF;
    private static final int OUTLINE_SELECTED = 0xFFFFFF55;
    private static final int GUIDE = 0x80FFFF55;

    private final Screen parent;
    private final ToolSettings settings;
    /** Shown even while it is switched off, because the editor was opened from its settings; may be null. */
    private final Tool extra;
    private Tool selected;
    private boolean dragging;
    private double grabX;
    private double grabY;
    private boolean snappedX;
    private boolean snappedY;

    public HudEditorScreen(Screen parent, ToolSettings settings, Tool extra) {
        super(Component.translatable("xtoxray.hud_editor.title"));
        this.parent = parent;
        this.settings = settings;
        this.extra = extra;
        this.selected = extra;
    }

    @Override
    protected void init() {
        int w = Math.min(200, this.width - 20);
        int x = (this.width - w) / 2;
        int y = this.height / 2 + 4;
        addRenderableWidget(Button.builder(cornerLabel(), btn -> {
            settings.setCorner(settings.getCorner().next());
            btn.setMessage(cornerLabel());
        }).pos(x, y).width(w).build());
        addRenderableWidget(Button.builder(Component.translatable("xtoxray.hud_editor.reset_all"), btn -> {
            for (Tool tool : Tool.values()) {
                if (tool.isHud()) HudLayout.reset(settings, tool);
            }
        }).pos(x, y + 24).width(w / 2 - 2).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.back"), btn -> onClose())
            .pos(x + w / 2 + 2, y + 24).width(w - w / 2 - 2).build());
    }

    private Component cornerLabel() {
        return Component.translatable("xtoxray.tools.hud_corner",
            Component.translatable("xtoxray.tools.hud_corner." + settings.getCorner().id()));
    }

    @Override
    public void onClose() {
        ScreenSwitcher.open(parent);
    }

    /** The elements as they will look in the game. */
    public List<HudLayout.Element> elements() {
        Map<Tool, HudContent> content = ToolsController.previewContent(settings, extra);
        return HudLayout.compute(settings, content, this.font, this.width, this.height);
    }

    private HudLayout.Element find(Tool tool) {
        for (HudLayout.Element e : elements()) {
            if (e.tool() == tool) return e;
        }
        return null;
    }

    private HudLayout.Element elementAt(double x, double y) {
        HudLayout.Element found = null; // the last one is drawn on top
        for (HudLayout.Element e : elements()) {
            if (e.contains(x, y)) found = e;
        }
        return found;
    }

    private void moveTo(HudLayout.Element e, int x, int y) {
        HudLayout.moveTo(settings, e.tool(), x, y, e.width(), e.height(), this.width, this.height);
    }

    private void changeScale(Tool tool, int delta) {
        HudLayout.Element before = find(tool);
        settings.set(tool, Setting.HUD_SCALE, settings.get(tool, Setting.HUD_SCALE) + delta);
        HudLayout.Element after = find(tool);
        // A moved element grows around its center; one in the corner stays there.
        if (before != null && after != null && HudLayout.isMoved(settings, tool)) {
            moveTo(after, before.x() + (before.width() - after.width()) / 2, before.y() + (before.height() - after.height()) / 2);
        }
    }

    // ---- Input ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        HudLayout.Element e = elementAt(event.x(), event.y());
        if (e == null) {
            selected = null;
            return super.mouseClicked(event, doubleClick);
        }
        setFocused(null);
        selected = e.tool();
        if (VersionCompat.isRightMouse(event)) {
            HudLayout.reset(settings, e.tool());
        } else if (VersionCompat.isLeftMouse(event)) {
            dragging = true;
            grabX = event.x() - e.x();
            grabY = event.y() - e.y();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        HudLayout.Element e = dragging ? find(selected) : null;
        if (e == null) return super.mouseDragged(event, deltaX, deltaY);
        int x = (int) Math.round(event.x() - grabX);
        int y = (int) Math.round(event.y() - grabY);
        int middleX = (this.width - e.width()) / 2;
        int middleY = (this.height - e.height()) / 2;
        snappedX = Math.abs(x - middleX) <= SNAP;
        snappedY = Math.abs(y - middleY) <= SNAP;
        moveTo(e, snappedX ? middleX : x, snappedY ? middleY : y);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragging = false;
        snappedX = false;
        snappedY = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        HudLayout.Element e = elementAt(mouseX, mouseY);
        if (e == null) return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
        selected = e.tool();
        changeScale(e.tool(), (int) Math.signum(deltaY) * SCALE_STEP);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        HudLayout.Element e = selected == null ? null : find(selected);
        if (e != null) {
            int key = event.key();
            if (key == KEY_LEFT) moveTo(e, e.x() - 1, e.y());
            else if (key == KEY_RIGHT) moveTo(e, e.x() + 1, e.y());
            else if (key == KEY_UP) moveTo(e, e.x(), e.y() - 1);
            else if (key == KEY_DOWN) moveTo(e, e.x(), e.y() + 1);
            else if (key == KEY_EQUALS || key == KEY_ADD) changeScale(selected, SCALE_STEP);
            else if (key == KEY_MINUS) changeScale(selected, -SCALE_STEP);
            else return super.keyPressed(event);
            return true;
        }
        return super.keyPressed(event);
    }

    // ---- Rendering ----

    @Override
    protected boolean drawOwnBackground(GuiGraphics gge) {
        if (this.minecraft.level == null) return false;
        // In a world, keep the game visible without the menu blur.
        gge.fill(0, 0, this.width, this.height, 0x60000000);
        return true;
    }

    @Override
    protected void drawContents(GuiGraphics gge) {
        List<HudLayout.Element> elements = elements();
        int textW = Math.min(300, this.width - 20);
        var help = this.font.split(Component.translatable(elements.isEmpty() ? "xtoxray.hud_editor.empty" : "xtoxray.hud_editor.help"), textW);
        int y = this.height / 2 - 16 - help.size() * 10;
        gge.drawCenteredString(this.font, this.title, this.width / 2, y - 14, 0xFFFFFFFF);
        for (var line : help) {
            gge.drawCenteredString(this.font, line, this.width / 2, y, 0xFFAAAAAA);
            y += 10;
        }
        if (selected != null) {
            gge.drawCenteredString(this.font, Component.translatable("xtoxray.hud_editor.selected",
                Component.translatable(selected.nameKey()), settings.get(selected, Setting.HUD_SCALE)), this.width / 2, y + 2, OUTLINE_SELECTED);
        }
        if (snappedX) gge.fill(this.width / 2, 0, this.width / 2 + 1, this.height, GUIDE);
        if (snappedY) gge.fill(0, this.height / 2, this.width, this.height / 2 + 1, GUIDE);
        for (HudLayout.Element e : elements) {
            HudLayout.draw(gge, this.font, e);
            VersionCompat.outline(gge, e.x(), e.y(), e.width(), e.height(), e.tool() == selected ? OUTLINE_SELECTED : OUTLINE);
        }
    }
}
