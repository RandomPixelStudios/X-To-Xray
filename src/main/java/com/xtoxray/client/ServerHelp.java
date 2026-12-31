package com.xtoxray.client;

import java.net.URI;
import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

/** Explains in chat what "server side" means and how to install it. */
final class ServerHelp {
    private static final String MOD = "https://modrinth.com/mod/x-to-xray";
    private static final String FABRIC_API = "https://modrinth.com/mod/fabric-api";
    private static final String FABRIC_SERVER = "https://fabricmc.net/use/server/";
    private static final String SERVER_PLUGIN = "https://hangar.papermc.io/RandomPixxelStudios/XToXray-Serverside";

    private ServerHelp() {
    }

    static void show(LocalPlayer player) {
        player.sendSystemMessage(Component.translatable("xtoxray.server_missing").withStyle(ChatFormatting.RED));
        player.sendSystemMessage(Component.translatable("xtoxray.server_help.what").withStyle(ChatFormatting.GRAY));
        player.sendSystemMessage(Component.translatable("xtoxray.server_help.own").withStyle(ChatFormatting.YELLOW));
        player.sendSystemMessage(Component.translatable("xtoxray.server_help.step1", link("Fabric", FABRIC_SERVER), link("X To Xray", MOD), link("Fabric API", FABRIC_API)));
        player.sendSystemMessage(Component.translatable("xtoxray.server_help.step2", link("Server Plugin", SERVER_PLUGIN)));
        player.sendSystemMessage(Component.translatable("xtoxray.server_help.step3"));
        player.sendSystemMessage(Component.translatable("xtoxray.server_help.other").withStyle(ChatFormatting.YELLOW));
    }

    private static Component link(String name, String url) {
        return Component.literal("[" + name + "]").withStyle(style -> style.withColor(ChatFormatting.AQUA).withUnderlined(true)
            .withClickEvent(new ClickEvent.OpenUrl(URI.create(url))).withHoverEvent(new HoverEvent.ShowText(Component.literal(url))));
    }
}
