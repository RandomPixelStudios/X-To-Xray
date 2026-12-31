package com.xtoxray.client.tools;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/**
 * All ores in the chunks around the player, over the whole height, grouped into veins. At most one chunk
 * is scanned per tick, and the grouping runs on a background thread, so it never causes a lag spike.
 */
final class OreMap {
    private static final int CHUNKS = 2;
    private static final int SIDE = 2 * CHUNKS + 1;
    private static final int RESCAN_TICKS = 2;

    record Found(BlockPos pos, Ore ore) {
    }

    record Vein(Ore ore, List<BlockPos> blocks, Vec3 center) {
        double distance(Vec3 from) {
            return center.distanceTo(from);
        }

        boolean exists(ClientLevel level) {
            for (BlockPos pos : blocks) {
                if (Ore.of(level.getBlockState(pos).getBlock()) == ore) return true;
            }
            return false;
        }
    }

    private final Map<Long, List<Found>> chunks = new HashMap<>();
    private List<Vein> veins = List.of();
    private CompletableFuture<List<Vein>> grouping;
    /** Whether the ores changed since they were last grouped. */
    private boolean changed;
    private int version;
    private int next;
    private int ticks;

    void reset() {
        if (chunks.isEmpty() && grouping == null) return;
        chunks.clear();
        veins = List.of();
        grouping = null; // a result that is still being made is dropped
        changed = false;
        version++;
        next = 0;
    }

    List<Vein> veins() {
        return veins;
    }

    Iterable<List<Found>> found() {
        return chunks.values();
    }

    /** Changes whenever {@link #found()} does. */
    int version() {
        return version;
    }

    void tick(ClientLevel level, LocalPlayer player) {
        int cx = SectionPos.blockToSectionCoord(player.getBlockX());
        int cz = SectionPos.blockToSectionCoord(player.getBlockZ());
        if (chunks.keySet().removeIf(key -> Math.abs(ChunkPos.getX(key) - cx) > CHUNKS || Math.abs(ChunkPos.getZ(key) - cz) > CHUNKS)) {
            markChanged();
        }
        if (!scanNewChunk(level, cx, cz)) {
            // Everything is known. Look for changes at a slower pace.
            if (++ticks % RESCAN_TICKS == 0) {
                scanChunk(level, cx - CHUNKS + next % SIDE, cz - CHUNKS + next / SIDE);
                next = (next + 1) % (SIDE * SIDE);
            }
            if (changed && grouping == null) {
                changed = false;
                // The lists are immutable, so another thread can work with them.
                List<List<Found>> snapshot = List.copyOf(chunks.values());
                grouping = CompletableFuture.supplyAsync(() -> group(snapshot), Util.backgroundExecutor());
            }
        }
        if (grouping != null && grouping.isDone()) {
            if (!grouping.isCompletedExceptionally()) veins = grouping.join();
            grouping = null;
        }
    }

    /** @return false if all loaded chunks in range have been scanned before */
    private boolean scanNewChunk(ClientLevel level, int cx, int cz) {
        for (int ring = 0; ring <= CHUNKS; ring++) { // the nearest first
            for (int x = cx - ring; x <= cx + ring; x++) {
                for (int z = cz - ring; z <= cz + ring; z++) {
                    if (!chunks.containsKey(ChunkPos.asLong(x, z)) && scanChunk(level, x, z)) return true;
                }
            }
        }
        return false;
    }

    private boolean scanChunk(ClientLevel level, int x, int z) {
        LevelChunk chunk = level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false);
        if (chunk == null) return false;
        List<Found> found = scan(chunk);
        if (!found.equals(chunks.put(ChunkPos.asLong(x, z), found))) markChanged();
        return true;
    }

    private void markChanged() {
        changed = true;
        version++;
    }

    private static List<Found> scan(LevelChunk chunk) {
        List<Found> found = new ArrayList<>();
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(OreMap::isOre)) continue;
            int minY = chunk.getMinY() + i * 16;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (isOre(state)) {
                            found.add(new Found(chunk.getPos().getBlockAt(x, minY + y, z), Ore.of(state.getBlock())));
                        }
                    }
                }
            }
        }
        return List.copyOf(found);
    }

    private static boolean isOre(BlockState state) {
        return Ore.of(state.getBlock()) != null;
    }

    private static List<Vein> group(List<List<Found>> chunks) {
        Map<BlockPos, Ore> open = new HashMap<>();
        for (List<Found> list : chunks) {
            for (Found found : list) open.put(found.pos(), found.ore());
        }
        List<Vein> result = new ArrayList<>();
        for (List<Found> list : chunks) {
            for (Found found : list) {
                if (open.remove(found.pos()) == null) continue;
                List<BlockPos> blocks = new ArrayList<>();
                Deque<BlockPos> queue = new ArrayDeque<>(List.of(found.pos()));
                Vec3 sum = Vec3.ZERO;
                while (!queue.isEmpty()) {
                    BlockPos pos = queue.poll();
                    blocks.add(pos);
                    sum = sum.add(Vec3.atCenterOf(pos));
                    for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                        if (open.get(near) == found.ore()) {
                            open.remove(near);
                            queue.add(near.immutable());
                        }
                    }
                }
                result.add(new Vein(found.ore(), List.copyOf(blocks), sum.scale(1.0 / blocks.size())));
            }
        }
        return result;
    }
}
