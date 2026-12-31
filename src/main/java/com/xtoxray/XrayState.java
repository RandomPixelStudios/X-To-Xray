package com.xtoxray;

import com.xtoxray.tools.ToolSettings;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Xray settings and runtime state.
 *
 * <p>The chunk meshing threads (vanilla and Sodium) read this class through {@link #filter}. Everything they read
 * is either volatile or an immutable snapshot that is replaced as a whole (copy-on-write), so a mesh is never built
 * from a half-updated whitelist.
 */
public class XrayState {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final Set<Block> DEFAULT_WHITELIST = Set.of(
        Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE,
        Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE,
        Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE,
        Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE,
        Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE,
        Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE,
        Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE,
        Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE,
        Blocks.NETHER_GOLD_ORE, Blocks.NETHER_QUARTZ_ORE, Blocks.ANCIENT_DEBRIS,
        Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.SPAWNER,
        Blocks.WATER, Blocks.LAVA
    );

    private static final XrayState INSTANCE = new XrayState();
    private volatile boolean active;
    private volatile int renderDistance = ConfigData.DEFAULT_RENDER_DISTANCE;
    private volatile boolean renderWhileMoving = ConfigData.DEFAULT_RENDER_WHILE_MOVING;
    private volatile boolean nightVision = ConfigData.DEFAULT_NIGHT_VISION;
    private volatile boolean renderingEnabled = true;
    private volatile boolean showPromotions = ConfigData.DEFAULT_SHOW_PROMOTIONS;
    /** Immutable; replaced as a whole on every change. */
    private volatile Set<Block> whitelist = DEFAULT_WHITELIST;
    /** Whitelist IDs from the config whose block is not registered; kept so saving does not drop them. */
    private volatile List<String> unresolvedWhitelist = List.of();
    private volatile String activeProfile = ConfigData.DEFAULT_PROFILE;
    /** Inactive profiles as raw block IDs, in display order. Immutable; replaced as a whole. */
    private volatile Map<String, List<String>> otherProfiles = Map.of();
    /** Settings of the "More Tools" tab; client thread only. */
    private ToolSettings tools = new ToolSettings();
    /** Section of the player, written once per client tick, so the meshing threads never touch the player. */
    private volatile long playerSection;
    private volatile boolean playerSectionKnown;

    private XrayState() {
    }

    public static XrayState getInstance() {
        return INSTANCE;
    }

    public static Set<Block> getDefaultWhitelist() {
        return DEFAULT_WHITELIST;
    }

    /** YouTube hints in chat (GitHub issue #2). */
    public boolean isShowPromotions() {
        return showPromotions;
    }

    public void setShowPromotions(boolean showPromotions) {
        this.showPromotions = showPromotions;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
        if (!active) {
            renderingEnabled = true;
        }
    }

    public int getRenderDistance() {
        return renderDistance;
    }

    public void setRenderDistance(int renderDistance) {
        this.renderDistance = ConfigData.clampRenderDistance(renderDistance);
    }

    public boolean isRenderWhileMoving() {
        return renderWhileMoving;
    }

    public void setRenderWhileMoving(boolean renderWhileMoving) {
        this.renderWhileMoving = renderWhileMoving;
        if (renderWhileMoving) {
            this.renderingEnabled = true;
        }
    }

    public boolean isNightVision() {
        return nightVision;
    }

    public void setNightVision(boolean nightVision) {
        this.nightVision = nightVision;
    }

    public boolean isRenderingEnabled() {
        return renderingEnabled;
    }

    public void setRenderingEnabled(boolean renderingEnabled) {
        this.renderingEnabled = renderingEnabled;
    }

    /** Returns an immutable snapshot. */
    public Set<Block> getWhitelist() {
        return whitelist;
    }

    public void setWhitelist(Collection<Block> blocks) {
        this.whitelist = Set.copyOf(blocks);
    }

    public List<String> getUnresolvedWhitelist() {
        return unresolvedWhitelist;
    }

    public void setUnresolvedWhitelist(Collection<String> ids) {
        this.unresolvedWhitelist = List.copyOf(ids);
    }

    public String getActiveProfile() {
        return activeProfile;
    }

    public void setActiveProfile(String name) {
        this.activeProfile = name;
    }

    /** Returns an unmodifiable map of the inactive profiles, in display order. */
    public Map<String, List<String>> getOtherProfiles() {
        return otherProfiles;
    }

    public void setOtherProfiles(Map<String, List<String>> profiles) {
        Map<String, List<String>> copy = new LinkedHashMap<>();
        profiles.forEach((name, ids) -> copy.put(name, List.copyOf(ids)));
        this.otherProfiles = java.util.Collections.unmodifiableMap(copy);
    }

    public ToolSettings getTools() {
        return tools;
    }

    public void setTools(ToolSettings tools) {
        this.tools = tools;
    }

    public void setPlayerSection(SectionPos pos) {
        if (pos == null) {
            playerSectionKnown = false;
        } else {
            playerSection = pos.asLong();
            playerSectionKnown = true;
        }
    }

    /** True when the section is inside the Xray range around the player (Chebyshev distance in sections). */
    public boolean isInRange(int sectionX, int sectionY, int sectionZ, long centerSection) {
        int r = renderDistance;
        return Math.abs(sectionX - SectionPos.x(centerSection)) <= r
            && Math.abs(sectionY - SectionPos.y(centerSection)) <= r
            && Math.abs(sectionZ - SectionPos.z(centerSection)) <= r;
    }

    /**
     * The one Xray filter, used by the vanilla and the Sodium mixin. Called from the chunk meshing threads.
     * Returns air for blocks that Xray hides, otherwise the given state.
     */
    public BlockState filter(BlockState state, int x, int y, int z) {
        if (!active || !renderingEnabled || state == null || state.isAir()) return state;
        if (!playerSectionKnown) return state;
        if (!isInRange(SectionPos.blockToSectionCoord(x), SectionPos.blockToSectionCoord(y), SectionPos.blockToSectionCoord(z), playerSection)) {
            return state;
        }
        return whitelist.contains(state.getBlock()) ? state : AIR;
    }
}
