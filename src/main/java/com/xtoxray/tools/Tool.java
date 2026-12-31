package com.xtoxray.tools;

import java.util.Arrays;
import java.util.List;

/**
 * The tools of the config screen, in the order of the page. Like Xray, all of them only work in
 * singleplayer and on servers that have X To Xray installed. Has no Minecraft dependencies, so it can be unit tested.
 * Names and descriptions are in the language files ({@code xtoxray.tool.<id>} and {@code xtoxray.tool.<id>.desc}).
 */
public enum Tool {
    ORE_COMPASS("ore_compass", Setting.hud(Setting.ores(Setting.number("range", 8, 40, 32), Setting.choice("target", "best", "best", "nearest"),
        Setting.toggle("mark", false)))),
    TUNNEL_PLANNER("tunnel_planner", Setting.ores(Setting.number("veins", 1, 6, 3), Setting.number("range", 8, 32, 20),
        Setting.number("min_size", 1, 12, 1), Setting.number("width", 1, 10, 5), Setting.color("color", "cyan"),
        Setting.toggle("avoid_water", false), Setting.toggle("mark", true), Setting.toggle("names", true))),
    VEIN_SCANNER("vein_scanner", Setting.hudAt(5000, 2800, Setting.number("reach", 4, 32, 8), Setting.toggle("mark", true), Setting.toggle("drops", true))),
    DEPTH_PROFILE("depth_profile", Setting.hudAt(10000, 4000, Setting.ores(Setting.toggle("numbers", true), Setting.toggle("own_height", true)))),
    MINING_QUESTS("mining_quests", Setting.hud(Setting.number("minutes", 2, 30, 10), Setting.number("amount", 50, 500, 100),
        Setting.toggle("height", true), Setting.toggle("sound", true))),
    MISSED_ORES("missed_ores", Setting.hud(Setting.ores(Setting.number("distance", 1, 5, 3), Setting.number("view", 16, 128, 64),
        Setting.toggle("mark", true), Setting.toggle("sound", false)))),
    ORE_FINDER("ore_finder", Setting.hud(Setting.number("range", 8, 32, 16), Setting.number("max", 1, 200, 200), Setting.toggle("boxes", true),
        Setting.toggle("fill", true), Setting.toggle("line", false), Setting.toggle("position", true))),
    STORAGE_FINDER("storage_finder", Setting.number("chunks", 1, 8, 4), Setting.toggle("chests", true), Setting.toggle("barrels", true),
        Setting.toggle("shulkers", true), Setting.toggle("ender_chests", true), Setting.toggle("spawners", true), Setting.toggle("fill", true)),
    MOB_RADAR("mob_radar", Setting.number("range", 8, 96, 32), Setting.toggle("hostile", true), Setting.toggle("animals", false),
        Setting.toggle("others", false), Setting.color("hostile_color", "red"), Setting.color("animal_color", "green"), Setting.color("other_color", "blue")),
    ITEM_FINDER("item_finder", Setting.number("range", 8, 64, 32), Setting.toggle("names", true), Setting.toggle("count", true),
        Setting.number("max_names", 5, 100, 40), Setting.color("color", "yellow")),
    LAVA_FINDER("lava_finder", Setting.number("range", 4, 16, 8), Setting.toggle("mark", true), Setting.color("color", "orange"),
        Setting.toggle("warning", true), Setting.number("warn_distance", 1, 8, 3), Setting.toggle("sound", true)),
    FULLBRIGHT("fullbright", Setting.toggle("underground", false), Setting.toggle("overworld", true), Setting.toggle("nether", true), Setting.toggle("end", true)),
    DEATH_POINT("death_point", Setting.toggle("beam", true), Setting.toggle("distance", true), Setting.toggle("chat", true),
        Setting.number("reached", 1, 30, 5), Setting.color("color", "red")),
    HEALTH_WARNING("health_warning", Setting.number("hearts", 1, 9, 3), Setting.number("strength", 20, 150, 100), Setting.toggle("red_screen", true),
        Setting.toggle("message", true), Setting.toggle("sound", true)),
    CREEPER_ALERT("creeper_alert", Setting.number("range", 4, 24, 10), Setting.toggle("sound", true), Setting.toggle("only_behind", false), Setting.toggle("mark", false)),
    INFO_HUD("info_hud", Setting.hud(Setting.toggle("position", true), Setting.toggle("other_dimension", false),
        Setting.toggle("direction", true), Setting.toggle("biome", true), Setting.toggle("time", true), Setting.toggle("real_time", false),
        Setting.toggle("light", false), Setting.toggle("chunk", false), Setting.toggle("speed", false), Setting.toggle("fps", true), Setting.color("color", "white"))),
    MOB_HEALTH("mob_health", Setting.hudAt(5000, 1500, Setting.number("range", 4, 32, 16), Setting.toggle("numbers", true), Setting.toggle("distance", false))),
    INVENTORY_HUD("inventory_hud", Setting.hudAt(10000, 8500, Setting.toggle("hotbar", false), Setting.toggle("hide_empty", false))),
    MINING_STATS("mining_stats", Setting.hud(Setting.toggle("all_blocks", false), Setting.number("rows", 1, 15, 6), Setting.toggle("total", true),
        Setting.toggle("per_hour", false)));

