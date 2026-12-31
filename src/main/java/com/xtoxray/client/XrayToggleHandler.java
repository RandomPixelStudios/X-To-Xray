package com.xtoxray.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.xtoxray.ConfigManager;
import com.xtoxray.XrayState;
import com.xtoxray.XtoXray;
import com.xtoxray.client.gui.XrayConfigScreen;
import com.xtoxray.client.tools.ToolsController;
import com.xtoxray.network.HandshakeNetworking;
import java.net.URI;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;

public class XrayToggleHandler implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(XtoXray.MOD_ID, "main"));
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
        KeyMappingHelper.registerKeyMapping(TOGGLE_KEY);
        KeyMappingHelper.registerKeyMapping(CONFIG_KEY);
        ToolsController.register();
        ClientTickEvents.END_CLIENT_TICK.register(XrayToggleHandler::onTick);
        HandshakeNetworking.registerClient();
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
            ClientCommands.literal("xtoxray").then(ClientCommands.literal("hidepromotions").executes(ctx -> {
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
            .withClickEvent(new ClickEvent.OpenUrl(URI.create(YOUTUBE))).withColor(0xFF0000));
        Component hide = Component.translatable("xtoxray.promo.hide").withStyle(style -> style
            .withClickEvent(new ClickEvent.RunCommand("/" + HIDE_PROMOTIONS_COMMAND))
            .withHoverEvent(new HoverEvent.ShowText(Component.translatable("xtoxray.promo.hide.tooltip")))
            .withColor(0x808080));
        client.player.sendSystemMessage(Component.translatable("xtoxray.promo.message")
            .append(" ").append(youtube).append(" ").append(hide));
    }

    private static void onTick(Minecraft client) {
        boolean inWorld = client.player != null && client.level != null;
        if (inWorld && !ServerRule.isAllowed() && XrayState.getInstance().isActive()) {
            // Xray may have been switched on in singleplayer; it must not stay on when joining a server.
            XrayController.disable(client, false);
            VersionCompat.setOverlayMessage(client, Component.translatable("xtoxray.toggle.off_server").withStyle(ChatFormatting.RED));
            ServerHelp.show(client.player);
        }
        while (TOGGLE_KEY.consumeClick()) {
            if (!inWorld) continue;
            if (!ServerRule.isAllowed()) {
                ServerHelp.show(client.player);
                continue;
            }
            XrayController.toggle(client);
        }
        while (CONFIG_KEY.consumeClick()) {
            if (VersionCompat.screen(client) == null) {
                ScreenSwitcher.open(new XrayConfigScreen());
            }
        }
        XrayController.tick(client);
        ToolsController.tick(client);
    }
}
