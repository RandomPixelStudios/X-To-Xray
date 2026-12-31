package com.xtoxray;

import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

public class ConfigManager {
    private static Path getConfigDir() {
        return FabricLoader.getInstance().getGameDir().resolve("config");
    }

    private static Path getConfigFile() {
        return getConfigDir().resolve("xtoxray.json");
    }

    public static void save() {
        try {
            XrayState xs = XrayState.getInstance();
            ConfigData data = new ConfigData();
            data.renderDistance = xs.getRenderDistance();
            data.renderWhileMoving = xs.isRenderWhileMoving();
            data.nightVision = xs.isNightVision();
            data.showPromotions = xs.isShowPromotions();
            List<String> ids = idsOf(xs.getWhitelist(), xs.getUnresolvedWhitelist());
            data.whitelist = ids;
            data.activeProfile = xs.getActiveProfile();
            data.profiles.putAll(xs.getOtherProfiles());
            data.profiles.remove(data.activeProfile);
            data.tools = xs.getTools();

            Files.createDirectories(getConfigDir());
            Path file = getConfigFile();
            Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
            Files.writeString(tmp, data.toJson());
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            XtoXray.LOGGER.error("Failed to save config", e);
        }
    }

    /** Loads the config. Must run after all mods registered their blocks (client entrypoint). */
    public static void load() {
        Path file = getConfigFile();
        if (!Files.exists(file)) return;
        String json;
        try {
            json = Files.readString(file);
        } catch (IOException e) {
            XtoXray.LOGGER.error("Failed to read config {}", file, e);
            return;
        }

        List<String> warnings = new ArrayList<>();
        ConfigData data;
        try {
            data = ConfigData.parse(json, warnings);
        } catch (JsonParseException e) {
            XtoXray.LOGGER.error("Config {} is not valid JSON, using defaults", file, e);
            backup(file);
            return;
        }
        if (!warnings.isEmpty()) {
            for (String w : warnings) XtoXray.LOGGER.warn("Config {}: {}", file.getFileName(), w);
            backup(file);
        }

        XrayState xs = XrayState.getInstance();
        xs.setRenderDistance(data.renderDistance);
        xs.setRenderWhileMoving(data.renderWhileMoving);
        xs.setNightVision(data.nightVision);
        xs.setShowPromotions(data.showPromotions);
        if (data.whitelist != null) {
            Set<Block> blocks = new LinkedHashSet<>();
            List<String> unresolved = new ArrayList<>();
            resolve(data.whitelist, blocks, unresolved);
            xs.setWhitelist(blocks);
            xs.setUnresolvedWhitelist(unresolved);
        }
        xs.setActiveProfile(data.activeProfile);
        xs.setOtherProfiles(data.profiles);
        xs.setTools(data.tools);
    }

    /** Sorted block IDs of a whitelist, plus the IDs that are not registered right now (kept so they are not lost). */
    public static List<String> idsOf(Collection<Block> blocks, Collection<String> unresolved) {
        List<String> ids = new ArrayList<>();
        for (Block b : blocks) {
            Identifier id = BuiltInRegistries.BLOCK.getKey(b);
            if (!id.getPath().equals("air")) ids.add(id.toString());
        }
        ids.sort(null);
        // IDs whose block is not registered (e.g. a mod that is currently removed) stay in the file.
        for (String raw : unresolved) {
            if (!ids.contains(raw)) ids.add(raw);
        }
        return ids;
    }

    /** Turns block IDs into blocks; IDs of blocks that are not registered go to {@code unresolved}. */
    public static void resolve(List<String> ids, Collection<Block> blocks, List<String> unresolved) {
        for (String raw : ids) {
            Identifier id = Identifier.tryParse(raw);
            if (id == null) {
                XtoXray.LOGGER.warn("Dropping invalid whitelist entry \"{}\"", raw);
                continue;
            }
            var block = BuiltInRegistries.BLOCK.get(id);
            if (block.isPresent()) {
                if (!blocks.contains(block.get().value())) blocks.add(block.get().value());
            } else {
                XtoXray.LOGGER.warn("Whitelist entry \"{}\" is not a registered block; it is kept in the config but ignored", raw);
                if (!unresolved.contains(raw)) unresolved.add(raw);
            }
        }
    }

    private static void backup(Path file) {
        try {
            Path bak = file.resolveSibling(file.getFileName() + ".bak");
            Files.copy(file, bak, StandardCopyOption.REPLACE_EXISTING);
            XtoXray.LOGGER.warn("Saved a copy of the faulty config to {}", bak);
        } catch (IOException e) {
            XtoXray.LOGGER.error("Could not back up faulty config {}", file, e);
        }
    }
}
