package com.xtoxray.client.tools;

import com.xtoxray.XrayState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;

/**
 * Looks for the whitelisted blocks around the player. A scan is spread over several ticks (a few horizontal
 * layers each), so it never causes a lag spike. Water and lava are ignored, they are everywhere.
 */
final class OreFinder {
    private static final int LAYERS_PER_TICK = 4;

    record Match(BlockPos pos, Block block, double distanceSqr) {
    }

    private BlockPos center;
    private int range;
    private int layer;
    private List<Match> found = new ArrayList<>();
    private List<Match> result = List.of();

    void reset() {
        center = null;
        result = List.of();
    }

    /** The nearest matches of the last complete scan, nearest first. */
    List<Match> result() {
        return result;
    }

    void tick(ClientLevel level, LocalPlayer player, int wantedRange, int max) {
        // A mined block must not stay marked until the next scan is complete.
        if (!result.isEmpty()) {
            result = result.stream().filter(m -> level.getBlockState(m.pos()).is(m.block())).toList();
        }
        if (center == null) {
            center = player.blockPosition();
            range = wantedRange;
            layer = -range;
            found = new ArrayList<>();
        }
        Set<Block> whitelist = XrayState.getInstance().getWhitelist();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < LAYERS_PER_TICK && layer <= range; i++, layer++) {
            int y = center.getY() + layer;
            if (y < level.getMinY() || y > level.getMaxY()) continue;
            for (int dx = -range; dx <= range; dx++) {
                for (int dz = -range; dz <= range; dz++) {
                    int distance = dx * dx + layer * layer + dz * dz;
                    if (distance > range * range) continue;
                    Block block = level.getBlockState(pos.set(center.getX() + dx, y, center.getZ() + dz)).getBlock();
                    if (whitelist.contains(block) && !(block instanceof LiquidBlock)) {
                        found.add(new Match(pos.immutable(), block, distance));
                    }
                }
            }
        }
        if (layer > range) {
            found.sort(Comparator.comparingDouble(Match::distanceSqr));
            result = List.copyOf(found.subList(0, Math.min(max, found.size())));
            center = null; // start over around the player's new position
        }
    }
}
