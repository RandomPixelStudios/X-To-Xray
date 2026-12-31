package com.xtoxray;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.xtoxray.tools.ToolSettings;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Plain config values and their JSON form ({@code {"xray": {...}, "tools": {...}}}).
 * Has no Minecraft or Fabric dependencies, so it can be unit tested.
 */
public final class ConfigData {
    public static final int MIN_RENDER_DISTANCE = 1;
    public static final int MAX_RENDER_DISTANCE = 64;
    public static final int DEFAULT_RENDER_DISTANCE = 64;
    public static final boolean DEFAULT_RENDER_WHILE_MOVING = true;
    public static final boolean DEFAULT_NIGHT_VISION = true;
    public static final boolean DEFAULT_SHOW_PROMOTIONS = true;
    public static final String DEFAULT_PROFILE = "Default";
    public static final int MAX_PROFILE_NAME_LENGTH = 32;

    /** How profiles are sorted in lists. */
    public static final Comparator<String> PROFILE_ORDER = String.CASE_INSENSITIVE_ORDER.thenComparing(Comparator.naturalOrder());

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public int renderDistance = DEFAULT_RENDER_DISTANCE;
    public boolean renderWhileMoving = DEFAULT_RENDER_WHILE_MOVING;
    public boolean nightVision = DEFAULT_NIGHT_VISION;
    public boolean showPromotions = DEFAULT_SHOW_PROMOTIONS;
    /** Block IDs as written in the file; {@code null} when the file has no usable whitelist (keep the defaults). */
    public List<String> whitelist;
    /** Name of the profile whose blocks are in {@link #whitelist}. */
    public String activeProfile = DEFAULT_PROFILE;
    /** The other (inactive) whitelist profiles, by name, in display order. Never contains {@link #activeProfile}. */
    public Map<String, List<String>> profiles = new LinkedHashMap<>();
    /** All tools except Xray itself. */
    public ToolSettings tools = new ToolSettings();

    /** Trims a profile name; returns null when it is empty or too long. */
    public static String cleanProfileName(String name) {
        if (name == null) return null;
        String n = name.strip();
        return n.isEmpty() || n.length() > MAX_PROFILE_NAME_LENGTH ? null : n;
    }

    public static int clampRenderDistance(int value) {
        return Math.max(MIN_RENDER_DISTANCE, Math.min(MAX_RENDER_DISTANCE, value));
    }

    /**
     * Reads a config file. Fields with a wrong type are skipped and reported in {@code warnings};
     * the other fields still load.
     *
     * @throws JsonParseException when the text is not valid JSON at all
     */
    public static ConfigData parse(String json, List<String> warnings) {
        ConfigData data = new ConfigData();
        JsonElement rootEl = GSON.fromJson(json, JsonElement.class);
        if (rootEl == null || rootEl.isJsonNull()) return data;
        if (!rootEl.isJsonObject()) {
            warnings.add("config root is not a JSON object");
            return data;
        }
        data.tools = ToolSettings.parse(rootEl.getAsJsonObject().get("tools"), warnings);
        JsonElement xrayEl = rootEl.getAsJsonObject().get("xray");
        if (xrayEl == null) return data;
        if (!xrayEl.isJsonObject()) {
            warnings.add("\"xray\" is not a JSON object");
            return data;
        }
        JsonObject xray = xrayEl.getAsJsonObject();

        Integer distance = readInt(xray, "renderDistance", warnings);
        if (distance != null) data.renderDistance = clampRenderDistance(distance);
        Boolean b = readBoolean(xray, "renderWhileMoving", warnings);
        if (b != null) data.renderWhileMoving = b;
        b = readBoolean(xray, "nightVision", warnings);
        if (b != null) data.nightVision = b;
        b = readBoolean(xray, "showPromotions", warnings);
        if (b != null) data.showPromotions = b;

        JsonElement wl = xray.get("whitelist");
        if (wl != null) {
            data.whitelist = readIdList(wl, "whitelist", warnings);
            if (data.whitelist == null) warnings.add("\"whitelist\" is not an array, keeping the default whitelist");
        }

        JsonElement active = xray.get("activeProfile");
        if (active != null) {
            String name = active instanceof JsonPrimitive p && p.isString() ? cleanProfileName(p.getAsString()) : null;
            if (name != null) {
                data.activeProfile = name;
            } else {
                warnings.add("\"activeProfile\" is not a valid profile name: " + active);
            }
        }

        JsonElement profilesEl = xray.get("profiles");
        if (profilesEl != null) {
            if (profilesEl instanceof JsonObject obj) {
                for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                    String name = cleanProfileName(e.getKey());
                    if (name == null || name.equals(data.activeProfile) || data.profiles.containsKey(name)) {
                        warnings.add("skipping profile with an invalid or duplicate name: \"" + e.getKey() + "\"");
                        continue;
                    }
                    List<String> ids = readIdList(e.getValue(), "profile \"" + name + "\"", warnings);
                    if (ids == null) {
                        warnings.add("profile \"" + name + "\" is not an array, skipping it");
                    } else {
                        data.profiles.put(name, ids);
                    }
                }
            } else {
                warnings.add("\"profiles\" is not a JSON object");
            }
        }
        return data;
    }

    public String toJson() {
        JsonObject xray = new JsonObject();
        xray.addProperty("renderDistance", renderDistance);
        xray.addProperty("renderWhileMoving", renderWhileMoving);
        xray.addProperty("nightVision", nightVision);
        xray.addProperty("showPromotions", showPromotions);
        JsonArray arr = new JsonArray();
        if (whitelist != null) {
            for (String id : whitelist) arr.add(id);
        }
        xray.add("whitelist", arr);
        xray.addProperty("activeProfile", activeProfile);
        JsonObject profileObj = new JsonObject();
        for (Map.Entry<String, List<String>> e : profiles.entrySet()) {
            JsonArray ids = new JsonArray();
            for (String id : e.getValue()) ids.add(id);
            profileObj.add(e.getKey(), ids);
        }
        xray.add("profiles", profileObj);
        JsonObject root = new JsonObject();
        root.add("xray", xray);
        root.add("tools", tools.toJson());
        return GSON.toJson(root);
    }

    /** Returns the string entries of a JSON array (others are reported and skipped), or null if it is no array. */
    private static List<String> readIdList(JsonElement el, String what, List<String> warnings) {
        if (!(el instanceof JsonArray arr)) return null;
        List<String> ids = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            JsonElement e = arr.get(i);
            if (e instanceof JsonPrimitive p && p.isString()) {
                ids.add(p.getAsString());
            } else {
                warnings.add(what + " entry " + i + " is not a string: " + e);
            }
        }
        return ids;
    }

    private static Integer readInt(JsonObject obj, String key, List<String> warnings) {
        JsonElement e = obj.get(key);
        if (e == null) return null;
        if (e instanceof JsonPrimitive p && p.isNumber()) {
            try {
                return p.getAsInt();
            } catch (NumberFormatException ex) {
                // fall through to the warning
            }
        }
        warnings.add("\"" + key + "\" is not a whole number: " + e);
        return null;
    }

    private static Boolean readBoolean(JsonObject obj, String key, List<String> warnings) {
        JsonElement e = obj.get(key);
        if (e == null) return null;
        if (e instanceof JsonPrimitive p && p.isBoolean()) return p.getAsBoolean();
        warnings.add("\"" + key + "\" is not true/false: " + e);
        return null;
    }
}
