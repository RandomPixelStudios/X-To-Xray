package com.xtoxray.client.tools;

import com.xtoxray.client.VersionCompat;
import com.xtoxray.tools.Tool;
import com.xtoxray.tools.ToolSettings;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** The tools that are all about finding and mining ores: compass, planner, vein scanner, depth profile, ... */
final class OreTools {
    private static final Tool[] NEED_MAP = {Tool.ORE_COMPASS, Tool.TUNNEL_PLANNER, Tool.DEPTH_PROFILE};
    private static final int MAX_VEIN = 64;
    /** An ore counts as missed once the player is this far away from it. */
    private static final double MISSED_DISTANCE = 9;

    private final OreMap map = new OreMap();
    private final TunnelPlanner planner = new TunnelPlanner();
    final MiningQuest quest = new MiningQuest();

    private OreMap.Vein compassTarget;
    private OreMap.Vein scanned;
    private HudContent profile;
    /** What the profile was made from; it only has to be made again when this changes. */
    private List<Object> profileKey;
    private final Map<BlockPos, Ore> passed = new HashMap<>();
    private final Map<BlockPos, Ore> missed = new HashMap<>();

    void reset() {
        map.reset();
        profile = null;
        planner.reset();
        quest.reset();
        compassTarget = null;
        scanned = null;
        passed.clear();
        missed.clear();
    }

    void tick(ClientLevel level, LocalPlayer player, ToolSettings settings) {
        boolean needed = false;
        for (Tool tool : NEED_MAP) needed |= ToolsController.isActive(tool);
        if (needed) map.tick(level, player);
        else map.reset();

        compassTarget = ToolsController.isActive(Tool.ORE_COMPASS) ? bestVein(level, player, settings) : null;
        if (ToolsController.isActive(Tool.TUNNEL_PLANNER)) {
            planner.tick(level, player, map.veins(), new TunnelPlanner.Plan(settings.get(Tool.TUNNEL_PLANNER, "range"),
                settings.get(Tool.TUNNEL_PLANNER, "veins"), settings.get(Tool.TUNNEL_PLANNER, "min_size"),
                settings.isOn(Tool.TUNNEL_PLANNER, "avoid_water"), Ore.wanted(settings, Tool.TUNNEL_PLANNER)));
        } else {
            planner.reset();
        }
        scanned = ToolsController.isActive(Tool.VEIN_SCANNER) ? scanVein(level, player, settings.get(Tool.VEIN_SCANNER, "reach")) : null;
        tickMissed(level, player, settings);
    }

    private static boolean isStill(ClientLevel level, BlockPos pos, Ore ore) {
        return Ore.of(level.getBlockState(pos).getBlock()) == ore;
    }

    /** The vein that is worth the way the most, or just the nearest one. Stays with the last one unless another is clearly better. */
    private OreMap.Vein bestVein(ClientLevel level, LocalPlayer player, ToolSettings settings) {
        int range = settings.get(Tool.ORE_COMPASS, "range");
        boolean nearest = settings.option(Tool.ORE_COMPASS, "target").equals("nearest");
        Set<Ore> wanted = Ore.wanted(settings, Tool.ORE_COMPASS);
        Vec3 from = player.position();
        OreMap.Vein best = null;
        double bestScore = 0;
        for (OreMap.Vein vein : map.veins()) {
            double distance = vein.distance(from);
            if (distance > range || !wanted.contains(vein.ore())) continue;
            double score = nearest ? 1 / (distance + 1) : vein.ore().value * Math.sqrt(vein.blocks().size()) / (distance + 10);
            if (compassTarget != null && vein.ore() == compassTarget.ore() && vein.center().distanceTo(compassTarget.center()) < 2) score *= 1.3;
            if (score > bestScore && vein.exists(level)) {
                best = vein;
                bestScore = score;
            }
        }
        return best;
    }

