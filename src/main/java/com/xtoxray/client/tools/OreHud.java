package com.xtoxray.client.tools;

import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

/** The HUD elements of {@link OreTools}. */
final class OreHud {
    private OreHud() {
    }

    /** A dial whose needle points to a vein, seen from the player. */
    record Needle(OreMap.Vein vein) implements HudContent {
        private static final int SIZE = 40;
        private static final int TEXT = 78;

        @Override
        public int width(Font font) {
            return SIZE + TEXT + (vein == null ? 0 : Math.max(0, font.width(name()) + 4 - TEXT));
        }

        @Override
        public int height() {
            return SIZE;
        }

        private Component name() {
            return Component.translatable("xtoxray.hud.vein", vein.ore().block.getName(), vein.blocks().size());
        }

        @Override
        public void draw(GuiGraphicsExtractor gge, Font font, int background) {
            if (background != 0) gge.fill(0, 0, width(font), SIZE, background);
            int middle = SIZE / 2;
            disc(gge, middle, 18, 0xFF8A8A8A);
            disc(gge, middle, 16, 0xFF1C2230);
            for (int[] mark : new int[][] {{0, -14}, {14, 0}, {0, 14}, {-14, 0}}) {
                gge.fill(middle + mark[0] - 1, middle + mark[1] - 1, middle + mark[0] + 1, middle + mark[1] + 1, 0xFF8A8A8A);
            }
            var player = Minecraft.getInstance().player;
            if (vein == null || player == null) {
                gge.text(font, Component.translatable("xtoxray.hud.compass_none"), SIZE + 2, middle - 4, 0xFFAAAAAA);
                return;
            }
            Vec3 way = vein.center().subtract(player.getEyePosition());
            double angle = Math.atan2(-way.x, way.z) - Math.toRadians(player.getYRot());
            gge.pose().pushMatrix();
            gge.pose().translate(middle, middle);
            gge.pose().rotate((float) angle);
            for (int i = 0; i < 13; i++) {
                int half = 1 + (13 - i) / 4;
                gge.fill(-half, -i - 1, half, -i, vein.ore().color());
                if (i < 9) gge.fill(-Math.max(1, half - 1), i, Math.max(1, half - 1), i + 1, 0xFF606878);
            }
            gge.pose().popMatrix();
            int up = (int) Math.round(way.y);
            gge.text(font, name(), SIZE + 1, 5, vein.ore().color());
            gge.text(font, Component.translatable("xtoxray.hud.compass_distance", Math.round(way.length())), SIZE + 1, 16, WHITE);
            gge.text(font, up == 0 ? Component.translatable("xtoxray.hud.compass_level")
                : Component.translatable(up > 0 ? "xtoxray.hud.compass_up" : "xtoxray.hud.compass_down", Math.abs(up)), SIZE + 1, 27, 0xFFAAAAAA);
        }

        private static void disc(GuiGraphicsExtractor gge, int middle, int radius, int color) {
            for (int y = -radius; y < radius; y++) {
                int half = (int) Math.round(Math.sqrt(radius * radius - (y + 0.5) * (y + 0.5)));
                gge.fill(middle - half, middle + y, middle + half, middle + y + 1, color);
            }
        }
    }

    /** How many ores are at which height around the player. */
    record Profile(int minY, int[][] counts, int max, boolean numbers, boolean ownHeight) implements HudContent {
        private static final int STEP = 8;
        private static final int BUCKETS = 24;
        private static final int ROW = 5;
        private static final int LABELS = 22;
        private static final int BARS = 56;

        static Profile of(OreMap map, ClientLevel level, Set<Ore> wanted, boolean numbers, boolean ownHeight) {
            int minY = level.getMinY();
            int[][] counts = new int[BUCKETS][Ore.values().length];
            int max = 1;
            for (List<OreMap.Found> chunk : map.found()) {
                for (OreMap.Found found : chunk) {
                    int bucket = (found.pos().getY() - minY) / STEP;
                    if (bucket >= 0 && bucket < BUCKETS && wanted.contains(found.ore())) counts[bucket][found.ore().ordinal()]++;
                }
            }
            for (int[] bucket : counts) max = Math.max(max, length(bucket));
            return new Profile(minY, counts, max, numbers, ownHeight);
        }

        /** Rare ores would be invisible next to coal, so the bar does not grow evenly with the number. */
        private static int share(int count) {
            return count == 0 ? 0 : (int) Math.ceil(10 * Math.sqrt(count));
        }

        private static int length(int[] bucket) {
            int sum = 0;
            for (int count : bucket) sum += share(count);
            return sum;
        }

        @Override
        public int width(Font font) {
            return LABELS + BARS + 4;
        }

        @Override
        public int height() {
            return BUCKETS * ROW + 6;
        }

        @Override
        public void draw(GuiGraphicsExtractor gge, Font font, int background) {
            if (background != 0) gge.fill(0, 0, width(font), height(), background);
            int bottom = 3 + BUCKETS * ROW;
            for (int i = 0; i < BUCKETS; i++) {
                int y = bottom - (i + 1) * ROW;
                float x = LABELS;
                for (Ore ore : Ore.values()) {
                    float next = x + (float) BARS * share(counts[i][ore.ordinal()]) / max;
                    if (Math.round(next) > Math.round(x)) gge.fill(Math.round(x), y, Math.round(next), y + ROW - 1, ore.color());
                    x = next;
                }
                int worldY = minY + i * STEP;
                if (numbers && worldY % 64 == 0) {
                    String label = Integer.toString(worldY);
                    gge.text(font, label, LABELS - 3 - font.width(label), Math.min(bottom - 8, y - 1), 0xFFAAAAAA);
                }
            }
            var player = Minecraft.getInstance().player;
            if (player == null || !ownHeight) return;
            int y = bottom - (int) Math.clamp((player.getY() - minY) * ROW / STEP, 0, BUCKETS * ROW);
            gge.fill(LABELS - 2, y - 1, LABELS + BARS + 2, y, WHITE);
            for (int i = 0; i < 3; i++) gge.fill(LABELS + BARS + 1 + i, y - 1 - i, LABELS + BARS + 2 + i, y + i, WHITE);
        }
    }
}
