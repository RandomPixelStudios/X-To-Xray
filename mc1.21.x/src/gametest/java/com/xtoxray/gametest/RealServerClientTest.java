package com.xtoxray.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.xtoxray.XrayState;
import com.xtoxray.client.ServerRule;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;

/** Joins running servers, e.g. Paper with the plugin: XTOXRAY_SERVERS=25565:true,25566:false (port:Xray allowed). */
public class RealServerClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        String servers = System.getenv("XTOXRAY_SERVERS");
        if (servers == null) return;
        for (String entry : servers.split(",")) {
            String address = "127.0.0.1:" + entry.split(":")[0];
            boolean allowed = Boolean.parseBoolean(entry.split(":")[1]);
            context.runOnClient(client -> ConnectScreen.startConnecting(new TitleScreen(), client, ServerAddress.parseString(address),
                new ServerData("Test", address, ServerData.Type.OTHER), false, null));
            for (int i = 0; i < 600 && !context.computeOnClient(client -> client.player != null && client.screen == null); i++) context.waitTicks(1);
            context.waitTicks(40);
            check(context.computeOnClient(client -> client.player != null), address + ": not joined");
            check(context.computeOnClient(client -> ServerRule.isAllowed()) == allowed, address + ": allowed is not " + allowed);
            context.getInput().pressKey(InputConstants.KEY_X);
            context.waitTicks(5);
            check(context.computeOnClient(client -> XrayState.getInstance().isActive()) == allowed, address + ": Xray is not " + allowed);
            context.takeScreenshot("30-real-server-" + allowed);
            System.out.println("Real server: " + address + " Xray=" + allowed + " as expected");
            context.runOnClient(client -> {
                client.level.disconnect(
                    //#if >=1.21.6
                    net.minecraft.network.chat.Component.empty()
                    //#endif
                );
                //#if >=1.21.6
                client.disconnect(new TitleScreen(), false);
                //#else
                //$ client.disconnect(new TitleScreen());
                //#endif
            });
            context.waitTicks(100); // servers do not like fast reconnects
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
