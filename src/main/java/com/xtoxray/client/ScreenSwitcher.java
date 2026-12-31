package com.xtoxray.client;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Opens a screen on every supported Minecraft version without compiling against a specific one:
 * <ul>
 *   <li>26.2 and later: {@code Minecraft.getInstance().gui.setScreen(Screen)}</li>
 *   <li>26.1: {@code Minecraft.getInstance().setScreen(Screen)}</li>
 * </ul>
 * The jar is built against 26.4 only, so the 26.1 method can only be reached through reflection.
 */
public final class ScreenSwitcher {
    private static final String CLIENT_CLASS = "net.minecraft.client.Minecraft";
    private static final String GUI_CLASS = "net.minecraft.client.gui.Gui";
    private static final String SCREEN_CLASS = "net.minecraft.client.gui.screens.Screen";

    private static Method screenOpener;
    private static Object target;
    private static boolean resolved;

    private ScreenSwitcher() {
    }

    public static void open(Object screen) {
        if (screen == null || !resolve()) {
            return;
        }
        try {
            screenOpener.invoke(target, screen);
        } catch (ReflectiveOperationException e) {
            com.xtoxray.XtoXray.LOGGER.error("Could not open screen", e);
        }
    }

    private static synchronized boolean resolve() {
        if (resolved) {
            return screenOpener != null;
        }
        resolved = true;

        Class<?> screenType = load(SCREEN_CLASS);
        Class<?> clientType = load(CLIENT_CLASS);
        if (screenType == null || clientType == null) {
            return false;
        }
        Object client;
        try {
            client = clientType.getMethod("getInstance").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
        if (client == null) {
            return false;
        }

        // 26.2+
        Method onGui = methodOn(GUI_CLASS, "setScreen", screenType);
        if (onGui != null) {
            Object gui = readField(clientType, client, "gui");
            if (gui != null) {
                screenOpener = onGui;
                target = gui;
                return true;
            }
        }

        // 26.1
        Method onClient = methodOn(CLIENT_CLASS, "setScreen", screenType);
        if (onClient != null) {
            screenOpener = onClient;
            target = client;
            return true;
        }

        com.xtoxray.XtoXray.LOGGER.error("No setScreen(Screen) found on Gui or Minecraft");
        return false;
    }

    private static Method methodOn(String className, String name, Class<?> arg) {
        Class<?> owner = load(className);
        if (owner == null) {
            return null;
        }
        try {
            return owner.getMethod(name, arg);
        } catch (NoSuchMethodException | LinkageError e) {
            return null;
        }
    }

    private static Object readField(Class<?> owner, Object instance, String name) {
        try {
            Field field = owner.getField(name);
            return field.get(instance);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    private static Class<?> load(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }
}