    private static OreMap.Vein scanVein(ClientLevel level, LocalPlayer player, int reach) {
        Vec3 eye = player.getEyePosition();
        var hit = level.clip(new ClipContext(eye, eye.add(player.getViewVector(1).scale(reach)),
            ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        Ore ore = Ore.of(level.getBlockState(hit.getBlockPos()).getBlock());
        if (ore == null) return null;
        List<BlockPos> blocks = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>(Set.of(hit.getBlockPos()));
        Deque<BlockPos> queue = new ArrayDeque<>(seen);
        while (!queue.isEmpty() && blocks.size() < MAX_VEIN) {
            BlockPos pos = queue.poll();
            blocks.add(pos);
            for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
                if (!isStill(level, near, ore)) continue;
                BlockPos next = near.immutable();
                if (seen.add(next)) queue.add(next);
            }
        }
        return new OreMap.Vein(ore, blocks, Vec3.atCenterOf(hit.getBlockPos()));
    }

    /** Remembers the ores close to the player's way under the ground, until they are mined. */
    private void tickMissed(ClientLevel level, LocalPlayer player, ToolSettings settings) {
        if (!ToolsController.isActive(Tool.MISSED_ORES)) {
            passed.clear();
            missed.clear();
            return;
        }
        Vec3 center = player.getBoundingBox().getCenter();
        BlockPos block = BlockPos.containing(center);
        Set<Ore> wanted = Ore.wanted(settings, Tool.MISSED_ORES);
        if (level.getBrightness(LightLayer.SKY, block) == 0) {
            int radius = settings.get(Tool.MISSED_ORES, "distance");
            for (BlockPos pos : BlockPos.betweenClosed(block.offset(-radius, -radius, -radius), block.offset(radius, radius, radius))) {
                Ore ore = Ore.of(level.getBlockState(pos).getBlock());
                if (ore != null && wanted.contains(ore) && !missed.containsKey(pos)) passed.put(pos.immutable(), ore);
            }
        }
        for (Iterator<Map.Entry<BlockPos, Ore>> it = passed.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Ore> e = it.next();
            if (e.getKey().distToCenterSqr(center) < MISSED_DISTANCE * MISSED_DISTANCE) continue;
            if (isStill(level, e.getKey(), e.getValue())) {
                missed.put(e.getKey(), e.getValue());
                if (settings.isOn(Tool.MISSED_ORES, "sound")) player.playSound(VersionCompat.sound("block.note_block.bell"), 0.6f, 0.8f);
            }
            it.remove();
        }
        missed.entrySet().removeIf(e -> !wanted.contains(e.getValue()) || level.isLoaded(e.getKey()) && !isStill(level, e.getKey(), e.getValue()));
    }

    // ---- HUD ----

    void addHud(Map<Tool, HudContent> content, LocalPlayer player, ClientLevel level, ToolSettings settings) {
        if (ToolsController.isActive(Tool.ORE_COMPASS)) {
            content.put(Tool.ORE_COMPASS, new OreHud.Needle(compassTarget));
        }
        if (scanned != null) content.put(Tool.VEIN_SCANNER, scannerHud(player, level, settings.isOn(Tool.VEIN_SCANNER, "drops")));
        if (ToolsController.isActive(Tool.DEPTH_PROFILE) && !player.isReducedDebugInfo()) {
            Set<Ore> wanted = Ore.wanted(settings, Tool.DEPTH_PROFILE);
            boolean numbers = settings.isOn(Tool.DEPTH_PROFILE, "numbers");
            boolean ownHeight = settings.isOn(Tool.DEPTH_PROFILE, "own_height");
            List<Object> key = List.of(map.version(), wanted, numbers, ownHeight, level.getMinY());
            if (profile == null || !key.equals(profileKey)) {
                profile = OreHud.Profile.of(map, level, wanted, numbers, ownHeight);
                profileKey = key;
            }
            content.put(Tool.DEPTH_PROFILE, profile);
        }
        if (ToolsController.isActive(Tool.MINING_QUESTS) && quest.hud() != null) content.put(Tool.MINING_QUESTS, quest.hud());
        if (ToolsController.isActive(Tool.MISSED_ORES) && !missed.isEmpty()) {
            Map<Ore, Integer> counts = new EnumMap<>(Ore.class); // most valuable first
            missed.values().forEach(ore -> counts.merge(ore, 1, Integer::sum));
            List<HudContent.Row> rows = new ArrayList<>();
            counts.forEach((ore, count) -> {
                if (rows.size() < 4) {
                    rows.add(new HudContent.Row(new ItemStack(ore.block), Component.translatable("xtoxray.hud.missed", count).withColor(0xFF9090), null));
                }
            });
            content.put(Tool.MISSED_ORES, new HudContent.Rows(rows));
        }
    }

    private HudContent scannerHud(LocalPlayer player, ClientLevel level, boolean showDrops) {
        Ore ore = scanned.ore();
        int size = scanned.blocks().size();
        ItemStack tool = player.getMainHandItem();
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        int fortune = EnchantmentHelper.getItemEnchantmentLevel(enchantments.getOrThrow(Enchantments.FORTUNE), tool);
        boolean silk = EnchantmentHelper.getItemEnchantmentLevel(enchantments.getOrThrow(Enchantments.SILK_TOUCH), tool) > 0;
        MutableComponent drops = silk ? Component.translatable("xtoxray.hud.vein_silk", size)
            : Component.translatable("xtoxray.hud.vein_drops", Math.round(size * ore.averageDrops(fortune)), new ItemStack(ore.item).getHoverName());
        if (!silk && ore.fortune && fortune > 0) drops.append(" ").append(Component.translatable("xtoxray.hud.vein_fortune", fortune));
        return new HudContent.Rows(List.of(new HudContent.Row(new ItemStack(ore.item),
            Component.translatable("xtoxray.hud.vein", ore.block.getName(), size + (size >= MAX_VEIN ? "+" : "")).withColor(ore.color() & 0xFFFFFF), showDrops ? drops : null)));
    }

    // ---- World ----

    /** Must be called while gizmos are collected. */
    void draw(LocalPlayer player, ToolSettings settings) {
        if (compassTarget != null && settings.isOn(Tool.ORE_COMPASS, "mark")) {
            for (BlockPos pos : compassTarget.blocks()) glow(pos, compassTarget.ore().color(), 1);
        }
        int tunnelColor = 0xFF000000 | settings.rgb(Tool.TUNNEL_PLANNER, "color");
        int tunnelWidth = settings.get(Tool.TUNNEL_PLANNER, "width");
        for (int i = 0; i < planner.legs().size() && i < planner.targets().size(); i++) {
            List<Vec3> leg = planner.legs().get(i);
            for (int p = 1; p < leg.size(); p++) Gizmos.line(leg.get(p - 1), leg.get(p), tunnelColor, tunnelWidth).setAlwaysOnTop();
            OreMap.Vein vein = planner.targets().get(i);
            if (settings.isOn(Tool.TUNNEL_PLANNER, "mark")) {
                for (BlockPos pos : vein.blocks()) glow(pos, vein.ore().color(), 1);
            }
            if (settings.isOn(Tool.TUNNEL_PLANNER, "names")) label((i + 1) + ". " + vein.ore().block.getName().getString(), vein.center().add(0, 1, 0), player, 0xFFFFFFFF);
        }
        if (scanned != null && settings.isOn(Tool.VEIN_SCANNER, "mark")) {
            for (BlockPos pos : scanned.blocks()) glow(pos, scanned.ore().color(), 0.8f);
        }
        if (!settings.isOn(Tool.MISSED_ORES, "mark")) return;
        int view = settings.get(Tool.MISSED_ORES, "view");
        missed.entrySet().stream()
            .filter(e -> e.getKey().distSqr(player.blockPosition()) < view * view)
            .sorted(Comparator.comparingDouble(e -> e.getKey().distSqr(player.blockPosition())))
            .limit(100).forEach(e -> {
                glow(e.getKey(), e.getValue().color(), 0.9f);
                Vec3 center = Vec3.atCenterOf(e.getKey());
                Gizmos.billboardText("!", center.add(0, 1.2, 0), TextGizmo.Style.forColorAndCentered(0xFFFF5050).withScale(1.6f)).setAlwaysOnTop();
            });
    }

    private static void glow(BlockPos pos, int color, float alpha) {
        int rgb = color & 0xFFFFFF;
        Gizmos.cuboid(new AABB(pos).deflate(0.02), GizmoStyle.strokeAndFill((int) (255 * alpha) << 24 | rgb, 3, (int) (80 * alpha) << 24 | rgb)).setAlwaysOnTop();
    }

    private static void label(String text, Vec3 pos, LocalPlayer player, int color) {
        float scale = (float) Math.max(0.4, pos.distanceTo(player.getEyePosition()) / 9);
        Gizmos.billboardText(text, pos, TextGizmo.Style.forColorAndCentered(color).withScale(scale)).setAlwaysOnTop();
    }

    List<Vec3> planPoints() {
        return planner.legs().stream().flatMap(List::stream).toList();
    }

    /** For the client gametest. */
    String debugState() {
        return " veins=" + map.veins().size() + " compass=" + (compassTarget == null ? null : compassTarget.ore())
            + " plan=" + planner.targets().size() + " scanned=" + (scanned == null ? 0 : scanned.blocks().size())
            + " missed=" + missed.size() + " streak=" + quest.streak();
    }
}
