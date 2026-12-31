package com.xtoxray.client.tools;

import com.xtoxray.tools.Tool;
import com.xtoxray.tools.Tool.Setting;
import com.xtoxray.tools.ToolSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Places the HUD elements, for the game and for the HUD editor. An element that was never moved is stacked in the
 * corner chosen in the settings. A moved one stores its position as a share of the free space, so it stays on
 * screen, and at its edge, for every window size and GUI scale.
 */
public final class HudLayout {
    private static final int MARGIN = 2;

    /** An element with its final position and size (already scaled) in GUI pixels. */
    public record Element(Tool tool, HudContent content, int x, int y, int width, int height, float scale, int background) {
        public boolean contains(double mx, double my) {
            return mx >= x && mx < x + width && my >= y && my < y + height;
        }
    }

    private HudLayout() {
    }

    public static List<Element> compute(ToolSettings settings, Map<Tool, HudContent> content, Font font, int screenW, int screenH) {
        ToolSettings.Corner corner = settings.getCorner();
        boolean right = corner == ToolSettings.Corner.TOP_RIGHT || corner == ToolSettings.Corner.BOTTOM_RIGHT;
        boolean bottom = corner == ToolSettings.Corner.BOTTOM_LEFT || corner == ToolSettings.Corner.BOTTOM_RIGHT;
        List<Element> result = new ArrayList<>();
        int stackHeight = 0;
        for (Map.Entry<Tool, HudContent> e : content.entrySet()) {
            Tool tool = e.getKey();
            float scale = settings.get(tool, Setting.HUD_SCALE) / 100f;
            int w = (int) Math.ceil(e.getValue().width(font) * scale);
            int h = (int) Math.ceil(e.getValue().height() * scale);
            int x = fromShare(settings.get(tool, Setting.HUD_X), screenW - w);
            int y = fromShare(settings.get(tool, Setting.HUD_Y), screenH - h);
            if (!isMoved(settings, tool)) {
                x = right ? screenW - MARGIN - w : MARGIN;
                y = MARGIN + stackHeight;
                stackHeight += h;
            }
            result.add(new Element(tool, e.getValue(), x, y, w, h, scale, settings.isOn(tool, Setting.HUD_BACKGROUND) ? settings.get(tool, Setting.HUD_OPACITY) * 255 / 100 << 24 : 0));
        }
        if (bottom) {
            int shift = screenH - 2 * MARGIN - stackHeight;
            result.replaceAll(e -> isMoved(settings, e.tool()) ? e
                : new Element(e.tool(), e.content(), e.x(), e.y() + shift, e.width(), e.height(), e.scale(), e.background()));
        }
        return result;
    }

    public static boolean isMoved(ToolSettings settings, Tool tool) {
        return settings.get(tool, Setting.HUD_X) >= 0 && settings.get(tool, Setting.HUD_Y) >= 0;
    }

    /** Stores a new top left position for an element of the given size. */
    public static void moveTo(ToolSettings settings, Tool tool, int x, int y, int width, int height, int screenW, int screenH) {
        settings.set(tool, Setting.HUD_X, toShare(x, screenW - width));
        settings.set(tool, Setting.HUD_Y, toShare(y, screenH - height));
    }

    /** Puts an element back into the corner at normal size. */
    public static void reset(ToolSettings settings, Tool tool) {
        for (String id : List.of(Setting.HUD_X, Setting.HUD_Y, Setting.HUD_SCALE, Setting.HUD_BACKGROUND, Setting.HUD_OPACITY)) {
            settings.set(tool, id, tool.setting(id).defaultValue());
        }
    }

    private static int fromShare(int share, int free) {
        return Math.round(Math.max(0, share) * (float) Math.max(0, free) / Setting.HUD_POSITION_MAX);
    }

    private static int toShare(int pos, int free) {
        if (free <= 0) return 0;
        return Math.round(Math.max(0, Math.min(free, pos)) * (float) Setting.HUD_POSITION_MAX / free);
    }

    public static void draw(GuiGraphicsExtractor gge, Font font, Element element) {
        gge.pose().pushMatrix();
        gge.pose().translate(element.x(), element.y());
        gge.pose().scale(element.scale(), element.scale());
        element.content().draw(gge, font, element.background());
        gge.pose().popMatrix();
    }
}
