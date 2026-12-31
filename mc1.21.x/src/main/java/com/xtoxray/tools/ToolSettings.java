package com.xtoxray.tools;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.xtoxray.ConfigData;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Which tools are on, and their settings, which can be kept in several profiles per tool. Everything is off by default. Only used on the client thread. */
public final class ToolSettings {
    public enum Corner {
        TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT;

        public String id() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        public Corner next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private static final Tool.Setting ENABLED = Tool.Setting.toggle("enabled", false);

    private final Set<Tool> enabled = EnumSet.noneOf(Tool.class);
    /** Changed values by setting ID; missing ones fall back to the default. */
    private final Map<Tool, Map<String, Integer>> byTool = new HashMap<>();
    private Corner corner = Corner.TOP_LEFT;
    /** Name of the profile whose values are in {@link #byTool}, if it is not the default name. */
    private final Map<Tool, String> activeProfile = new HashMap<>();
    /** The values of the other profiles of each tool. */
    private final Map<Tool, Map<String, Map<String, Integer>>> otherProfiles = new HashMap<>();

    public ToolSettings copy() {
        ToolSettings copy = new ToolSettings();
        copy.enabled.addAll(enabled);
        byTool.forEach((tool, map) -> copy.byTool.put(tool, new HashMap<>(map)));
        copy.corner = corner;
        copy.activeProfile.putAll(activeProfile);
        otherProfiles.forEach((tool, profiles) -> {
            Map<String, Map<String, Integer>> copied = new HashMap<>();
            profiles.forEach((name, values) -> copied.put(name, new HashMap<>(values)));
            copy.otherProfiles.put(tool, copied);
        });
        return copy;
    }

    public boolean isEnabled(Tool tool) {
        return enabled.contains(tool);
    }

    public void setEnabled(Tool tool, boolean on) {
        if (on) {
            enabled.add(tool);
        } else {
            enabled.remove(tool);
        }
    }

    public int get(Tool tool, String settingId) {
        Tool.Setting setting = tool.setting(settingId);
        return byTool.getOrDefault(tool, Map.of()).getOrDefault(settingId, setting.defaultValue());
    }

    public boolean isOn(Tool tool, String settingId) {
        return get(tool, settingId) != 0;
    }

    public void set(Tool tool, String settingId, int value) {
        byTool.computeIfAbsent(tool, t -> new HashMap<>()).put(settingId, tool.setting(settingId).clamp(value));
    }

    public String option(Tool tool, String settingId) {
        return tool.setting(settingId).options().get(get(tool, settingId));
    }

    /** The RGB value of a color setting, or -1 if something else than a color is chosen. */
    public int rgb(Tool tool, String settingId) {
        return Tool.Setting.rgb(option(tool, settingId));
    }

    /** Puts the settings of the active profile back to their defaults. */
    public void reset(Tool tool) {
        byTool.remove(tool);
    }

    // ---- Profiles ----

    public String activeProfile(Tool tool) {
        return activeProfile.getOrDefault(tool, ConfigData.DEFAULT_PROFILE);
    }

    /** All profiles of a tool, sorted. */
    public List<String> profileNames(Tool tool) {
        List<String> names = new ArrayList<>(otherProfiles.getOrDefault(tool, Map.of()).keySet());
        names.add(activeProfile(tool));
        names.sort(ConfigData.PROFILE_ORDER);
        return names;
    }

    public void selectProfile(Tool tool, String name) {
        Map<String, Map<String, Integer>> others = otherProfiles.getOrDefault(tool, Map.of());
        if (!others.containsKey(name)) return;
        Map<String, Integer> values = others.remove(name);
        others.put(activeProfile(tool), byTool.getOrDefault(tool, Map.of()));
        byTool.put(tool, new HashMap<>(values));
        activeProfile.put(tool, name);
    }

    /** Makes a new profile and selects it. It starts with the default values, or with the current ones. */
    public void createProfile(Tool tool, String name, boolean copy) {
        if (profileNames(tool).contains(name)) return;
        Map<String, Integer> values = byTool.getOrDefault(tool, Map.of());
        otherProfiles.computeIfAbsent(tool, t -> new HashMap<>()).put(name, copy ? new HashMap<>(values) : new HashMap<>());
        selectProfile(tool, name);
    }

    public void renameProfile(Tool tool, String name) {
        if (!profileNames(tool).contains(name)) activeProfile.put(tool, name);
    }

    /** Deletes the active profile and selects the one next to it. The last profile stays. */
    public void deleteProfile(Tool tool) {
        List<String> names = profileNames(tool);
        if (names.size() < 2) return;
        String doomed = activeProfile(tool);
        int index = names.indexOf(doomed);
        selectProfile(tool, names.get(index > 0 ? index - 1 : 1));
        otherProfiles.get(tool).remove(doomed);
    }

    public Corner getCorner() {
        return corner;
    }

    public void setCorner(Corner corner) {
        this.corner = corner;
    }

