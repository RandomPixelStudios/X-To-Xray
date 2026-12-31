package com.xtoxray.gametest;

import com.xtoxray.client.XrayController;
import java.nio.file.Path;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/**
 * Records frames for a promo video: a slow camera pan underground, first without and then with Xray.
 * Only runs when the environment variable XTOXRAY_RECORD names the output folder.
 */
public class ShortRecordingClientTest implements FabricClientGameTest {
    private static final int WIDTH = 720, HEIGHT = 1280;

    @Override
    public void runTest(ClientGameTestContext context) {
        String out = System.getenv("XTOXRAY_RECORD");
        if (out == null || out.isBlank()) return;
        Path dir = Path.of(out);

        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
                s.setWorldType(s.getNormalPresetList().get(0));
                s.setSeed("xtoxray");
            }).create()) {
            context.waitTicks(60);
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("time set noon");
            world.getServer().runCommand("gamerule doDaylightCycle false");
            world.getServer().runCommand("execute as @a at @s run tp @s ~ -40 ~ 0 15");
            context.waitTicks(40);
            world.getServer().runCommand("execute as @a at @s run fill ~-2 ~-1 ~-2 ~2 ~2 ~2 minecraft:air");
            context.runOnClient(client -> {
                client.options.gamma().set(1.0);
            });
            context.waitTicks(200);

            int frame = 0;
            float yaw = 0;
            for (int i = 0; i < 75; i++, yaw += 1.2f) frame = shot(context, dir, frame, yaw);
            context.runOnClient(XrayController::enable);
            context.waitTicks(60);
            for (int i = 0; i < 150; i++, yaw += 1.2f) frame = shot(context, dir, frame, yaw);
        }
    }

    private static int shot(ClientGameTestContext context, Path dir, int frame, float yaw) {
        context.runOnClient(client -> {
            client.player.setYRot(yaw);
            client.player.setXRot(15);
            client.player.yRotO = yaw;
            client.player.xRotO = 15;
        });
        context.waitTick();
        context.takeScreenshot(TestScreenshotOptions.of(String.format("f%04d", frame))
            .disableCounterPrefix().withSize(WIDTH, HEIGHT).withDestinationDir(dir));
        return frame + 1;
    }
}
