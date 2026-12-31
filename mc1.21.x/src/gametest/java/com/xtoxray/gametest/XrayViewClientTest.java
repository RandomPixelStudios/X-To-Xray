package com.xtoxray.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.xtoxray.XrayState;
import com.xtoxray.client.XrayController;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Pictures of an ore below the ground without and with Xray. */
public class XrayViewClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("fill -3 -62 4 3 -62 8 minecraft:diamond_ore");
            world.getServer().runCommand("tp @a 0.5 -60 0.5 0 35");
            context.waitTicks(60);
            context.takeScreenshot("20-xray-off");
            context.getInput().pressKey(InputConstants.KEY_X);
            context.waitTicks(60);
            if (!context.computeOnClient(client -> XrayState.getInstance().isActive())) throw new AssertionError("Xray is off");
            context.takeScreenshot("21-xray-on");
            context.runOnClient(client -> XrayController.disable(client, false));
            context.waitTicks(40);
            context.takeScreenshot("22-xray-off-again");
        }
    }
}
