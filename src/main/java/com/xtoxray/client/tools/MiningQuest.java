package com.xtoxray.client.tools;

import java.util.List;
import java.util.Random;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Small random mining tasks against the clock. */
final class MiningQuest {
    private static final int ANY_HEIGHT = Integer.MAX_VALUE;
    private static final int PAUSE_TICKS = 60;

    private record Task(Ore ore, int count, int belowY) {
    }

    private static final List<Task> OVERWORLD = List.of(
        new Task(Ore.COAL, 12, ANY_HEIGHT), new Task(Ore.IRON, 8, ANY_HEIGHT), new Task(Ore.COPPER, 10, ANY_HEIGHT),
        new Task(Ore.GOLD, 5, 0), new Task(Ore.REDSTONE, 6, 0), new Task(Ore.LAPIS, 4, ANY_HEIGHT), new Task(Ore.DIAMOND, 3, 0), new Task(Ore.IRON, 5, 0));
    private static final List<Task> NETHER = List.of(
        new Task(Ore.QUARTZ, 14, ANY_HEIGHT), new Task(Ore.NETHER_GOLD, 8, ANY_HEIGHT), new Task(Ore.DEBRIS, 1, 24));

    private final Random random = new Random();
    private Task task;
    private boolean nether;
    private int needed;
    private int mined;
    private int ticksLeft;
    private int pause;
    private int streak;

    void reset() {
        task = null;
        streak = 0;
        pause = 0;
    }

    int streak() {
        return streak;
    }

    /** For the pictures and the tests. */
    void start(Ore ore, int minutes) {
        for (Task candidate : OVERWORLD) {
            if (candidate.ore() == ore) task = candidate;
        }
        mined = 0;
        needed = task.count();
        ticksLeft = minutes * 1200;
        pause = 0;
    }

    /** @return a message if the time ran out */
    Component tick(ClientLevel level, int minutes, int amount, boolean height) {
        boolean inNether = level.dimension() == Level.NETHER;
        if (level.dimension() == Level.END) return null;
        if (task == null || nether != inNether) {
            if (pause > 0 && --pause > 0) return null;
            nether = inNether;
            List<Task> tasks = (nether ? NETHER : OVERWORLD).stream().filter(t -> height || t.belowY() == ANY_HEIGHT).toList();
            task = tasks.get(random.nextInt(tasks.size()));
            mined = 0;
            needed = Math.max(1, Math.round(task.count() * amount / 100f));
            ticksLeft = minutes * 1200;
        }
        if (--ticksLeft > 0) return null;
        task = null;
        pause = PAUSE_TICKS;
        streak = 0;
        return Component.translatable("xtoxray.tool.mining_quests.failed").withStyle(ChatFormatting.RED);
    }

    /** @return a message if this block completed the quest */
    Component onMined(Block block, int y) {
        if (task == null || Ore.of(block) != task.ore() || y >= task.belowY() || ++mined < needed) return null;
        task = null;
        pause = PAUSE_TICKS;
        streak++;
        return Component.translatable("xtoxray.tool.mining_quests.done", streak).withStyle(ChatFormatting.GREEN);
    }

    HudContent hud() {
        if (task == null) return null;
        MutableComponent text = Component.translatable("xtoxray.hud.quest", task.ore().block.getName(), mined, needed);
        if (task.belowY() != ANY_HEIGHT) text.append(" ").append(Component.translatable("xtoxray.hud.quest_below", task.belowY()));
        String time = String.format(java.util.Locale.ROOT, "%d:%02d", ticksLeft / 1200, ticksLeft / 20 % 60);
        return new HudContent.Rows(List.of(new HudContent.Row(new ItemStack(task.ore().block), text,
            Component.translatable("xtoxray.hud.quest_time", time, streak))));
    }
}
