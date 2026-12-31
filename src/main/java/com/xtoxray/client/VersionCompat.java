package com.xtoxray.client;

import com.mojang.blaze3d.platform.InputConstants;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * Everything that is different between Minecraft 26.1 and 26.4. The jar is compiled against 26.4;
 * what older versions do not have may only be used in here, behind a check.
 */
public final class VersionCompat {
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.publicLookup();
    /** From 26.2 on the HUD and the open screen belong to Gui.hud and Gui.screen(). */
    private static final boolean HAS_HUD = hasField(Gui.class, "hud");
    /** From 26.2 on sections are marked in the LevelExtractor, before in the LevelRenderer. */
    private static final boolean HAS_LEVEL_EXTRACTOR = hasField(Minecraft.class, "levelExtractor");
    /** From 26.4 on widgets render without the mouse position and hide their field "visible". */
    private static final boolean NEW_WIDGETS = hasMethod(AbstractWidget.class, "setVisible", boolean.class);

    private static final class OldGui {
        static final MethodHandle SCREEN = field(Minecraft.class, "screen", Screen.class);
        static final MethodHandle HIDDEN = field(Options.class, "hideGui", boolean.class);
        static final MethodHandle MESSAGE = method(Gui.class, "setOverlayMessage", void.class, Component.class, boolean.class);
        static final MethodHandle DEBUG = method(Gui.class, "getDebugOverlay",
            net.minecraft.client.gui.components.DebugScreenOverlay.class);
    }

    private static final class OldRenderer {
        static final MethodHandle SECTION_DIRTY = method(LevelRenderer.class, "setSectionDirty", void.class, int.class, int.class, int.class);
        static final MethodHandle ALL_CHANGED = method(LevelRenderer.class, "allChanged", void.class);
    }

    private static final class OldWidget {
        static final MethodHandle RENDER = method(AbstractWidget.class, "extractRenderState", void.class,
            GuiGraphicsExtractor.class, int.class, int.class, float.class);
        static final MethodHandle SET_VISIBLE = setter(AbstractWidget.class, "visible", boolean.class);
    }

    private VersionCompat() {
    }

    // ---- Input ----

    /**
     * The code of a key or mouse button on this version, e.g. "key.keyboard.left". The codes changed in 26.3, and the
     * constants in InputConstants are copied into this jar by the compiler, so they are wrong on other versions.
     */
    public static int code(String name) {
        return InputConstants.getKey(name).getValue();
    }

    private static final class Mouse {
        static final int LEFT = code("key.mouse.left");
        static final int RIGHT = code("key.mouse.right");
    }

    public static boolean isLeftMouse(MouseButtonEvent event) {
        return event.button() == Mouse.LEFT;
    }

    public static boolean isRightMouse(MouseButtonEvent event) {
        return event.button() == Mouse.RIGHT;
    }

    // ---- HUD and screens ----

    public static void setOverlayMessage(Minecraft client, Component message) {
        if (HAS_HUD) {
            client.gui.hud.setOverlayMessage(message, false);
            return;
        }
        try {
            OldGui.MESSAGE.invoke(client.gui, message, false);
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    public static Screen screen(Minecraft client) {
        if (HAS_HUD) return client.gui.screen();
        try {
            return (Screen) OldGui.SCREEN.invoke(client);
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    public static boolean isHudHidden(Minecraft client) {
        if (HAS_HUD) return client.gui.hud.isHidden();
        try {
            return (boolean) OldGui.HIDDEN.invoke(client.options);
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    public static boolean isDebugScreenShown(Minecraft client) {
        if (HAS_HUD) return client.gui.hud.getDebugOverlay().showDebugScreen();
        try {
            return ((net.minecraft.client.gui.components.DebugScreenOverlay) OldGui.DEBUG.invoke(client.gui)).showDebugScreen();
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    /** The method of HudElement also gets a DeltaTracker before 26.4, so a lambda would only fit one version. */
    public static HudElement hudElement(Consumer<GuiGraphicsExtractor> drawer) {
        return (HudElement) Proxy.newProxyInstance(HudElement.class.getClassLoader(), new Class<?>[] {HudElement.class}, (proxy, method, args) -> {
            // Newer versions of Fabric API add methods that only some elements need.
            if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
            if (args != null && args.length > 0 && args[0] instanceof GuiGraphicsExtractor graphics) {
                drawer.accept(graphics);
                return null;
            }
            return switch (method.getName()) {
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                case "toString" -> "X To Xray HUD element";
                default -> throw new UnsupportedOperationException(method.toString());
            };
        });
    }

    /** The constants of the note block sounds in SoundEvents have another type before 26.4. */
    public static SoundEvent sound(String id) {
        return SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id));
    }

    // ---- Widgets ----

    public static void setVisible(AbstractWidget widget, boolean visible) {
        if (NEW_WIDGETS) {
            widget.setVisible(visible);
            return;
        }
        try {
            OldWidget.SET_VISIBLE.invoke(widget, visible);
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    public static void render(AbstractWidget widget, GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (NEW_WIDGETS) {
            widget.extractRenderState(graphics);
            return;
        }
        try {
            OldWidget.RENDER.invoke(widget, graphics, mouseX, mouseY, 0f);
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    // ---- Chunks ----

    public static boolean canRebuildSections(Minecraft client) {
        return HAS_LEVEL_EXTRACTOR ? client.levelExtractor != null : client.levelRenderer != null;
    }

    public static void setSectionDirty(Minecraft client, int x, int y, int z) {
        if (HAS_LEVEL_EXTRACTOR) {
            client.levelExtractor.setSectionDirty(x, y, z);
            return;
        }
        try {
            OldRenderer.SECTION_DIRTY.invoke(client.levelRenderer, x, y, z);
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    public static void rebuildAllChunks(Minecraft client) {
        if (HAS_LEVEL_EXTRACTOR) {
            client.levelExtractor.allChanged();
            return;
        }
        try {
            OldRenderer.ALL_CHANGED.invoke(client.levelRenderer);
        } catch (Throwable e) {
            throw rethrow(e);
        }
    }

    // ---- Lookup ----

    private static boolean hasField(Class<?> owner, String name) {
        try {
            owner.getField(name);
            return true;
        } catch (NoSuchFieldException e) {
            return false;
        }
    }

    private static boolean hasMethod(Class<?> owner, String name, Class<?>... parameters) {
        try {
            owner.getMethod(name, parameters);
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    private static MethodHandle method(Class<?> owner, String name, Class<?> result, Class<?>... parameters) {
        try {
            return LOOKUP.findVirtual(owner, name, MethodType.methodType(result, parameters));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("X To Xray does not support this Minecraft version", e);
        }
    }

    private static MethodHandle field(Class<?> owner, String name, Class<?> type) {
        try {
            return LOOKUP.findGetter(owner, name, type);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("X To Xray does not support this Minecraft version", e);
        }
    }

    private static MethodHandle setter(Class<?> owner, String name, Class<?> type) {
        try {
            return LOOKUP.findSetter(owner, name, type);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("X To Xray does not support this Minecraft version", e);
        }
    }

    /** Passes on what the called game method has thrown. */
    public static RuntimeException rethrow(Throwable e) {
        if (e instanceof RuntimeException runtime) throw runtime;
        if (e instanceof Error error) throw error;
        return new IllegalStateException(e);
    }
}
