package com.xtoxray.client;

import com.xtoxray.XtoXray;
import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import java.net.URI;

/** Warns in chat when Sodium is loaded but the Xray hook into Sodium's LevelSlice did not apply. */
public final class SodiumCheck {
    private static final String LEVEL_SLICE = "net.caffeinemc.mods.sodium.client.world.LevelSlice";
    private static Boolean hooked;
    private static boolean warned;

    private SodiumCheck() {
    }

    /** True when both handlers of MixinSodiumLevelSlice were merged into LevelSlice. */
    static boolean isHooked() {
        if (hooked == null) {
            boolean pos = false, xyz = false;
            try {
                for (Method m : Class.forName(LEVEL_SLICE).getDeclaredMethods()) {
                    // Mixin keeps the handler name as a suffix, e.g. handler$abc000$xtoxray$modifyBlockState.
                    if (m.getName().endsWith("xtoxray$modifyBlockStateFromPos")) pos = true;
                    else if (m.getName().endsWith("xtoxray$modifyBlockState")) xyz = true;
                }
            } catch (ReflectiveOperationException | LinkageError | RuntimeException t) {
                XtoXray.LOGGER.warn("Could not inspect Sodium's LevelSlice", t);
            }
            hooked = pos && xyz;
            if (!hooked) XtoXray.LOGGER.error("Sodium is loaded, but X To Xray could not hook into it. Xray will not work with this Sodium version.");
        }
        return hooked;
    }

    /** Shows the warning once per game start, when a world is joined. */
    public static void warnIfBroken(Minecraft client) {
        if (warned || client.player == null || !FabricLoader.getInstance().isModLoaded("sodium") || isHooked()) return;
        warned = true;
        String sodium = FabricLoader.getInstance().getModContainer("sodium")
            .map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("unknown");
        Component link = Component.translatable("xtoxray.sodium.report").withStyle(style -> style
            .withClickEvent(new ClickEvent.OpenUrl(URI.create(XtoXray.ISSUES_URL))).withColor(0x55AAFF).withUnderlined(true));
        client.player.sendSystemMessage(Component.translatable("xtoxray.sodium.broken", sodium)
            .withStyle(ChatFormatting.RED).append(" ").append(link));
    }
}