    public JsonObject toJson() {
        JsonObject root = new JsonObject();
        root.addProperty("hudCorner", corner.id());
        for (Tool tool : Tool.values()) {
            JsonObject obj = new JsonObject();
            obj.addProperty("enabled", isEnabled(tool));
            write(obj, tool, byTool.getOrDefault(tool, Map.of()));
            obj.addProperty("activeProfile", activeProfile(tool));
            JsonObject profiles = new JsonObject();
            for (String name : profileNames(tool)) {
                if (name.equals(activeProfile(tool))) continue;
                JsonObject profile = new JsonObject();
                write(profile, tool, otherProfiles.get(tool).get(name));
                profiles.add(name, profile);
            }
            obj.add("profiles", profiles);
            root.add(tool.id, obj);
        }
        return root;
    }

    private static void write(JsonObject obj, Tool tool, Map<String, Integer> values) {
        for (Tool.Setting s : tool.settings) {
            int value = values.getOrDefault(s.id(), s.defaultValue());
            if (s.isToggle()) {
                obj.addProperty(s.id(), value != 0);
            } else if (s.isChoice()) {
                obj.addProperty(s.id(), s.options().get(value));
            } else {
                obj.addProperty(s.id(), value);
            }
        }
    }

    /** Reads the "tools" object of the config; wrong entries are reported and keep their default. */
    public static ToolSettings parse(JsonElement el, List<String> warnings) {
        ToolSettings result = new ToolSettings();
        if (el == null) return result;
        if (!(el instanceof JsonObject root)) {
            warnings.add("\"tools\" is not a JSON object");
            return result;
        }
        JsonElement cornerEl = root.get("hudCorner");
        if (cornerEl != null) {
            boolean found = false;
            for (Corner c : Corner.values()) {
                if (cornerEl instanceof JsonPrimitive p && p.isString() && p.getAsString().equals(c.id())) {
                    result.corner = c;
                    found = true;
                }
            }
            if (!found) warnings.add("\"hudCorner\" is not a known corner: " + cornerEl);
        }
        for (Tool tool : Tool.values()) {
            JsonElement toolEl = root.get(tool.id);
            if (toolEl == null) continue;
            if (!(toolEl instanceof JsonObject obj)) {
                warnings.add("tool \"" + tool.id + "\" is not a JSON object");
                continue;
            }
            Integer on = read(obj, ENABLED, tool, warnings);
            if (on != null) result.setEnabled(tool, on != 0);
            result.byTool.put(tool, readValues(obj, tool, warnings));
            result.readProfiles(obj, tool, warnings);
        }
        return result;
    }

    private static Map<String, Integer> readValues(JsonObject obj, Tool tool, List<String> warnings) {
        Map<String, Integer> values = new HashMap<>();
        for (Tool.Setting s : tool.settings) {
            Integer value = read(obj, s, tool, warnings);
            if (value != null) values.put(s.id(), s.clamp(value));
        }
        return values;
    }

    private void readProfiles(JsonObject obj, Tool tool, List<String> warnings) {
        JsonElement active = obj.get("activeProfile");
        if (active != null) {
            String name = active instanceof JsonPrimitive p && p.isString() ? ConfigData.cleanProfileName(p.getAsString()) : null;
            if (name != null) activeProfile.put(tool, name);
            else warnings.add("tool \"" + tool.id + "\": \"activeProfile\" is not a valid profile name: " + active);
        }
        JsonElement profiles = obj.get("profiles");
        if (profiles == null) return;
        if (!(profiles instanceof JsonObject all)) {
            warnings.add("tool \"" + tool.id + "\": \"profiles\" is not a JSON object");
            return;
        }
        for (Map.Entry<String, JsonElement> e : all.entrySet()) {
            String name = ConfigData.cleanProfileName(e.getKey());
            if (name == null || profileNames(tool).contains(name) || !(e.getValue() instanceof JsonObject values)) {
                warnings.add("tool \"" + tool.id + "\": skipping the invalid or duplicate profile \"" + e.getKey() + "\"");
                continue;
            }
            otherProfiles.computeIfAbsent(tool, t -> new HashMap<>()).put(name, readValues(values, tool, warnings));
        }
    }

    private static Integer read(JsonObject obj, Tool.Setting setting, Tool tool, List<String> warnings) {
        String key = setting.id();
        JsonElement e = obj.get(key);
        if (e == null) return null;
        if (e instanceof JsonPrimitive p) {
            if (setting.isToggle() && p.isBoolean()) return p.getAsBoolean() ? 1 : 0;
            if (setting.isChoice() && p.isString() && setting.options().contains(p.getAsString())) return setting.options().indexOf(p.getAsString());
            if (!setting.isToggle() && !setting.isChoice() && p.isNumber()) {
                try {
                    return p.getAsInt();
                } catch (NumberFormatException ex) {
                    // fall through to the warning
                }
            }
        }
        warnings.add("tool \"" + tool.id + "\": \"" + key + "\" has a wrong value: " + e);
        return null;
    }
}
