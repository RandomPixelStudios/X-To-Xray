package com.xtoxray.gametest;

import com.xtoxray.XrayState;
import com.xtoxray.client.ScreenSwitcher;
import com.xtoxray.client.XrayController;
import com.xtoxray.client.gui.HudEditorScreen;
import com.xtoxray.client.gui.ToolSettingsScreen;
import com.xtoxray.client.gui.XrayConfigScreen;
import com.xtoxray.tools.Tool;
import com.xtoxray.tools.Tool.Setting;
import com.xtoxray.tools.ToolSettings;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.impl.client.gametest.util.WindowHooks;

/**
 * Takes the "More Tools" screenshots for the mod page.
 * Only runs when the environment variable XTOXRAY_SCREENSHOTS names the output folder.
 */
public class ScreenshotsClientTest implements FabricClientGameTest {
    private static final int WIDTH = 1920, HEIGHT = 1080;

    @Override
    public void runTest(ClientGameTestContext context) {
        String out = System.getenv("XTOXRAY_SCREENSHOTS");
        if (out == null || out.isBlank()) return;
        Path dir = Path.of(out);
        context.runOnClient(client -> {
            XrayState.getInstance().setShowPromotions(false);
            ((WindowHooks) (Object) client.getWindow()).fabric_resize(WIDTH, HEIGHT);
        });
        try (TestSingleplayerContext world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
                s.setWorldType(s.getNormalPresetList().get(0));
                s.setSeed("xtoxray");
            }).create()) {
            world.getServer().runCommand("time set 3000");
            world.getServer().runCommand("gamemode creative @a");
            for (String s : List.of("head with minecraft:diamond_helmet[damage=60]", "chest with minecraft:diamond_chestplate[damage=300]",
                "legs with minecraft:diamond_leggings[damage=150]", "feet with minecraft:diamond_boots[damage=20]")) {
                world.getServer().runCommand("item replace entity @a armor." + s);
            }
            world.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_pickaxe[damage=500]");
            world.getServer().runCommand("effect give @a minecraft:speed 180 1");
            world.getServer().runCommand("effect give @a minecraft:haste 95");
            context.runOnClient(client -> {
                ToolSettings tools = new ToolSettings();
                for (Tool tool : List.of(Tool.ORE_FINDER, Tool.INFO_HUD, Tool.INVENTORY_HUD, Tool.MINING_STATS)) tools.setEnabled(tool, true);
                tools.set(Tool.INFO_HUD, "fps", 0);
                XrayState.getInstance().setTools(tools);
                client.player.setXRot(12);
                client.options.guiScale().set(3);
                client.resizeGui();
            });
            context.waitTicks(200);
            shot(context, dir, "2-hud");

            context.runOnClient(client -> {
                XrayConfigScreen screen = new XrayConfigScreen();
                ScreenSwitcher.open(screen);
            });
            shot(context, dir, "1-more-tools");
            context.getInput().setCursorPos(0, 0);
            shot(context, dir, "1-more-tools-no-tooltip");
            for (int page = 2; page <= 4; page++) {
                context.getInput().setCursorPos(WIDTH / 2.0, HEIGHT / 2.0);
                for (int i = 0; i < 6; i++) context.getInput().scroll(-1);
                context.waitTick();
                context.getInput().setCursorPos(0, 0);
                shot(context, dir, "1-more-tools-page-" + page);
            }

            // Closing the config screen saves its own copy of the settings, so get them only afterwards.
            context.runOnClient(client -> client.gui.setScreen(null));
            ToolSettings tools = context.computeOnClient(client -> XrayState.getInstance().getTools());
            context.runOnClient(client -> {
                place(tools, Tool.INFO_HUD, 10000, 0, 150);
                place(tools, Tool.INVENTORY_HUD, 10000, 10000, 125);
                place(tools, Tool.ORE_FINDER, 5000, 0, 125);
                ScreenSwitcher.open(new HudEditorScreen(null, tools, Tool.INFO_HUD));
            });
            shot(context, dir, "3-hud-editor");
            context.runOnClient(client -> client.gui.setScreen(null));
            shot(context, dir, "4-hud-moved");
            context.runOnClient(client -> ScreenSwitcher.open(new ToolSettingsScreen(null, Tool.INFO_HUD, tools)));
            shot(context, dir, "5-tool-settings");
            for (Tool tool : Tool.values()) {
                if (tool.settings.isEmpty()) continue;
                context.runOnClient(client -> ScreenSwitcher.open(new ToolSettingsScreen(null, tool, tools)));
                shot(context, dir.resolve("settings"), tool.id);
            }
            context.runOnClient(client -> client.gui.setScreen(null));
            world.getServer().runCommand("gamemode spectator @a");
            world.getServer().runCommand("execute as @a at @s run tp @s ~ 20 ~ 0 15");
            context.waitTicks(20);
            context.runOnClient(XrayController::enable);
            context.waitTicks(230); // until the chat message has faded
            shot(context, dir, "6-hud-with-xray");
        }
    }

    private static void place(ToolSettings tools, Tool tool, int x, int y, int scale) {
        tools.set(tool, Setting.HUD_X, x);
        tools.set(tool, Setting.HUD_Y, y);
        tools.set(tool, Setting.HUD_SCALE, scale);
    }

    private static void shot(ClientGameTestContext context, Path dir, String name) {
        context.waitTicks(5);
        context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir));
    }
}
