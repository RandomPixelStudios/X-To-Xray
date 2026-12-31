package com.xtoxray.client.tools;

import com.xtoxray.XrayState;
import com.xtoxray.XtoXray;
import com.xtoxray.client.ServerRule;
import com.xtoxray.client.VersionCompat;
import com.xtoxray.client.gui.HudEditorScreen;
import com.xtoxray.tools.Tool;
import com.xtoxray.tools.ToolSettings;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Runs the tools. The HUD is built once per tick and only drawn per frame. */
public final class ToolsController {
    private static Map<Tool, HudContent> hudContent = Map.of();
    private static final OreFinder ORE_FINDER = new OreFinder();
    private static final OreTools ORE_TOOLS = new OreTools();
    private static final WorldMarkers MARKERS = new WorldMarkers();
    private static final Map<Block, Integer> MINED = new HashMap<>();
    private static int minedTotal;
    /** When the first block was mined, for the blocks per hour. */
    private static long minedSince;
    private static boolean creeperNear;
    private static Entity markedCreeper;
    private static boolean lavaNear;
    private static int alertTicks;
    private static boolean lowHealth;
    private static boolean wasDead;
    private static BlockPos deathPos;
    private static ResourceKey<Level> deathDimension;

    private ToolsController() {
    }

    public static void register() {
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(XtoXray.MOD_ID, "tools"), VersionCompat.hudElement(ToolsController::drawHud));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(ToolsController::reset));
        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> {
            if (!ServerRule.isAllowed()) return;
            if (minedTotal++ == 0) minedSince = System.nanoTime();
            if (isActive(Tool.MINING_QUESTS)) {
                Component done = ORE_TOOLS.quest.onMined(state.getBlock(), pos.getY());
                if (done != null) {
                    warn(Minecraft.getInstance(), done, false);
                    if (settings().isOn(Tool.MINING_QUESTS, "sound")) player.playSound(SoundEvents.PLAYER_LEVELUP, 0.7f, 1.3f);
                }
            }
            MINED.merge(state.getBlock(), 1, Integer::sum);
        });
    }

    private static void reset() {
        hudContent = Map.of();
        ORE_FINDER.reset();
        MARKERS.reset();
        MINED.clear();
        minedTotal = 0;
        ORE_TOOLS.reset();
        creeperNear = false;
        markedCreeper = null;
        lavaNear = false;
        lowHealth = false;
        wasDead = false;
        deathPos = null;
        deathDimension = null;
    }

    private static ToolSettings settings() {
        return XrayState.getInstance().getTools();
    }

    /** Switched on, and allowed on this server. */
    public static boolean isActive(Tool tool) {
        return settings().isEnabled(tool) && ServerRule.isAllowed();
    }

    /** Whether Fullbright lights up the place where the player is. */
    public static boolean isFullbright(LocalPlayer player) {
        if (!isActive(Tool.FULLBRIGHT)) return false;
        ResourceKey<Level> dimension = player.level().dimension();
        String id = dimension == Level.NETHER ? "nether" : dimension == Level.END ? "end" : "overworld";
        if (!settings().isOn(Tool.FULLBRIGHT, id)) return false;
        return !settings().isOn(Tool.FULLBRIGHT, "underground") || !player.level().dimensionType().hasSkyLight()
            || player.level().getBrightness(LightLayer.SKY, BlockPos.containing(player.getEyePosition())) == 0;
    }

    // ---- Mob Radar ----

    /** Whether the Mob Radar or the Item Finder outlines this entity (asked by the renderer for every visible entity). */
    public static boolean isOnRadar(Entity entity) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (entity instanceof ItemEntity) {
            int range = settings().get(Tool.ITEM_FINDER, "range");
            return player != null && isActive(Tool.ITEM_FINDER) && entity.distanceToSqr(player) <= (double) range * range;
        }
        if (player == null || !isActive(Tool.MOB_RADAR) || entity.isInvisible()) return false;
        boolean wanted = entity instanceof Enemy ? settings().isOn(Tool.MOB_RADAR, "hostile")
            : entity instanceof Animal ? settings().isOn(Tool.MOB_RADAR, "animals")
            : entity instanceof LivingEntity && !(entity instanceof Player) && settings().isOn(Tool.MOB_RADAR, "others");
        int range = settings().get(Tool.MOB_RADAR, "range");
        return wanted && entity.distanceToSqr(player) <= (double) range * range;
    }

    public static int radarColor(Entity entity) {
        if (entity instanceof ItemEntity) return settings().rgb(Tool.ITEM_FINDER, "color");
        return settings().rgb(Tool.MOB_RADAR, entity instanceof Enemy ? "hostile_color" : entity instanceof Animal ? "animal_color" : "other_color");
    }

    static boolean showItemNames() {
        return isActive(Tool.ITEM_FINDER) && settings().isOn(Tool.ITEM_FINDER, "names");
    }

    // ---- Tick ----

    public static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        if (player == null || level == null) {
            hudContent = Map.of();
            return;
        }
        if (!client.isPaused()) {
            tickDeathPoint(player, level);
            tickHealthWarning(client, player);
            if (isActive(Tool.ORE_FINDER)) ORE_FINDER.tick(level, player, settings().get(Tool.ORE_FINDER, "range"), settings().get(Tool.ORE_FINDER, "max"));
            else ORE_FINDER.reset();
            MARKERS.scan(level, player, settings());
            ORE_TOOLS.tick(level, player, settings());
            if (isActive(Tool.MINING_QUESTS)) {
                Component failed = ORE_TOOLS.quest.tick(level, settings().get(Tool.MINING_QUESTS, "minutes"),
                    settings().get(Tool.MINING_QUESTS, "amount"), settings().isOn(Tool.MINING_QUESTS, "height"));
                if (failed != null) warn(client, failed, settings().isOn(Tool.MINING_QUESTS, "sound"));
            } else {
                ORE_TOOLS.quest.reset();
            }
            tickLavaWarning(client);
            tickCreeperAlert(client, player, level);
            hudContent = buildHud(client, player, level);
        }
        boolean deathVisible = isActive(Tool.DEATH_POINT) && deathPos != null && level.dimension().equals(deathDimension)
            && !player.isDeadOrDying() && !player.isReducedDebugInfo();
        MARKERS.draw(client, settings(), markedCreeper, ORE_FINDER.result(), deathVisible ? deathPos : null,
            () -> ORE_TOOLS.draw(player, settings()));
    }

    private static void tickDeathPoint(LocalPlayer player, ClientLevel level) {
        boolean dead = player.isDeadOrDying();
        if (dead && !wasDead && isActive(Tool.DEATH_POINT) && !player.isReducedDebugInfo()) {
            deathPos = player.blockPosition();
            deathDimension = level.dimension();
            if (settings().isOn(Tool.DEATH_POINT, "chat")) player.sendSystemMessage(Component.translatable("xtoxray.tool.death_point.message",
                position(deathPos), deathDimension.identifier().toString()).withStyle(ChatFormatting.YELLOW));
        }
        wasDead = dead;
        if (!dead && deathPos != null && level.dimension().equals(deathDimension)
            && Math.sqrt(player.blockPosition().distSqr(deathPos)) <= settings().get(Tool.DEATH_POINT, "reached")) {
            deathPos = null;
        }
    }

    private static void tickHealthWarning(Minecraft client, LocalPlayer player) {
        boolean low = isActive(Tool.HEALTH_WARNING) && !player.isDeadOrDying() && !player.isCreative() && !player.isSpectator()
            && player.getHealth() <= settings().get(Tool.HEALTH_WARNING, "hearts") * 2;
        if (low && !lowHealth) {
            Component message = settings().isOn(Tool.HEALTH_WARNING, "message") ? Component.translatable("xtoxray.tool.health_warning.message",
                String.format(Locale.ROOT, "%.1f", player.getHealth() / 2)).withStyle(ChatFormatting.RED) : null;
            warn(client, message, settings().isOn(Tool.HEALTH_WARNING, "sound"));
        }
        lowHealth = low;
    }

    private static void tickLavaWarning(Minecraft client) {
        boolean near = settings().isOn(Tool.LAVA_FINDER, "warning") && MARKERS.lavaDistance() <= settings().get(Tool.LAVA_FINDER, "warn_distance");
        if (near && !lavaNear) warn(client, Component.translatable("xtoxray.tool.lava_finder.message").withStyle(ChatFormatting.GOLD),
            settings().isOn(Tool.LAVA_FINDER, "sound"));
        lavaNear = near;
    }

    /** Shows where the nearest creeper is for as long as it is close; the sound only comes once. */
    private static void tickCreeperAlert(Minecraft client, LocalPlayer player, ClientLevel level) {
        Entity nearest = null;
        if (isActive(Tool.CREEPER_ALERT) && !player.isCreative() && !player.isSpectator() && !player.isDeadOrDying()) {
            double best = Math.pow(settings().get(Tool.CREEPER_ALERT, "range"), 2);
            for (Entity entity : level.entitiesForRendering()) {
                if (!(entity instanceof Creeper) || !entity.isAlive() || entity.distanceToSqr(player) > best) continue;
                if (settings().isOn(Tool.CREEPER_ALERT, "only_behind") && !side(player, entity).equals("behind")) continue;
                nearest = entity;
                best = entity.distanceToSqr(player);
            }
        }
        if (nearest != null && (!creeperNear || ++alertTicks % 5 == 0)) {
            warn(client, Component.translatable("xtoxray.tool.creeper_alert." + side(player, nearest), Math.round(nearest.distanceTo(player)))
                .withStyle(ChatFormatting.GREEN), !creeperNear && settings().isOn(Tool.CREEPER_ALERT, "sound"));
        }
        creeperNear = nearest != null;
        markedCreeper = settings().isOn(Tool.CREEPER_ALERT, "mark") ? nearest : null;
    }

    /** On which side of the player something is, seen in the direction the player looks. */
    private static String side(LocalPlayer player, Entity entity) {
        double angle = Math.toDegrees(Math.atan2(player.getX() - entity.getX(), entity.getZ() - player.getZ())) - player.getYRot();
        String[] sides = {"ahead", "right", "behind", "left"};
        return sides[Math.floorMod(Math.round((float) angle / 90), 4)];
    }

    private static void warn(Minecraft client, Component message, boolean sound) {
        if (message != null) VersionCompat.setOverlayMessage(client, message);
        if (sound && client.player != null) client.player.playSound(VersionCompat.sound("block.note_block.pling"), 1, 0.7f);
    }

    // ---- HUD ----

    /**
     * What the HUD editor shows: the current content, or just the name for elements that have nothing to show
     * right now (no world, just switched on, no death yet).
     */
    public static Map<Tool, HudContent> previewContent(ToolSettings settings, Tool extra) {
        Map<Tool, HudContent> preview = new EnumMap<>(Tool.class);
        for (Tool tool : Tool.values()) {
            if (!tool.isHud() || !settings.isEnabled(tool) && tool != extra) continue;
            HudContent content = hudContent.get(tool);
            preview.put(tool, content != null ? content : HudContent.text(List.of(Component.translatable(tool.nameKey()))));
        }
        return preview;
    }

    private static String position(BlockPos pos) {
        return pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    private static Map<Tool, HudContent> buildHud(Minecraft client, LocalPlayer player, ClientLevel level) {
        Map<Tool, HudContent> content = new EnumMap<>(Tool.class);
        ToolSettings settings = settings();
        // Servers and maps can hide coordinates (gamerule reducedDebugInfo); respect that like F3 does.
        boolean showPositions = !player.isReducedDebugInfo();
        ORE_TOOLS.addHud(content, player, level, settings);
        if (isActive(Tool.ORE_FINDER)) {
            content.put(Tool.ORE_FINDER, HudContent.text(List.of(oreLine(player, showPositions && settings.isOn(Tool.ORE_FINDER, "position")))));
        }
        if (isActive(Tool.INFO_HUD)) {
            List<Component> lines = infoLines(client, player, level, settings, showPositions);
            if (!lines.isEmpty()) content.put(Tool.INFO_HUD, new HudContent.Text(lines, 0xFF000000 | settings.rgb(Tool.INFO_HUD, "color")));
        }
        LivingEntity target = isActive(Tool.MOB_HEALTH) ? targetMob(player, settings.get(Tool.MOB_HEALTH, "range")) : null;
        if (target != null) {
            content.put(Tool.MOB_HEALTH, new HudContent.Health(settings.isOn(Tool.MOB_HEALTH, "distance")
                ? target.getDisplayName().copy().append(" (" + Math.round(target.distanceTo(player)) + " m)") : target.getDisplayName(),
                target.getHealth(), target.getMaxHealth(), settings.isOn(Tool.MOB_HEALTH, "numbers")));
        }
        if (isActive(Tool.INVENTORY_HUD)) {
            List<ItemStack> all = player.getInventory().getNonEquipmentItems();
            List<ItemStack> items = new ArrayList<>(all.subList(9, 36));
            if (settings.isOn(Tool.INVENTORY_HUD, "hotbar")) items.addAll(all.subList(0, 9));
            if (!settings.isOn(Tool.INVENTORY_HUD, "hide_empty") || !items.stream().allMatch(ItemStack::isEmpty)) {
                content.put(Tool.INVENTORY_HUD, new HudContent.Slots(items));
            }
        }
        if (isActive(Tool.MINING_STATS)) {
            List<HudContent.Row> rows = statsRows(settings);
            if (!rows.isEmpty()) content.put(Tool.MINING_STATS, new HudContent.Rows(rows));
        }
        return content;
    }

    /** The mob the player looks at, not hidden by blocks. Players are left out. */
    private static LivingEntity targetMob(LocalPlayer player, int range) {
        HitResult hit = ProjectileUtil.getHitResultOnViewVector(player,
            e -> e instanceof LivingEntity && !(e instanceof Player) && e.isAlive() && !e.isInvisible(), range);
        return hit instanceof EntityHitResult entity && entity.getEntity() instanceof LivingEntity living ? living : null;
    }

    private static Component oreLine(LocalPlayer player, boolean showPositions) {
        List<OreFinder.Match> ores = ORE_FINDER.result();
        if (ores.isEmpty()) return Component.translatable("xtoxray.hud.ore_none").withStyle(ChatFormatting.GRAY);
        OreFinder.Match nearest = ores.getFirst();
        int distance = (int) Math.round(Math.sqrt(nearest.pos().distSqr(player.blockPosition())));
        Component name = nearest.block().getName();
        return (showPositions
            ? Component.translatable("xtoxray.hud.ore", name, distance, position(nearest.pos()))
            : Component.translatable("xtoxray.hud.ore_distance", name, distance)).withStyle(ChatFormatting.AQUA);
    }

    private static List<HudContent.Row> statsRows(ToolSettings settings) {
        List<HudContent.Row> rows = new ArrayList<>();
        // In the first minute the number would be far too high.
        double hours = Math.max(1 / 60.0, (System.nanoTime() - minedSince) / 3.6e12);
        Component perHour = !settings.isOn(Tool.MINING_STATS, "per_hour") ? null
            : Component.translatable("xtoxray.hud.mined_per_hour", minedTotal == 0 ? 0 : Math.round(minedTotal / hours));
        if (settings.isOn(Tool.MINING_STATS, "total")) {
            rows.add(new HudContent.Row(new ItemStack(Items.IRON_PICKAXE), Component.translatable("xtoxray.hud.mined", minedTotal), perHour));
        } else if (perHour != null) {
            rows.add(new HudContent.Row(new ItemStack(Items.IRON_PICKAXE), perHour, null));
        }
        boolean all = settings.isOn(Tool.MINING_STATS, "all_blocks");
        MINED.entrySet().stream()
            .filter(e -> all || XrayState.getInstance().getWhitelist().contains(e.getKey()))
            .filter(e -> e.getKey().asItem() != Items.AIR)
            .sorted(Map.Entry.<Block, Integer>comparingByValue().reversed())
            .limit(settings.get(Tool.MINING_STATS, "rows"))
            .forEach(e -> rows.add(new HudContent.Row(new ItemStack(e.getKey()), Component.literal("x" + e.getValue()), null)));
        return rows;
    }

    private static List<Component> infoLines(Minecraft client, LocalPlayer player, ClientLevel level, ToolSettings settings, boolean showPositions) {
        List<Component> lines = new ArrayList<>();
        BlockPos pos = player.blockPosition();
        if (settings.isOn(Tool.INFO_HUD, "position") && showPositions) {
            lines.add(Component.translatable("xtoxray.hud.position", position(pos)));
        }
        if (settings.isOn(Tool.INFO_HUD, "other_dimension") && showPositions) {
            if (level.dimension() == Level.OVERWORLD) {
                lines.add(Component.translatable("xtoxray.hud.nether",
                    Math.floorDiv(pos.getX(), 8) + " " + Math.floorDiv(pos.getZ(), 8)).withStyle(ChatFormatting.RED));
            } else if (level.dimension() == Level.NETHER) {
                lines.add(Component.translatable("xtoxray.hud.overworld",
                    pos.getX() * 8 + " " + pos.getZ() * 8).withStyle(ChatFormatting.GREEN));
            }
        }
        if (settings.isOn(Tool.INFO_HUD, "direction")) {
            lines.add(Component.translatable("xtoxray.hud.direction." + Direction.fromYRot(player.getYRot()).getName()));
        }
        if (settings.isOn(Tool.INFO_HUD, "biome")) {
            level.getBiome(pos).unwrapKey().ifPresent(key -> lines.add(Component.translatable("xtoxray.hud.biome",
                Component.translatable(key.identifier().toLanguageKey("biome")))));
        }
        if (settings.isOn(Tool.INFO_HUD, "time")) {
            long time = level.getOverworldClockTime();
            lines.add(Component.translatable("xtoxray.hud.day_time", Math.floorDiv(time, 24000L) + 1, clockText(time)));
        }
        if (settings.isOn(Tool.INFO_HUD, "real_time")) {
            lines.add(Component.translatable("xtoxray.hud.real_time", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))));
        }
        if (settings.isOn(Tool.INFO_HUD, "light")) {
            lines.add(Component.translatable("xtoxray.hud.light", level.getBrightness(LightLayer.BLOCK, pos), level.getBrightness(LightLayer.SKY, pos)));
        }
        if (settings.isOn(Tool.INFO_HUD, "chunk") && showPositions) {
            lines.add(Component.translatable("xtoxray.hud.chunk", (pos.getX() & 15) + " " + (pos.getZ() & 15)));
        }
        if (settings.isOn(Tool.INFO_HUD, "speed")) {
            double perSecond = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo) * 20;
            lines.add(Component.translatable("xtoxray.hud.speed", String.format(Locale.ROOT, "%.1f", perSecond)));
        }
        if (settings.isOn(Tool.INFO_HUD, "fps")) {
            MutableComponent line = Component.translatable("xtoxray.hud.fps", client.getFps());
            PlayerInfo info = player.connection.getPlayerInfo(player.getUUID());
            if (info != null && !client.hasSingleplayerServer()) {
                line.append(" | ").append(Component.translatable("xtoxray.hud.ping", info.getLatency()));
            }
            lines.add(line);
        }
        return lines;
    }

    /** Minecraft's day starts at 6:00; 1000 ticks are one hour. */
    private static String clockText(long time) {
        int ticks = (int) Math.floorMod(time + 6000, 24000L);
        return String.format(Locale.ROOT, "%02d:%02d", ticks / 1000, ticks % 1000 * 60 / 1000);
    }

    private static void drawHud(GuiGraphicsExtractor gge) {
        Minecraft client = Minecraft.getInstance();
        if (VersionCompat.isHudHidden(client)) return;
        if (lowHealth && settings().isOn(Tool.HEALTH_WARNING, "red_screen")) drawRedEdges(gge);
        // The HUD editor draws the elements itself, at their new position.
        if (hudContent.isEmpty() || VersionCompat.isDebugScreenShown(client)
            || VersionCompat.screen(client) instanceof HudEditorScreen) return;
        for (HudLayout.Element element : HudLayout.compute(settings(), hudContent, client.font, gge.guiWidth(), gge.guiHeight())) {
            HudLayout.draw(gge, client.font, element);
        }
    }

    /** Pulsing red edges while the health is low. */
    private static void drawRedEdges(GuiGraphicsExtractor gge) {
        double pulse = 0.5 + 0.5 * Math.sin(System.nanoTime() / 1e9 * 5);
        int color = (int) ((60 + 90 * pulse) * settings().get(Tool.HEALTH_WARNING, "strength") / 100) << 24 | 0xFF0000;
        int w = gge.guiWidth();
        int h = gge.guiHeight();
        int size = h / 5;
        gge.fillGradient(0, 0, w, size, color, 0x00FF0000);
        gge.fillGradient(0, h - size, w, h, 0x00FF0000, color);
        // There is no horizontal gradient, so the sides are drawn in strips.
        int strips = 16;
        for (int i = 0; i < strips; i++) {
            int alpha = (color >>> 24) * (strips - i) / strips;
            int x0 = size * i / strips;
            int x1 = size * (i + 1) / strips;
            gge.fill(x0, 0, x1, h, alpha << 24 | 0xFF0000);
            gge.fill(w - x1, 0, w - x0, h, alpha << 24 | 0xFF0000);
        }
    }

    /** For the client gametest: starts the quest for this kind of ore ("IRON", ...). */
    public static void debugQuest(String ore) {
        ORE_TOOLS.quest.start(Ore.valueOf(ore), 10);
    }

    /** For the client gametest: all points of the planned tunnel. */
    public static List<Vec3> debugPlan() {
        return ORE_TOOLS.planPoints();
    }

    /** For the client gametest. */
    public static String debugState() {
        return "ores=" + ORE_FINDER.result().size() + " storage=" + MARKERS.storageCount()
            + " lava=" + MARKERS.lavaCount() + " creeper=" + creeperNear + " mined=" + minedTotal + " death=" + (deathPos != null) + " lowHealth=" + lowHealth + ORE_TOOLS.debugState() + " hud=" + hudContent.keySet();
    }
}
