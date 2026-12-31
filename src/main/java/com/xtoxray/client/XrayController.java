package com.xtoxray.client;

import com.xtoxray.ConfigManager;
import com.xtoxray.XrayState;
import com.xtoxray.XtoXray;
import com.xtoxray.client.tools.ToolsController;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;

/** The one place that switches Xray on/off, manages its Night Vision effect and rebuilds chunk meshes. */
public final class XrayController {
    /** Squared speed above which the player counts as moving ("Render While Moving" off). */
    private static final double MOVING_SPEED_SQR = 0.01;

    private static SectionPos lastSection;
    private static boolean rebuildFallbackLogged;
    /** Whether the Fullbright tool was on in the last tick; its Night Vision is removed once when it goes off. */
    private static boolean fullbright;

    private XrayController() {
    }

    public static void toggle(Minecraft client) {
        if (XrayState.getInstance().isActive()) {
            disable(client, true);
        } else {
            enable(client);
        }
    }

    public static void enable(Minecraft client) {
        if (client.player != null && !ServerRule.isAllowed()) return;
        XrayState state = XrayState.getInstance();
        state.setActive(true);
        if (client.player != null) {
            lastSection = SectionPos.of(client.player.blockPosition());
            state.setPlayerSection(lastSection);
        }
        updateNightVision(client);
        rebuildAllSections(client);
        ConfigManager.save();
        actionBar(client, Component.translatable("xtoxray.toggle.on").withStyle(ChatFormatting.GREEN));
    }

    /** Switches Xray off. {@code notify} shows the action bar message (also used for the automatic switch-off). */
    public static void disable(Minecraft client, boolean notify) {
        XrayState state = XrayState.getInstance();
        if (!state.isActive()) return;
        state.setActive(false);
        updateNightVision(client);
        rebuildAllSections(client);
        ConfigManager.save();
        if (notify) actionBar(client, Component.translatable("xtoxray.toggle.off").withStyle(ChatFormatting.GRAY));
    }

    /**
     * Applies changed settings (config screen closed) while Xray is on.
     *
     * @param previousRenderDistance the Render Distance before the change; when it shrank, the sections between
     *                               the old and the new range still hide blocks and must be rebuilt too
     */
    public static void onSettingsChanged(Minecraft client, int previousRenderDistance) {
        XrayState state = XrayState.getInstance();
        if (!state.isActive()) return;
        updateNightVision(client);
        rebuildXrayArea(client, Math.max(previousRenderDistance, state.getRenderDistance()));
    }

    /** Called every client tick while a world is loaded. */
    public static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        XrayState state = XrayState.getInstance();
        if (player == null || client.level == null) {
            state.setPlayerSection(null);
            lastSection = null;
            fullbright = false;
            return;
        }
        SectionPos current = SectionPos.of(player.blockPosition());
        state.setPlayerSection(current);
        boolean wasFullbright = fullbright;
        fullbright = ToolsController.isFullbright(player);
        if (!state.isActive()) {
            lastSection = current;
            if (fullbright || wasFullbright) updateNightVision(client);
            return;
        }

        boolean wasEnabled = state.isRenderingEnabled();
        boolean enabled = state.isRenderWhileMoving()
            || player.getDeltaMovement().lengthSqr() <= MOVING_SPEED_SQR;
        if (enabled != wasEnabled) {
            // "Render While Moving" off: show the normal world while moving, Xray again when standing still.
            state.setRenderingEnabled(enabled);
            rebuildAllSections(client);
        } else if (enabled && lastSection != null && !current.equals(lastSection)) {
            rebuildRangeBorder(client, lastSection, current);
        }
        lastSection = current;

