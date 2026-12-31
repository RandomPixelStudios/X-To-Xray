package com.xtoxray.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.xtoxray.ConfigManager;
import com.xtoxray.XrayState;
import com.xtoxray.XtoXray;
import com.xtoxray.client.gui.XrayConfigScreen;
import com.xtoxray.client.tools.ToolsController;
import com.xtoxray.network.HandshakeNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class XrayToggleHandler implements ClientModInitializer {
    //#if >=1.21.9
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(XtoXray.MOD_ID, "main"));
    //#else
    //$ private static final String CATEGORY = "key.category.xtoxray.main";
    //#endif
    private static final InputConstants.Key KEY_TOGGLE = InputConstants.getKey("key.keyboard.x");
    private static final KeyMapping TOGGLE_KEY = new KeyMapping("key.xtoxray.toggle", KEY_TOGGLE.getType(), KEY_TOGGLE.getValue(), CATEGORY);
    /** Opens the config screen; unbound by default. */
    private static final KeyMapping CONFIG_KEY = new KeyMapping("key.xtoxray.open_config", InputConstants.UNKNOWN.getType(), InputConstants.UNKNOWN.getValue(), CATEGORY);
    private static final String YOUTUBE = "https://www.youtube.com/@RandomPixelStudios";
    private static final String HIDE_PROMOTIONS_COMMAND = "xtoxray hidepromotions";
    /** The YouTube message is shown at most once per game start. */
    private static boolean promotionShown;

    @Override
    public void onInitializeClient() {
        // Loaded here and not in the main entrypoint: by now every mod has registered its blocks.
        ConfigManager.load();
        KeyBindingHelper.registerKeyBinding(TOGGLE_KEY);
        KeyBindingHelper.registerKeyBinding(CONFIG_KEY);
        ToolsController.register();
        ClientTickEvents.END_CLIENT_TICK.register(XrayToggleHandler::onTick);
        HandshakeNetworking.registerClient();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
            ClientCommandManager.literal("xtoxray").then(ClientCommandManager.literal("hidepromotions").executes(ctx -> {
                XrayState.getInstance().setShowPromotions(false);
                ConfigManager.save();
                ctx.getSource().sendFeedback(Component.translatable("xtoxray.promo.hidden").withStyle(ChatFormatting.GRAY));
                return 1;
            }))));
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            SodiumCheck.warnIfBroken(client);
            showPromotionOnce(client);
        });
    }

    private static void showPromotionOnce(Minecraft client) {
        if (promotionShown || client.player == null || !XrayState.getInstance().isShowPromotions()) return;
        promotionShown = true;
        Component youtube = Component.literal("[YouTube]").withStyle(style -> style
            .withClickEvent(VersionCompat.openUrl(YOUTUBE)).withColor(0xFF0000));
        Component hide = Component.translatable("xtoxray.promo.hide").withStyle(style -> style
            .withClickEvent(VersionCompat.runCommand("/" + HIDE_PROMOTIONS_COMMAND))
            .withHoverEvent(VersionCompat.showText(Component.translatable("xtoxray.promo.hide.tooltip")))
            .withColor(0x808080));
        client.player.displayClientMessage(Component.translatable("xtoxray.promo.message")
            .append(" ").append(youtube).append(" ").append(hide), false);
    }

    //#if >=1.21.9
    private static boolean consumeClick(KeyMapping mapping) {
        return mapping.consumeClick();
    }
    //#else
    //$ private static int toggleClicks;
    //$ private static int configClicks;
    //$
    //$ /** Before 1.21.9 only one of the mappings with the same key gets the click, and X is also used by the creative hotbar. */
    //$ public static void onKey(InputConstants.Key key) {
    //$     if (key.equals(InputConstants.UNKNOWN)) return;
    //$     if (key.equals(KeyBindingHelper.getBoundKeyOf(TOGGLE_KEY))) toggleClicks++;
    //$     if (key.equals(KeyBindingHelper.getBoundKeyOf(CONFIG_KEY))) configClicks++;
    //$ }
    //$
    //$ private static boolean consumeClick(KeyMapping mapping) {
    //$     if (mapping == TOGGLE_KEY) return toggleClicks > 0 && toggleClicks-- > 0;
    //$     return configClicks > 0 && configClicks-- > 0;
    //$ }
    //#endif

    private static void onTick(Minecraft client) {
        boolean inWorld = client.player != null && client.level != null;
        if (inWorld && !ServerRule.isAllowed() && XrayState.getInstance().isActive()) {
            // Xray may have been switched on in singleplayer; it must not stay on when joining a server.
            XrayController.disable(client, false);
            VersionCompat.setOverlayMessage(client, Component.translatable("xtoxray.toggle.off_server").withStyle(ChatFormatting.RED));
            ServerHelp.show(client.player);
        }
        while (consumeClick(TOGGLE_KEY)) {
            if (!inWorld) continue;
            if (!ServerRule.isAllowed()) {
                ServerHelp.show(client.player);
                continue;
            }
            XrayController.toggle(client);
        }
        while (consumeClick(CONFIG_KEY)) {
            if (VersionCompat.screen(client) == null) {
                ScreenSwitcher.open(new XrayConfigScreen());
            }
        }
        XrayController.tick(client);
        ToolsController.tick(client);
    }
}
