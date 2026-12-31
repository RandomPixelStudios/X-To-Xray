package com.xtoxray.bukkit;

import io.netty.channel.Channel;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;

/**
 * Spigot does not report new connections. The pre-login event comes shortly before the login is finished,
 * so the connections that are logging in are looked up in the server then.
 *
 * <p>Before 26.1 Spigot has its own names for classes and short random ones for fields and methods.
 * Everything is therefore found by its type; the class names are the ones from 26.1 on and the ones before.
 */
final class SpigotConnections implements Listener {
    private static final Set<String> NETWORK = Set.of("ServerConnectionListener", "ServerConnection");
    private static final Set<String> CONNECTION = Set.of("Connection", "NetworkManager");
    private static final Set<String> LOGIN_LISTENER = Set.of("ServerLoginPacketListenerImpl", "LoginListener");

    private final Logger logger;
    private final Object minecraftServer;
    private final Field networkField;

    SpigotConnections(Logger logger) throws ReflectiveOperationException {
        this.logger = logger;
        this.minecraftServer = Bukkit.getServer().getClass().getMethod("getServer").invoke(Bukkit.getServer());
        // Fails here, at startup, if this server version is different.
        this.networkField = fields(minecraftServer.getClass()).stream().filter(f -> NETWORK.contains(f.getType().getSimpleName())).findFirst()
            .orElseThrow(() -> new NoSuchFieldException("No server connection in " + minecraftServer.getClass()));
        networkField.setAccessible(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPreLogin(AsyncPlayerPreLoginEvent event) {
        try {
            for (Object connection : connections()) {
                Channel channel = null;
                boolean loggingIn = false;
                for (Field field : fields(connection.getClass())) {
                    if (field.getType().isPrimitive()) continue;
                    field.setAccessible(true);
                    Object value = field.get(connection);
                    if (value instanceof Channel c) channel = c;
                    else if (value != null && LOGIN_LISTENER.contains(value.getClass().getSimpleName())) loggingIn = true;
                }
                if (loggingIn && channel != null) LoginHandshake.install(channel, logger);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            logger.log(Level.SEVERE, "X To Xray does not support this server version", e);
        }
    }

    /** All connections, including those that the server has accepted but not ticked yet. */
    private List<Object> connections() throws ReflectiveOperationException {
        Object network = networkField.get(minecraftServer);
        List<Object> found = new ArrayList<>();
        if (network == null) return found;
        for (Field field : fields(network.getClass())) {
            if (!Collection.class.isAssignableFrom(field.getType())) continue;
            field.setAccessible(true);
            Collection<?> values = (Collection<?>) field.get(network);
            if (values == null) continue;
            // The server locks its lists the same way.
            synchronized (values) {
                for (Object value : values) {
                    if (value != null && CONNECTION.contains(value.getClass().getSimpleName())) found.add(value);
                }
            }
        }
        return found;
    }

    /** The fields of the class and its parents that are not static. */
    private static List<Field> fields(Class<?> type) {
        List<Field> found = new ArrayList<>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field field : c.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers())) found.add(field);
            }
        }
        return found;
    }
}
