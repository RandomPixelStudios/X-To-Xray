package com.xtoxray.client.tools;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** What a HUD element shows, at scale 1 with its top left corner at 0/0. {@link HudLayout} places and scales it. */
public interface HudContent {
    int WHITE = 0xFFFFFFFF;

    int width(Font font);

    int height();

    /** @param background its color, 0 = none */
    void draw(GuiGraphics gge, Font font, int background);

    /** White lines of text. */
    static Text text(List<Component> lines) {
        return new Text(lines, WHITE);
    }

    record Text(List<Component> lines, int color) implements HudContent {
        private static final int LINE_HEIGHT = 11;

        @Override
        public int width(Font font) {
            int width = 0;
            for (Component line : lines) width = Math.max(width, font.width(line));
            return width + 4;
        }

        @Override
        public int height() {
            return lines.size() * LINE_HEIGHT;
        }

        @Override
        public void draw(GuiGraphics gge, Font font, int background) {
            if (background != 0) gge.fill(0, 0, width(font), height(), background);
            for (int i = 0; i < lines.size(); i++) gge.drawString(font, lines.get(i), 2, 2 + i * LINE_HEIGHT, color);
        }
    }

    /** An item and one or two lines of text. */
    record Row(ItemStack item, Component text, Component detail) {
    }

    /** Rows below each other. */
    record Rows(List<Row> rows) implements HudContent {
        private static final int ROW_HEIGHT = 20;
        private static final int TEXT_X = 21;

        private static int rowWidth(Font font, Row row) {
            int text = font.width(row.text());
            if (row.detail() != null) text = Math.max(text, font.width(row.detail()));
            return TEXT_X + text + 4;
        }

        @Override
        public int width(Font font) {
            int width = 0;
            for (Row row : rows) width = Math.max(width, rowWidth(font, row));
            return width;
        }

        @Override
        public int height() {
            return rows.size() * ROW_HEIGHT;
        }

        @Override
        public void draw(GuiGraphics gge, Font font, int background) {
            if (background != 0) gge.fill(0, 0, width(font), height(), background);
            int y = 0;
            for (Row row : rows) {
                gge.renderItem(row.item(), 2, y + 2);
                gge.renderItemDecorations(font, row.item(), 2, y + 2);
                if (row.detail() == null) {
                    gge.drawString(font, row.text(), TEXT_X, y + 6, WHITE);
                } else {
                    gge.drawString(font, row.text(), TEXT_X, y + 1, WHITE);
                    gge.drawString(font, row.detail(), TEXT_X, y + 11, 0xFFAAAAAA);
                }
                y += ROW_HEIGHT;
            }
        }
    }

    /** Name and health of a mob. */
    record Health(Component name, float health, float max, boolean showNumbers) implements HudContent {
        private static final int BAR = 110;

        private String numbers() {
            if (!showNumbers) return "";
            return Math.round(Math.ceil(health)) + "/" + Math.round(max);
        }

        @Override
        public int width(Font font) {
            return Math.max(BAR, font.width(name) + font.width(numbers()) + 10) + 8;
        }

        @Override
        public int height() {
            return 24;
        }

        @Override
        public void draw(GuiGraphics gge, Font font, int background) {
            int width = width(font);
            if (background != 0) gge.fill(0, 0, width, height(), background);
            gge.drawString(font, name, 4, 3, WHITE);
            gge.drawString(font, numbers(), width - 4 - font.width(numbers()), 3, 0xFFFF7070);
            float share = Math.clamp(health / Math.max(1, max), 0, 1);
            int color = share > 0.6f ? 0xFF40D040 : share > 0.3f ? 0xFFF0C030 : 0xFFE03030;
            gge.fill(4, 14, width - 4, 20, 0xFF202020);
            gge.fill(5, 15, 5 + Math.round((width - 10) * share), 19, color);
        }
    }

    /** The 27 slots of the inventory without the hotbar. */
    record Slots(List<ItemStack> items) implements HudContent {
        private static final int SLOT = 18;

        @Override
        public int width(Font font) {
            return 9 * SLOT + 2;
        }

        @Override
        public int height() {
            return (items.size() + 8) / 9 * SLOT + 2;
        }

        @Override
        public void draw(GuiGraphics gge, Font font, int background) {
            if (background != 0) gge.fill(0, 0, width(font), height(), background);
            for (int i = 0; i < items.size(); i++) {
                int x = 1 + i % 9 * SLOT;
                int y = 1 + i / 9 * SLOT;
                if (background != 0) gge.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x30FFFFFF);
                ItemStack stack = items.get(i);
                if (stack.isEmpty()) continue;
                gge.renderItem(stack, x + 1, y + 1);
                gge.renderItemDecorations(font, stack, x + 1, y + 1);
            }
        }
    }
}