    /** A whole number within a range, a switch (0/1 here, true/false in the config file) or a choice (index here, name in the file). */
    public record Setting(String id, boolean isToggle, int min, int max, int defaultValue, List<String> options) {
        public static final String HUD_X = "hud_x";
        public static final String HUD_Y = "hud_y";
        public static final String HUD_SCALE = "hud_scale";
        public static final String HUD_BACKGROUND = "hud_background";
        public static final String HUD_OPACITY = "hud_opacity";
        public static final int HUD_POSITION_MAX = 10000;
        /** The switches for the kinds of ore start with this. */
        public static final String ORE_PREFIX = "ore_";
        private static final List<String> ORES = List.of("coal", "copper", "iron", "gold", "redstone", "lapis", "diamond", "emerald",
            "quartz", "nether_gold", "debris");
        private static final List<String> COLORS = List.of("white", "red", "orange", "yellow", "green", "cyan", "blue", "purple", "pink");
        private static final int[] COLOR_VALUES = {0xFFFFFF, 0xFF4040, 0xFF7010, 0xFFD040, 0x55FF55, 0x40E0FF, 0x5080FF, 0xA050FF, 0xFF70D0};

        /** The settings of a tool with a HUD element. Position -1 = not moved, stacked in the chosen corner. */
        static Setting[] hud(Setting... own) {
            return hudAt(-1, -1, own);
        }

        /** Like {@link #hud}, for an element that has its own place from the start. */
        static Setting[] hudAt(int x, int y, Setting... own) {
            return append(own, number(HUD_SCALE, 50, 300, 100), toggle(HUD_BACKGROUND, true), number(HUD_OPACITY, 10, 100, 50),
                number(HUD_X, -1, HUD_POSITION_MAX, x), number(HUD_Y, -1, HUD_POSITION_MAX, y));
        }

        /** Adds a switch for every kind of ore. */
        static Setting[] ores(Setting... own) {
            return append(own, ORES.stream().map(ore -> toggle(ORE_PREFIX + ore, true)).toArray(Setting[]::new));
        }

        private static Setting[] append(Setting[] own, Setting... more) {
            Setting[] all = Arrays.copyOf(own, own.length + more.length);
            System.arraycopy(more, 0, all, own.length, more.length);
            return all;
        }

        /** The position is changed in the HUD editor, not with a slider. */
        public boolean isPosition() {
            return id.equals(HUD_X) || id.equals(HUD_Y);
        }

        public boolean isHud() {
            return id.startsWith("hud_");
        }

        public boolean isOre() {
            return id.startsWith(ORE_PREFIX);
        }

        public boolean isChoice() {
            return !options.isEmpty();
        }

        static Setting number(String id, int min, int max, int defaultValue) {
            return new Setting(id, false, min, max, defaultValue, List.of());
        }

        static Setting toggle(String id, boolean defaultValue) {
            return new Setting(id, true, 0, 1, defaultValue ? 1 : 0, List.of());
        }

        static Setting choice(String id, String defaultOption, String... options) {
            return new Setting(id, false, 0, options.length - 1, List.of(options).indexOf(defaultOption), List.of(options));
        }

        static Setting color(String id, String defaultColor) {
            return choice(id, defaultColor, COLORS.toArray(String[]::new));
        }

        /** @return the RGB value of an option, or -1 if it is not a color */
        public static int rgb(String option) {
            int index = COLORS.indexOf(option);
            return index < 0 ? -1 : COLOR_VALUES[index];
        }

        public int clamp(int value) {
            return Math.max(min, Math.min(max, value));
        }
    }

    public final String id;
    public final List<Setting> settings;

    Tool(String id, Setting... settings) {
        this.id = id;
        this.settings = List.of(settings);
    }

    public String nameKey() {
        return "xtoxray.tool." + id;
    }

    public String descriptionKey() {
        return nameKey() + ".desc";
    }

    /** The settings of the HUD and the ores are the same for all tools. */
    public String settingKey(Setting setting) {
        return setting.isHud() || setting.isOre() ? "xtoxray.setting." + setting.id() : nameKey() + "." + setting.id();
    }

    /** Whether the tool has an element on the screen that can be moved and scaled. */
    public boolean isHud() {
        return settings.stream().anyMatch(s -> s.id().equals(Setting.HUD_SCALE));
    }

    public Setting setting(String settingId) {
        for (Setting s : settings) {
            if (s.id().equals(settingId)) return s;
        }
        throw new IllegalArgumentException(id + " has no setting " + settingId);
    }
}
