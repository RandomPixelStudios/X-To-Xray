package com.xtoxray;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParseException;
import com.xtoxray.tools.Tool;
import com.xtoxray.tools.ToolSettings;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConfigDataTest {
    @Test
    void toolsRoundTrip() {
        ConfigData data = new ConfigData();
        data.tools.setEnabled(Tool.ITEM_FINDER, true);
        data.tools.set(Tool.ITEM_FINDER, "range", 15);
        data.tools.set(Tool.INFO_HUD, "biome", 0);
        data.tools.set(Tool.INVENTORY_HUD, Tool.Setting.HUD_X, 10000);
        data.tools.set(Tool.INVENTORY_HUD, Tool.Setting.HUD_SCALE, 250);
        data.tools.setCorner(ToolSettings.Corner.BOTTOM_RIGHT);

        List<String> warnings = new ArrayList<>();
        ToolSettings read = ConfigData.parse(data.toJson(), warnings).tools;

        assertTrue(warnings.isEmpty(), warnings::toString);
        assertTrue(read.isEnabled(Tool.ITEM_FINDER));
        assertFalse(read.isEnabled(Tool.INFO_HUD));
        assertEquals(15, read.get(Tool.ITEM_FINDER, "range"));
        assertEquals(10000, read.get(Tool.INVENTORY_HUD, Tool.Setting.HUD_X));
        assertEquals(8500, read.get(Tool.INVENTORY_HUD, Tool.Setting.HUD_Y));
        assertEquals(250, read.get(Tool.INVENTORY_HUD, Tool.Setting.HUD_SCALE));
        assertFalse(read.isOn(Tool.INFO_HUD, "biome"));
        assertEquals(ToolSettings.Corner.BOTTOM_RIGHT, read.getCorner());
    }

    @Test
    void wrongToolValuesKeepTheirDefaults() {
        List<String> warnings = new ArrayList<>();
        ToolSettings read = ConfigData.parse("""
            {"tools": {"hudCorner": "middle", "mob_radar": 3,
              "item_finder": {"enabled": "yes", "range": 999}, "inventory_hud": {"enabled": true, "hide_empty": 1}}}""", warnings).tools;
        assertEquals(4, warnings.size(), warnings::toString);
        assertFalse(read.isEnabled(Tool.ITEM_FINDER));
        assertEquals(64, read.get(Tool.ITEM_FINDER, "range"));
        assertTrue(read.isEnabled(Tool.INVENTORY_HUD));
        assertFalse(read.isOn(Tool.INVENTORY_HUD, "hide_empty"));
    }

    @Test
    void copiedToolSettingsAreIndependent() {
        ToolSettings original = new ToolSettings();
        original.set(Tool.ITEM_FINDER, "range", 13);
        ToolSettings copy = original.copy();
        copy.set(Tool.ITEM_FINDER, "range", 14);
        copy.setEnabled(Tool.ITEM_FINDER, true);
        assertEquals(13, original.get(Tool.ITEM_FINDER, "range"));
        assertFalse(original.isEnabled(Tool.ITEM_FINDER));
    }

    @Test
    void roundTrip() {
        ConfigData data = new ConfigData();
        data.renderDistance = 12;
        data.renderWhileMoving = false;
        data.nightVision = false;
        data.showPromotions = false;
        data.whitelist = List.of("minecraft:diamond_ore", "create:zinc_ore");

        List<String> warnings = new ArrayList<>();
        ConfigData read = ConfigData.parse(data.toJson(), warnings);

        assertTrue(warnings.isEmpty(), warnings::toString);
        assertEquals(12, read.renderDistance);
        assertFalse(read.renderWhileMoving);
        assertFalse(read.nightVision);
        assertFalse(read.showPromotions);
        assertEquals(List.of("minecraft:diamond_ore", "create:zinc_ore"), read.whitelist);
    }

    @Test
    void readsFilesWrittenByOlderVersions() {
        String old = """
            {
              "xray": {
                "renderDistance": 64,
                "renderWhileMoving": true,
                "nightVision": true,
                "showPromotions": true,
                "whitelist": ["minecraft:coal_ore", "minecraft:chest"]
              }
            }""";
        List<String> warnings = new ArrayList<>();
        ConfigData read = ConfigData.parse(old, warnings);
        assertTrue(warnings.isEmpty());
        assertEquals(64, read.renderDistance);
        assertEquals(List.of("minecraft:coal_ore", "minecraft:chest"), read.whitelist);
    }

    @Test
    void clampsRenderDistance() {
        List<String> warnings = new ArrayList<>();
        assertEquals(ConfigData.MAX_RENDER_DISTANCE, ConfigData.parse("{\"xray\":{\"renderDistance\":500}}", warnings).renderDistance);
        assertEquals(ConfigData.MIN_RENDER_DISTANCE, ConfigData.parse("{\"xray\":{\"renderDistance\":-3}}", warnings).renderDistance);
    }

    @Test
    void wrongWhitelistTypeKeepsDefaultsAndOtherFields() {
        List<String> warnings = new ArrayList<>();
        ConfigData read = ConfigData.parse("{\"xray\":{\"whitelist\":\"minecraft:diamond_ore\",\"nightVision\":false}}", warnings);
        assertNull(read.whitelist, "a non-array whitelist must not clear the whitelist");
        assertFalse(read.nightVision);
        assertEquals(1, warnings.size());
    }

    @Test
    void skipsNonStringWhitelistEntries() {
        List<String> warnings = new ArrayList<>();
        ConfigData read = ConfigData.parse("{\"xray\":{\"whitelist\":[\"minecraft:stone\", 5, {}]}}", warnings);
        assertEquals(List.of("minecraft:stone"), read.whitelist);
        assertEquals(2, warnings.size());
    }

    @Test
    void wrongFieldTypesAreReportedNotThrown() {
        List<String> warnings = new ArrayList<>();
        ConfigData read = ConfigData.parse("{\"xray\":{\"renderDistance\":\"far\",\"nightVision\":\"yes\"}}", warnings);
        assertEquals(ConfigData.DEFAULT_RENDER_DISTANCE, read.renderDistance);
        assertTrue(read.nightVision);
        assertEquals(2, warnings.size());
    }

    @Test
    void brokenJsonThrows() {
        assertThrows(JsonParseException.class, () -> ConfigData.parse("{\"xray\": {", new ArrayList<>()));
    }

    @Test
    void emptyFileGivesDefaults() {
        List<String> warnings = new ArrayList<>();
        ConfigData read = ConfigData.parse("", warnings);
        assertEquals(ConfigData.DEFAULT_RENDER_DISTANCE, read.renderDistance);
        assertNull(read.whitelist);
        assertTrue(warnings.isEmpty());
    }

    @Test
    void profilesRoundTrip() {
        ConfigData data = new ConfigData();
        data.whitelist = List.of("minecraft:copper_bulb");
        data.activeProfile = "New blocks";
        data.profiles.put("Default", List.of("minecraft:diamond_ore", "create:zinc_ore"));
        data.profiles.put("Empty", List.of());
        List<String> warnings = new ArrayList<>();
        ConfigData read = ConfigData.parse(data.toJson(), warnings);
        assertTrue(warnings.isEmpty(), warnings.toString());
        assertEquals("New blocks", read.activeProfile);
        assertEquals(List.of("minecraft:copper_bulb"), read.whitelist);
        assertEquals(List.of("Default", "Empty"), new ArrayList<>(read.profiles.keySet()));
        assertEquals(List.of("minecraft:diamond_ore", "create:zinc_ore"), read.profiles.get("Default"));
    }

    @Test
    void oldConfigWithoutProfilesUsesDefaultProfile() {
        List<String> warnings = new ArrayList<>();
        ConfigData read = ConfigData.parse("{\"xray\":{\"whitelist\":[\"minecraft:stone\"]}}", warnings);
        assertEquals(ConfigData.DEFAULT_PROFILE, read.activeProfile);
        assertTrue(read.profiles.isEmpty());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void badProfilesAreSkipped() {
        List<String> warnings = new ArrayList<>();
        ConfigData read = ConfigData.parse("""
            {"xray": {"activeProfile": "A", "profiles": {
                "A": ["minecraft:stone"], "  ": [], "B": "nope", "C": ["minecraft:dirt", 3]}}}
            """, warnings);
        assertEquals(List.of("C"), new ArrayList<>(read.profiles.keySet()));
        assertEquals(List.of("minecraft:dirt"), read.profiles.get("C"));
        assertEquals(4, warnings.size(), warnings.toString());
    }

    @Test
    void invalidActiveProfileFallsBack() {
        List<String> warnings = new ArrayList<>();
        ConfigData read = ConfigData.parse("{\"xray\":{\"activeProfile\":\"\"}}", warnings);
        assertEquals(ConfigData.DEFAULT_PROFILE, read.activeProfile);
        assertFalse(warnings.isEmpty());
    }

    @Test
    void toolProfilesRoundTrip() {
        ConfigData data = new ConfigData();
        data.tools.set(Tool.TUNNEL_PLANNER, "veins", 5);
        data.tools.set(Tool.TUNNEL_PLANNER, "color", 1);
        data.tools.createProfile(Tool.TUNNEL_PLANNER, "Diamonds", true);
        data.tools.set(Tool.TUNNEL_PLANNER, "ore_coal", 0);
        data.tools.createProfile(Tool.TUNNEL_PLANNER, "Empty", false);
        List<String> warnings = new ArrayList<>();
        ToolSettings read = ConfigData.parse(data.toJson(), warnings).tools.copy();
        assertEquals(List.of(), warnings);
        assertEquals(List.of("Default", "Diamonds", "Empty"), read.profileNames(Tool.TUNNEL_PLANNER));
        assertEquals("Empty", read.activeProfile(Tool.TUNNEL_PLANNER));
        assertEquals(3, read.get(Tool.TUNNEL_PLANNER, "veins"));
        read.selectProfile(Tool.TUNNEL_PLANNER, "Diamonds");
        assertEquals(5, read.get(Tool.TUNNEL_PLANNER, "veins"));
        assertEquals("red", read.option(Tool.TUNNEL_PLANNER, "color"));
        assertFalse(read.isOn(Tool.TUNNEL_PLANNER, "ore_coal"));
        read.deleteProfile(Tool.TUNNEL_PLANNER);
        assertEquals("Default", read.activeProfile(Tool.TUNNEL_PLANNER));
        assertTrue(read.isOn(Tool.TUNNEL_PLANNER, "ore_coal"));
        assertEquals(List.of("Default", "Empty"), read.profileNames(Tool.TUNNEL_PLANNER));
        assertEquals(List.of("Default"), read.profileNames(Tool.ITEM_FINDER));
    }

    @Test
    void wrongToolProfilesAreSkipped() {
        List<String> warnings = new ArrayList<>();
        ToolSettings read = ConfigData.parse("""
            {"tools": {"hot_cold": {"enabled": true}, "item_finder": {"activeProfile": "A", "range": 13,
              "profiles": {"A": {}, "B": 3, " ": {}, "C": {"range": 163}}}, "info_hud": {"color": "plaid"}}}""", warnings).tools;
        assertEquals(4, warnings.size(), warnings.toString());
        assertEquals(List.of("A", "C"), read.profileNames(Tool.ITEM_FINDER));
        assertEquals(13, read.get(Tool.ITEM_FINDER, "range"));
        read.selectProfile(Tool.ITEM_FINDER, "C");
        assertEquals(64, read.get(Tool.ITEM_FINDER, "range"));
        assertEquals("white", read.option(Tool.INFO_HUD, "color"));
    }

    @Test
    void everyToolHasSettingsTextsAndAPicture() throws Exception {
        String lang = new String(getClass().getResourceAsStream("/assets/xtoxray/lang/en_us.json").readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        List<String> missing = new ArrayList<>();
        List<String> keys = new ArrayList<>(List.of("xtoxray.tool.xray", "xtoxray.tool.xray.desc", "xtoxray.tool.bug_report", "xtoxray.tool.bug_report.desc"));
        List<String> pictures = new ArrayList<>(List.of("xray", "bug_report"));
        for (Tool tool : Tool.values()) {
            assertFalse(tool.settings.isEmpty(), tool.id);
            keys.add(tool.nameKey());
            keys.add(tool.descriptionKey());
            pictures.add(tool.id);
            for (Tool.Setting s : tool.settings) {
                if (!s.isPosition()) keys.add(tool.settingKey(s));
                s.options().forEach(option -> keys.add("xtoxray.option." + option));
            }
        }
        for (String key : keys) if (!lang.contains("\"" + key + "\":")) missing.add(key);
        for (String id : pictures) if (getClass().getResource("/assets/xtoxray/textures/gui/tools/" + id + ".png") == null) missing.add(id + ".png");
        assertEquals(List.of(), missing);
    }
}
