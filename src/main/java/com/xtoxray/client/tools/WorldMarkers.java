package com.xtoxray.client.tools;

import com.xtoxray.tools.Tool;
import com.xtoxray.tools.ToolSettings;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws the markers of the tools into the world: ores, storage, lava and the death point. */
final class WorldMarkers {
    private static final int STORAGE_INTERVAL = 20;
    private static final int LAVA_INTERVAL = 10;
    private static final int MAX_LAVA = 400;
    /** The label of a far away death point is drawn at this distance, so it is always visible. */
    private static final double LABEL_DISTANCE = 24;

    private record Box(BlockPos pos, int color) {
    }

    private List<Box> storage = List.of();
    private List<BlockPos> lava = List.of();
    private double lavaDistance = Double.MAX_VALUE;
    private int ticks;

    void reset() {
        storage = List.of();
        lava = List.of();
        lavaDistance = Double.MAX_VALUE;
        ticks = 0;
    }

    int lavaCount() {
        return lava.size();
    }

    /** In blocks from the player's eyes; huge if there is none. */
    double lavaDistance() {
        return lavaDistance;
    }

    int storageCount() {
        return storage.size();
    }

    void scan(ClientLevel level, LocalPlayer player, ToolSettings settings) {
        ticks++;
        if (!ToolsController.isActive(Tool.STORAGE_FINDER)) {
            storage = List.of();
        } else if (ticks % STORAGE_INTERVAL == 0 || storage.isEmpty()) {
            storage = findStorage(level, player, settings);
        }
        if (!ToolsController.isActive(Tool.LAVA_FINDER)) {
            lava = List.of();
            lavaDistance = Double.MAX_VALUE;
        } else if (ticks % LAVA_INTERVAL == 0) {
            findLava(level, player, settings.get(Tool.LAVA_FINDER, "range"));
        }
    }

