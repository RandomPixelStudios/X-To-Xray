package com.xtoxray.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.xtoxray.XrayState;
import com.xtoxray.client.ScreenSwitcher;
import com.xtoxray.client.ServerRule;
import com.xtoxray.client.XrayController;
import com.xtoxray.client.gui.XrayConfigScreen;
import com.xtoxray.client.tools.ToolsController;
import com.xtoxray.tools.Tool;
import com.xtoxray.tools.ToolSettings;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.util.Properties;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
//#if >=1.21.4
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
//#endif
//#if >=1.21.4
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerConnection;
//#endif
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;

/** Joins a real server with and without the server side: without it, Xray and every tool must do nothing. */
public class ServerRuleClientTest implements FabricClientGameTest {
    /** Read by {@link com.xtoxray.gametest.mixin.HandshakeNetworkingMixin}: false makes the server behave as if it did not have the mod. */
    public static volatile boolean serverHasMod = true;

    //#if >=1.21.4
    @Override
    public void runTest(ClientGameTestContext context) {
        if (System.getenv("XTOXRAY_SCREENSHOTS") != null || System.getenv("XTOXRAY_TOOL_IMAGES") != null) return;
        try (TestDedicatedServerContext server = context.worldBuilder().createServer(freePort())) {
            context.runOnClient(client -> {
                ToolSettings tools = new ToolSettings();
                for (Tool tool : Tool.values()) tools.setEnabled(tool, true);
                XrayState.getInstance().setTools(tools);
            });
            // With, without and with again: the answer of one server must not count for the next one.
            for (boolean hasMod : new boolean[] {true, false, true}) {
                serverHasMod = hasMod;
                try (TestServerConnection connection = server.connect()) {
                    join(context, server, hasMod);
                }
            }
        } finally {
            serverHasMod = true;
            context.runOnClient(client -> XrayState.getInstance().setTools(new ToolSettings()));
        }
    }

    /** Not the default port, so that other servers on this computer do not matter. */
    private static Properties freePort() {
        Properties properties = new Properties();
        try (ServerSocket socket = new ServerSocket(0)) {
            properties.setProperty("server-port", String.valueOf(socket.getLocalPort()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return properties;
    }

    private static void join(ClientGameTestContext context, TestDedicatedServerContext server, boolean allowed) {
        String where = allowed ? "Server with the mod: " : "Server without the mod: ";
        server.runCommand("gamemode survival @a");
        server.runCommand("tp @a 0.5 -60 0.5 0 4");
        server.runCommand("setblock 5 -62 5 minecraft:diamond_ore");
        server.runCommand("setblock -5 -62 5 minecraft:chest");
        server.runCommand("setblock 3 -62 -4 minecraft:lava");
        server.runCommand("kill @e[type=minecraft:husk]");
        server.runCommand("summon minecraft:husk 0 -60 12 {NoAI:1b,Silent:1b}");
        server.runCommand("summon minecraft:creeper 0 -60 -6 {NoAI:1b,Silent:1b}");
        server.runCommand("summon minecraft:item 6 -60 6 {Item:{id:\"minecraft:diamond\",count:3},PickupDelay:32767}");
        context.waitTicks(80);
        context.runOnClient(client -> {
            check(!client.hasSingleplayerServer(), "This is not a server");
            check(ServerRule.isAllowed() == allowed, where + "allowed=" + ServerRule.isAllowed());
            for (Tool tool : Tool.values()) check(ToolsController.isActive(tool) == allowed, where + tool);
            check(client.player.hasEffect(MobEffects.NIGHT_VISION) == allowed, where + "Fullbright");
            int glowing = 0;
            for (Entity entity : client.level.entitiesForRendering()) if (client.shouldEntityAppearGlowing(entity)) glowing++;
            check(glowing > 0 == allowed, where + glowing + " outlines");
            String state = ToolsController.debugState();
            System.out.println(where + state);
            check(state.contains("hud=[]") != allowed, where + state);
            for (String nothing : new String[] {"ores=0 ", "storage=0 ", "lava=0 ", "compass=null", "plan=0 ", "creeper=false"}) {
                check(state.contains(nothing) != allowed, where + state);
            }
        });
        // Xray itself, with its key and directly.
        context.getInput().pressKey(InputConstants.KEY_X);
        context.waitTicks(3);
        check(context.computeOnClient(client -> XrayState.getInstance().isActive()) == allowed, where + "Xray key");
        if (!allowed) context.takeScreenshot("14-server-help");
        context.runOnClient(client -> {
            if (!XrayState.getInstance().isActive()) XrayController.enable(client);
            check(XrayState.getInstance().isActive() == allowed, where + "Xray");
            ScreenSwitcher.open(new XrayConfigScreen());
        });
        context.waitTicks(5);
        context.takeScreenshot(allowed ? "12-server-with-mod" : "13-server-without-mod");
        context.runOnClient(client -> client.setScreen(null));
        context.waitTicks(2);
        // Dying must not leave a marker either.
        server.runCommand("kill @a");
        context.waitTicks(10);
        check(context.computeOnClient(client -> ToolsController.debugState()).contains("death=true") == allowed, where + "Death Marker");
        context.runOnClient(client -> client.player.respawn());
        context.waitTicks(10);
        server.runCommand("kill @e[type=!minecraft:player]");
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
    //#else
    //$ /** Fabric cannot start a server in tests here; this is tested with a real server instead. */
    //$ @Override
    //$ public void runTest(ClientGameTestContext context) {
    //$ }
    //#endif
}
