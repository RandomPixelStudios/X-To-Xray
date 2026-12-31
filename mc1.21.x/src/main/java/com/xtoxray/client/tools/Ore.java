package com.xtoxray.client.tools;

import com.xtoxray.tools.Tool;
import com.xtoxray.tools.ToolSettings;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** The ores, with their stone and deepslate variants as one kind. */
enum Ore {
    DEBRIS("ancient_debris", 50, 1, Blocks.ANCIENT_DEBRIS, Items.ANCIENT_DEBRIS, false),
    DIAMOND("diamond_ore", 30, 1, Blocks.DIAMOND_ORE, Items.DIAMOND, true),
    EMERALD("emerald_ore", 25, 1, Blocks.EMERALD_ORE, Items.EMERALD, true),
    GOLD("gold_ore", 8, 1, Blocks.GOLD_ORE, Items.RAW_GOLD, true),
    IRON("iron_ore", 6, 1, Blocks.IRON_ORE, Items.RAW_IRON, true),
    LAPIS("lapis_ore", 5, 6.5, Blocks.LAPIS_ORE, Items.LAPIS_LAZULI, true),
    REDSTONE("redstone_ore", 4, 4.5, Blocks.REDSTONE_ORE, Items.REDSTONE, true),
    NETHER_GOLD("nether_gold_ore", 2, 4, Blocks.NETHER_GOLD_ORE, Items.GOLD_NUGGET, true),
    QUARTZ("nether_quartz_ore", 2, 1, Blocks.NETHER_QUARTZ_ORE, Items.QUARTZ, true),
    COPPER("copper_ore", 2, 3.5, Blocks.COPPER_ORE, Items.RAW_COPPER, true),
    COAL("coal_ore", 1, 1, Blocks.COAL_ORE, Items.COAL, true);

    private static final Map<Block, Ore> BY_BLOCK = new HashMap<>();

    static {
        for (Ore ore : values()) {
            for (String prefix : new String[] {"", "deepslate_"}) {
                BuiltInRegistries.BLOCK.stream()
                    .filter(b -> BuiltInRegistries.BLOCK.getKey(b).toString().equals("minecraft:" + prefix + ore.path))
                    .forEach(b -> BY_BLOCK.put(b, ore));
            }
        }
    }

    private final String path;
    /** How much one block is worth compared to coal. */
    final double value;
    /** What one block drops on average without Fortune. */
    final double drops;
    final Block block;
    final Item item;
    final boolean fortune;

    Ore(String path, double value, double drops, Block block, Item item, boolean fortune) {
        this.path = path;
        this.value = value;
        this.drops = drops;
        this.block = block;
        this.item = item;
        this.fortune = fortune;
    }

    /** @return null if the block is not an ore */
    static Ore of(Block block) {
        return BY_BLOCK.get(block);
    }

    /** The kinds of ore that are switched on in the settings of a tool. */
    static Set<Ore> wanted(ToolSettings settings, Tool tool) {
        Set<Ore> wanted = EnumSet.noneOf(Ore.class);
        for (Ore ore : values()) {
            if (settings.isOn(tool, Tool.Setting.ORE_PREFIX + ore.name().toLowerCase(Locale.ROOT))) wanted.add(ore);
        }
        return wanted;
    }

    int color() {
        return WorldMarkers.oreColor(block);
    }

    double averageDrops(int fortuneLevel) {
        if (!fortune || fortuneLevel <= 0) return drops;
        if (this == REDSTONE) return drops + fortuneLevel / 2.0;
        return drops * (1 + fortuneLevel * (fortuneLevel + 1) / (2.0 * (fortuneLevel + 2)));
    }
}
