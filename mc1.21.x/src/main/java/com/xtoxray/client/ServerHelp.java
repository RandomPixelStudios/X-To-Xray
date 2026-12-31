package com.xtoxray.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Explains in chat what "server side" means and how to install it. */
final class ServerHelp {
    private static final String MOD = "https://modrinth.com/mod/x-to-xray";
    private static final String FABRIC_API = "https://modrinth.com/mod/fabric-api";
    private static final String FABRIC_SERVER = "https://fabricmc.net/use/server/";
    private static final String SERVER_PLUGIN = "https://hangar.papermc.io/RandomPixxelStudios/XToXray-Serverside";

    private ServerHelp() {
    }

    static void show(LocalPlayer player) {
        player.displayClientMessage(Component.translatable("xtoxray.server_missing").withStyle(ChatFormatting.RED), false);
        player.displayClientMessage(Component.translatable("xtoxray.server_help.what").withStyle(ChatFormatting.GRAY), false);
        player.displayClientMessage(Component.translatable("xtoxray.server_help.own").withStyle(ChatFormatting.YELLOW), false);
        player.displayClientMessage(Component.translatable("xtoxray.server_help.step1", link("Fabric", FABRIC_SERVER), link("X To Xray", MOD), link("Fabric API", FABRIC_API)), false);
        player.displayClientMessage(Component.translatable("xtoxray.server_help.step2", link("Server Plugin", SERVER_PLUGIN)), false);
        player.displayClientMessage(Component.translatable("xtoxray.server_help.step3"), false);
        player.displayClientMessage(Component.translatable("xtoxray.server_help.other").withStyle(ChatFormatting.YELLOW), false);
    }

    private static Component link(String name, String url) {
        return Component.literal("[" + name + "]").withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
            .withClickEvent(VersionCompat.openUrl(url)).withHoverEvent(VersionCompat.showText(Component.literal(url))));
    }
}