    /** Only the outside of a lava lake is marked, the blocks within it would just hide everything. */
    private void findLava(ClientLevel level, LocalPlayer player, int range) {
        List<BlockPos> found = new ArrayList<>();
        BlockPos center = BlockPos.containing(player.getEyePosition());
        double nearest = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-range, -range, -range), center.offset(range, range, range))) {
            if (!level.getFluidState(pos).is(FluidTags.LAVA)) continue;
            nearest = Math.min(nearest, pos.distSqr(center));
            if (found.size() >= MAX_LAVA) continue;
            for (Direction direction : Direction.values()) {
                if (!level.getFluidState(pos.relative(direction)).is(FluidTags.LAVA)) {
                    found.add(pos.immutable());
                    break;
                }
            }
        }
        lava = found;
        lavaDistance = Math.sqrt(nearest);
    }

    private static List<Box> findStorage(ClientLevel level, LocalPlayer player, ToolSettings settings) {
        int chunks = settings.get(Tool.STORAGE_FINDER, "chunks");
        List<Box> found = new ArrayList<>();
        int cx = SectionPos.blockToSectionCoord(player.getBlockX());
        int cz = SectionPos.blockToSectionCoord(player.blockPosition().getZ());
        for (int x = cx - chunks; x <= cx + chunks; x++) {
            for (int z = cz - chunks; z <= cz + chunks; z++) {
                LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
                if (chunk == null) continue;
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    int color = storageColor(entity, settings);
                    if (color != 0) found.add(new Box(entity.getBlockPos(), color));
                }
            }
        }
        return found;
    }

    private static int storageColor(BlockEntity entity, ToolSettings settings) {
        if (entity instanceof ChestBlockEntity) return settings.isOn(Tool.STORAGE_FINDER, "chests") ? 0xFFFFAA00 : 0;
        if (entity instanceof BarrelBlockEntity) return settings.isOn(Tool.STORAGE_FINDER, "barrels") ? 0xFFC08040 : 0;
        if (entity instanceof ShulkerBoxBlockEntity) return settings.isOn(Tool.STORAGE_FINDER, "shulkers") ? 0xFFFF55FF : 0;
        if (entity instanceof EnderChestBlockEntity) return settings.isOn(Tool.STORAGE_FINDER, "ender_chests") ? 0xFF20C0A0 : 0;
        if (entity instanceof SpawnerBlockEntity) return settings.isOn(Tool.STORAGE_FINDER, "spawners") ? 0xFF5080FF : 0;
        return 0;
    }

    /** Must be called every tick: the markers only live until the next one. */
    void draw(Minecraft client, ToolSettings settings, Entity creeper, List<OreFinder.Match> ores, BlockPos deathPos, Runnable more) {
        try (var collection = client.collectPerTickGizmos()) {
            if (settings.isOn(Tool.ORE_FINDER, "boxes")) {
                boolean fill = settings.isOn(Tool.ORE_FINDER, "fill");
                for (OreFinder.Match ore : ores) box(ore.pos(), oreColor(ore.block()), fill);
            }
            if (settings.isOn(Tool.ORE_FINDER, "line") && !ores.isEmpty() && client.player != null) {
                OreFinder.Match nearest = ores.getFirst();
                Vec3 start = client.player.position().add(client.player.getViewVector(1).multiply(1, 0, 1)).add(0, 0.2, 0);
                Gizmos.line(start, Vec3.atCenterOf(nearest.pos()), oreColor(nearest.block()), 4).setAlwaysOnTop();
            }
            if (settings.isOn(Tool.LAVA_FINDER, "mark")) {
                int color = 0xFF000000 | settings.rgb(Tool.LAVA_FINDER, "color");
                for (BlockPos pos : lava) box(pos, color, true);
            }
            boolean fillStorage = settings.isOn(Tool.STORAGE_FINDER, "fill");
            for (Box box : storage) box(box.pos(), box.color(), fillStorage);
            if (creeper != null) {
                Gizmos.cuboid(creeper.getBoundingBox().inflate(0.1), GizmoStyle.strokeAndFill(0xFF40FF40, 3, 0x3040FF40)).setAlwaysOnTop();
            }
            if (ToolsController.showItemNames() && client.level != null && client.player != null) drawItemNames(client.level, client.player, settings);
            more.run();
            if (deathPos != null && client.player != null) drawDeathPoint(client.player, deathPos, settings);
        }
    }

    private static void box(BlockPos pos, int color, boolean fill) {
        Gizmos.cuboid(new AABB(pos).deflate(0.02), GizmoStyle.strokeAndFill(color, 2, fill ? color & 0x00FFFFFF | 0x30000000 : 0)).setAlwaysOnTop();
    }

    private static void drawItemNames(ClientLevel level, LocalPlayer player, ToolSettings settings) {
        int left = settings.get(Tool.ITEM_FINDER, "max_names");
        boolean showCount = settings.isOn(Tool.ITEM_FINDER, "count");
        int color = 0xFF000000 | settings.rgb(Tool.ITEM_FINDER, "color");
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof ItemEntity item) || !ToolsController.isOnRadar(item)) continue;
            if (left-- == 0) return;
            int count = item.getItem().getCount();
            String text = item.getItem().getHoverName().getString() + (showCount && count > 1 ? " x" + count : "");
            float scale = (float) Math.max(0.4, item.distanceTo(player) / 9);
            Gizmos.billboardText(text, item.position().add(0, 0.6 + scale * 0.3, 0),
                TextGizmo.Style.forColorAndCentered(color).withScale(scale)).setAlwaysOnTop();
        }
    }

    private static void drawDeathPoint(LocalPlayer player, BlockPos pos, ToolSettings settings) {
        int color = 0xFF000000 | settings.rgb(Tool.DEATH_POINT, "color");
        Vec3 bottom = Vec3.atBottomCenterOf(pos);
        Vec3 eye = player.getEyePosition();
        Vec3 offset = bottom.add(0, 1.2, 0).subtract(eye);
        double distance = offset.length();
        // The beam starts above the label, whose size on the screen stays about the same.
        double beamStart = bottom.y + 2 + distance * 0.06;
        AABB beam = new AABB(bottom.x - 0.1, beamStart, bottom.z - 0.1, bottom.x + 0.1, beamStart + 60, bottom.z + 0.1);
        if (settings.isOn(Tool.DEATH_POINT, "beam")) Gizmos.cuboid(beam, GizmoStyle.strokeAndFill(color, 2, color & 0x60FFFFFF)).setAlwaysOnTop();
        if (!settings.isOn(Tool.DEATH_POINT, "distance")) return;
        Vec3 label = distance > LABEL_DISTANCE ? eye.add(offset.scale(LABEL_DISTANCE / distance)) : eye.add(offset);
        float scale = (float) Math.max(0.5, Math.min(distance, LABEL_DISTANCE) / 5);
        Gizmos.billboardText("\u2620 " + Math.round(distance) + " m", label,
            TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(scale)).setAlwaysOnTop();
    }

    static int oreColor(Block block) {
        String id = BuiltInRegistries.BLOCK.getKey(block).getPath();
        if (id.contains("diamond")) return 0xFF40F0F0;
        if (id.contains("emerald")) return 0xFF30E060;
        if (id.contains("gold")) return 0xFFFFE040;
        if (id.contains("redstone")) return 0xFFFF3030;
        if (id.contains("lapis")) return 0xFF4060FF;
        if (id.contains("copper")) return 0xFFE08050;
        if (id.contains("iron")) return 0xFFE0C0A0;
        if (id.contains("coal")) return 0xFF606060;
        if (id.contains("debris")) return 0xFFB07050;
        if (id.contains("chest")) return 0xFFFFAA00;
        return 0xFFFFFFFF;
    }
}