        // Respawn, dimension change, milk or a server packet remove the effect; put it back.
        updateNightVision(client);
    }

    private static boolean wantsNightVision(LocalPlayer player) {
        XrayState state = XrayState.getInstance();
        return ToolsController.isFullbright(player)
            || state.isActive() && state.isNightVision() && state.isRenderingEnabled();
    }

    /** Adds or removes the mod's own Night Vision so it matches the current state. Never touches potion effects. */
    private static void updateNightVision(Minecraft client) {
        LocalPlayer player = client.player;
        if (player == null) return;
        MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
        if (wantsNightVision(player)) {
            if (current == null) {
                player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, false, false, false));
            }
        } else if (current != null && isOwnEffect(current)) {
            player.removeEffect(MobEffects.NIGHT_VISION);
        }
    }

    /** The mod's effect is infinite and fully hidden; potions and beacons are visible and time-limited. */
    private static boolean isOwnEffect(MobEffectInstance effect) {
        return effect.isInfiniteDuration() && effect.getAmplifier() == 0
            && !effect.isAmbient() && !effect.isVisible() && !effect.showIcon();
    }

    /** Rebuilds the sections Xray can affect with the current Render Distance (toggle, start/stop moving). */
    private static void rebuildAllSections(Minecraft client) {
        rebuildXrayArea(client, XrayState.getInstance().getRenderDistance());
    }

    /**
     * Marks the loaded sections within {@code range} sections of the player dirty, once each.
     * The filter only changes blocks inside the Xray range, so sections outside it never need a rebuild;
     * with a small Render Distance this is far less work than rebuilding the whole view.
     * One section of margin covers a player that crossed a section border since the last tick.
     */
    private static void rebuildXrayArea(Minecraft client, int range) {
        ClientLevel level = client.level;
        if (!VersionCompat.canRebuildSections(client) || level == null || client.player == null) return;
        try {
            SectionPos center = SectionPos.of(client.player.blockPosition());
            int r = range + 1;
            int horizontal = Math.min(r, client.options.getEffectiveRenderDistance());
            int minY = Math.max(level.getMinSectionY(), center.y() - r);
            int maxY = Math.min(level.getMaxSectionY(), center.y() + r);
            for (int sx = center.x() - horizontal; sx <= center.x() + horizontal; sx++) {
                for (int sz = center.z() - horizontal; sz <= center.z() + horizontal; sz++) {
                    for (int sy = minY; sy <= maxY; sy++) {
                        // The whole box is marked, so the "...WithNeighbors" variant would only repeat work.
                        VersionCompat.setSectionDirty(client, sx, sy, sz);
                    }
                }
            }
        } catch (Exception e) {
            if (!rebuildFallbackLogged) {
                rebuildFallbackLogged = true;
                XtoXray.LOGGER.error("Marking sections dirty failed, reloading all chunks instead", e);
            }
            VersionCompat.rebuildAllChunks(client);
        }
    }

    /**
     * After the player entered a new section, rebuilds only the sections that crossed the Xray range border, and
     * their neighbors: the blocks next to a hidden section have to show the sides that were covered before.
     * Does nothing when the Xray range covers everything that is loaded (the default).
     */
    private static void rebuildRangeBorder(Minecraft client, SectionPos from, SectionPos to) {
        ClientLevel level = client.level;
        if (!VersionCompat.canRebuildSections(client) || level == null) return;
        XrayState state = XrayState.getInstance();
        int radius = client.options.getEffectiveRenderDistance();
        int minY = level.getMinSectionY();
        int maxY = level.getMaxSectionY();
        int r = state.getRenderDistance();
        boolean coversHorizontally = r >= radius + 1;
        boolean coversVertically = to.y() - r <= minY && to.y() + r >= maxY && from.y() - r <= minY && from.y() + r >= maxY;
        if (coversHorizontally && coversVertically) return;

        // Only sections in or next to the old or the new Xray box can change; scan their bounding box within the view.
        int reach = r + 1;
        int x0 = Math.max(to.x() - radius, Math.min(from.x(), to.x()) - reach);
        int x1 = Math.min(to.x() + radius, Math.max(from.x(), to.x()) + reach);
        int z0 = Math.max(to.z() - radius, Math.min(from.z(), to.z()) - reach);
        int z1 = Math.min(to.z() + radius, Math.max(from.z(), to.z()) + reach);
        int y0 = Math.max(minY, Math.min(from.y(), to.y()) - reach);
        int y1 = Math.min(maxY, Math.max(from.y(), to.y()) + reach);
        long fromLong = from.asLong();
        long toLong = to.asLong();
        for (int sx = x0; sx <= x1; sx++) {
            for (int sz = z0; sz <= z1; sz++) {
                for (int sy = y0; sy <= y1; sy++) {
                    if (crossedBorder(state, sx, sy, sz, fromLong, toLong)) {
                        VersionCompat.setSectionDirty(client, sx, sy, sz);
                    }
                }
            }
        }
    }

    /** Whether this section or one that touches it entered or left the Xray range. */
    private static boolean crossedBorder(XrayState state, int sx, int sy, int sz, long from, long to) {
        if (state.isInRange(sx, sy, sz, from) != state.isInRange(sx, sy, sz, to)) return true;
        for (Direction side : Direction.values()) {
            int x = sx + side.getStepX();
            int y = sy + side.getStepY();
            int z = sz + side.getStepZ();
            if (state.isInRange(x, y, z, from) != state.isInRange(x, y, z, to)) return true;
        }
        return false;
    }

    private static void actionBar(Minecraft client, Component message) {
        if (client.player != null) {
            VersionCompat.setOverlayMessage(client, message);
        }
    }
}
