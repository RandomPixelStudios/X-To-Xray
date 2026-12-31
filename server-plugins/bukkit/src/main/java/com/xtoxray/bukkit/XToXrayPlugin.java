package com.xtoxray.bukkit;

import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;

/** Answers the X To Xray client at login, so that Xray and the tools work on this server. */
public final class XToXrayPlugin extends JavaPlugin {
    private boolean paper;

    @Override
    public void onEnable() {
        try {
            paper = PaperConnections.isAvailable();
            if (paper) {
                PaperConnections.register(getLogger());
            } else {
                getServer().getPluginManager().registerEvents(new SpigotConnections(getLogger()), this);
            }
            getLogger().info("X To Xray is allowed on this server for players who have the mod");
        } catch (ReflectiveOperationException | RuntimeException e) {
            getLogger().log(Level.SEVERE, "X To Xray does not support this server version", e);
            getServer().getPluginManager().disablePlugin(this);
        }
    }

    @Override
    public void onDisable() {
        if (!paper) return;
        try {
            PaperConnections.unregister();
        } catch (ReflectiveOperationException e) {
            getLogger().log(Level.WARNING, "Could not remove the connection listener", e);
        }
    }
}
