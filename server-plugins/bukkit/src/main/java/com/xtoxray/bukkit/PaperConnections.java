package com.xtoxray.bukkit;

import io.netty.channel.Channel;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.logging.Logger;

/** Paper, Purpur and Folia report every new connection. The classes are not part of the Spigot API, hence the reflection. */
final class PaperConnections {
    private static final String HOLDER = "io.papermc.paper.network.ChannelInitializeListenerHolder";
    private static final String LISTENER = "io.papermc.paper.network.ChannelInitializeListener";
    private static final String KEY = "net.kyori.adventure.key.Key";

    private PaperConnections() {
    }

    static boolean isAvailable() {
        try {
            Class.forName(HOLDER);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    static void register(Logger logger) throws ReflectiveOperationException {
        Class<?> listenerType = Class.forName(LISTENER);
        InvocationHandler handler = (proxy, method, args) -> switch (method.getName()) {
            case "afterInitChannel" -> {
                LoginHandshake.install((Channel) args[0], logger);
                yield null;
            }
            case "equals" -> proxy == args[0];
            case "hashCode" -> System.identityHashCode(proxy);
            case "toString" -> "X To Xray connection listener";
            default -> null;
        };
        Object listener = Proxy.newProxyInstance(PaperConnections.class.getClassLoader(), new Class<?>[] {listenerType}, handler);
        Class.forName(HOLDER).getMethod("addListener", Class.forName(KEY), listenerType).invoke(null, key(), listener);
    }

    static void unregister() throws ReflectiveOperationException {
        Class.forName(HOLDER).getMethod("removeListener", Class.forName(KEY)).invoke(null, key());
    }

    private static Object key() throws ReflectiveOperationException {
        return Class.forName(KEY).getMethod("key", String.class, String.class).invoke(null, "xtoxray", "handshake");
    }
}
