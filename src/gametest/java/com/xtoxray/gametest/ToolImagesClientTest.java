package com.xtoxray.gametest;

import com.xtoxray.XrayState;
import com.xtoxray.client.XrayController;
import com.xtoxray.client.tools.ToolsController;
import com.xtoxray.tools.Tool;
import com.xtoxray.tools.Tool.Setting;
import com.xtoxray.tools.ToolSettings;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.impl.client.gametest.util.WindowHooks;
import net.minecraft.client.CloudStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.ChatVisiblity;

/**
 * Takes the raw pictures for the list of the config screen (textures/gui/tools, cropped and scaled afterwards).
 * Only runs when the environment variable XTOXRAY_TOOL_IMAGES names the output folder. XTOXRAY_TOOL_IMAGES_PART can be
 * "menu", "village", "mine" or "ores" to take only some of them, so several games can work at the same time.
 */
public class ToolImagesClientTest implements FabricClientGameTest {
    // Views of the plains village of this seed.
    private static final String SUNSET = "253 92 896 90 12";
    private static final String VILLAGE = "208 86 941 180 12";
    private static final String TUNNEL = "208.5 14.3 888 0 4";

    private ClientGameTestContext context;
    private TestSingleplayerContext world;
    private Path dir;

    @Override
    public void runTest(ClientGameTestContext context) {
        String out = System.getenv("XTOXRAY_TOOL_IMAGES");
        if (out == null || out.isBlank()) return;
        this.context = context;
        this.dir = Path.of(out);
        context.runOnClient(client -> {
            XrayState.getInstance().setShowPromotions(false);
            ((WindowHooks) (Object) client.getWindow()).fabric_resize(1280, 720);
        });
        try (TestSingleplayerContext created = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(s -> {
                s.setWorldType(s.getNormalPresetList().get(0));
                s.setSeed("xtoxray");
            }).create()) {
            world = created;
            context.runOnClient(client -> {
                client.options.chatVisibility().set(ChatVisiblity.HIDDEN);
                client.options.cloudStatus().set(CloudStatus.FANCY);
                client.options.renderDistance().set(16);
                client.options.bobView().set(false);
                client.options.guiScale().set(2);
                client.resizeGui();
            });
            command("gamemode spectator @a");
            view("12300", VILLAGE, 200);
            String part = System.getenv("XTOXRAY_TOOL_IMAGES_PART");
            if (part == null || part.equals("village")) {
                hudImages();
                buildCabin();
                villageImages();
            }
            if (part == null || part.equals("menu")) menuImages();
            if (part == null || part.equals("mine") || part.equals("ores")) buildTunnel();
            if (part == null || part.equals("ores")) oreToolImages();
            if (part == null || part.equals("mine")) tunnelImages();
        }
    }

    /** Xray itself, and a bug. */
    private void menuImages() {
        only(null);
        view("6000", "208 80 930 180 25", 100);
        context.runOnClient(client -> client.gui.hud.toggle());
        shot("xray-off");
        context.runOnClient(XrayController::enable);
        context.waitTicks(100);
        shot("xray-on");
        context.runOnClient(client -> XrayController.disable(client, false));
        command("summon minecraft:spider 208.5 71 937.6 {NoAI:1b,Silent:1b,Rotation:[25f,0f],Tags:[\"radar\"]}");
        view("2000", "208.5 70.6 941 180 14", 80);
        shot("bug_report");
        command("kill @e[tag=radar]");
        context.runOnClient(client -> client.gui.hud.toggle());
    }

    private void hudImages() {
        gui(3);
        view("12300", SUNSET, 80);
        hud(Tool.INFO_HUD, 300);
        view("1500", "253 92 896 90 12", 60);
        String[] items = {"diamond 23", "iron_ingot 64", "gold_ingot 31", "emerald 12", "", "ender_pearl 9", "golden_apple 4", "", "torch 64",
            "cobblestone 64", "cobblestone 64", "oak_log 48", "", "redstone 57", "lapis_lazuli 22", "", "coal 64", "cooked_beef 36",
            "arrow 64", "", "bow", "water_bucket", "lava_bucket", "", "obsidian 14", "crafting_table", "white_bed"};
        for (int i = 0; i < items.length; i++) {
            if (!items[i].isEmpty()) command("item replace entity @a inventory." + i + " with minecraft:" + items[i]);
        }
        hud(Tool.INVENTORY_HUD, 200);
        command("clear @a");
    }

    private void villageImages() {
        gui(3);
        only(Tool.DEATH_POINT);
        view("12300", "229 82 893 0 0", 10);
        command("kill @a");
        context.waitTicks(10);
        context.runOnClient(client -> client.player.respawn());
        context.waitTicks(10);
        command("gamemode spectator @a");
        view("12300", "252 87 897 95 0", 100);
        shot("death_point");

        // The lamp post and the tall grass hide too much.
        for (String s : List.of("#minecraft:logs", "#minecraft:fences", "minecraft:wall_torch", "minecraft:short_grass", "minecraft:tall_grass")) {
            command("fill 190 71 932 222 77 945 minecraft:air replace " + s);
            command("fill 206 71 912 222 77 931 minecraft:air replace " + s);
        }
        // An iron golem in front of the village.
        command("gamemode survival @a");
        command("summon minecraft:iron_golem 208.5 71 936 {NoAI:1b,Silent:1b,Health:68f,Rotation:[0f,0f],Tags:[\"radar\"]}");
        view("2000", "208.5 71 941 180 -6", 20);
        only(Tool.MOB_HEALTH);
        context.runOnClient(client -> XrayState.getInstance().getTools().set(Tool.MOB_HEALTH, Setting.HUD_SCALE, 200));
        context.waitTicks(20);
        shot("mob_health");
        command("tp @e[tag=radar] 0 -200 0");
        command("gamemode spectator @a");

        // What is left after a fight, partly behind the house.
        command("kill @e[type=minecraft:item]");
        String[] drops = {"diamond 5 205.5 933", "diamond_sword 1 208 934.5", "golden_apple 2 210.5 932", "ender_pearl 7 206.8 929", "iron_ingot 16 201 926", "emerald 9 212 928"};
        for (String drop : drops) {
            String[] d = drop.split(" ");
            command("summon minecraft:item " + d[2] + " 71.1 " + d[3] + " {Item:{id:\"minecraft:" + d[0] + "\",count:" + d[1] + "},PickupDelay:32767,Age:-32768,Tags:[\"radar\"]}");
        }
        only(Tool.ITEM_FINDER);
        view("2000", "208 73 939 170 14", 40);
        shot("item_finder");
        command("tp @e[tag=radar] 0 -200 0");

        String front = "207.5 74 939 154 6";
        for (String s : List.of("197 71 926 minecraft:chest[facing=south]", "198 71 926 minecraft:chest[facing=south]", "200 71 926 minecraft:ender_chest[facing=south]",
            "202 71 926 minecraft:barrel", "202 72 926 minecraft:barrel", "203 71 926 minecraft:barrel", "200 72 925 minecraft:purple_shulker_box",
            "199 68 929 minecraft:spawner")) {
            command("setblock " + s);
        }
        only(Tool.STORAGE_FINDER);
        view("2000", front, 60);
        shot("storage_finder");
        command("fill 197 71 925 203 72 926 minecraft:air");
        command("setblock 199 68 929 minecraft:dirt");

        gamma(1);
        for (String s : List.of("zombie 206.5 71 933 {%s,Rotation:[-25f,0f]}", "creeper 200.5 71 927 {%s,Rotation:[-25f,0f]}",
            "skeleton 197.5 71 926 {%s,Rotation:[-60f,0f],equipment:{mainhand:{id:\"minecraft:bow\",count:1}}}", "spider 200 71 921 {%s,Rotation:[-25f,0f]}",
            "enderman 194 71 924 {%s,Rotation:[-40f,0f]}", "cow 211 71 930 {%s,Rotation:[60f,0f]}", "sheep 210 71 926 {%s,Rotation:[100f,0f]}")) {
            command("summon minecraft:" + s.replace("%s", "NoAI:1b,Silent:1b,Tags:[\"radar\"]"));
        }
        only(Tool.MOB_RADAR);
        context.runOnClient(client -> XrayState.getInstance().getTools().set(Tool.MOB_RADAR, "animals", 1));
        view("13300", front, 40);
        shot("mob_radar");
        command("tp @e[tag=radar] 0 -200 0");

        gamma(0.5);
    }

    private void big(Tool tool, int scale) {
        only(tool);
        context.runOnClient(client -> center(XrayState.getInstance().getTools(), tool, scale));
    }

    private void oreToolImages() {
        gui(3);
        gamma(0.9);
        big(Tool.ORE_COMPASS, 200);
        command("tp @a 208.5 14.3 890 0 4");
        context.waitTicks(60);
        shot("ore_compass");

        only(Tool.TUNNEL_PLANNER);
        context.runOnClient(client -> XrayState.getInstance().getTools().set(Tool.TUNNEL_PLANNER, "veins", 4));
        command("tp @a 208.5 14 889 0 8");
        context.waitTicks(110);
        shot("tunnel_planner");

        big(Tool.DEPTH_PROFILE, 167);
        command("tp @a " + TUNNEL);
        context.waitTicks(60);
        shot("depth_profile");

        // Walk through the mine and look back.
        only(Tool.MISSED_ORES);
        for (int z = 888; z <= 913; z++) {
            command("tp @a 208.5 14.3 " + z + " 180 4");
            context.waitTicks(2);
        }
        context.waitTicks(20);
        shot("missed_ores");

        big(Tool.MINING_QUESTS, 200);
        command("gamemode creative @a");
        command("tp @a 208.5 14 900 0 4");
        context.waitTicks(5);
        context.runOnClient(client -> ToolsController.debugQuest("LAPIS"));
        for (int i = 0; i < 3; i++) {
            command("setblock 208 15 903 minecraft:deepslate_lapis_ore");
            context.waitTicks(5);
            context.runOnClient(client -> client.gameMode.startDestroyBlock(new BlockPos(208, 15, 903), Direction.NORTH));
            context.waitTicks(6);
        }
        command("gamemode spectator @a");
        command("tp @a " + TUNNEL);
        context.waitTicks(20);
        shot("mining_quests");

        command("item replace entity @a hotbar.0 with minecraft:iron_pickaxe[enchantments={\"minecraft:fortune\":3}]");
        context.runOnClient(client -> client.player.getInventory().setSelectedSlot(0));
        command("gamemode survival @a");
        command("setblock 210 16 896 minecraft:lantern");
        command("setblock 210 15 896 minecraft:cobbled_deepslate");
        command("fill 211 14 898 211 15 899 minecraft:deepslate_diamond_ore");
        command("tp @a 207.3 14 898.0 -90 4");
        only(Tool.VEIN_SCANNER);
        context.runOnClient(client -> {
            ToolSettings tools = XrayState.getInstance().getTools();
            tools.set(Tool.VEIN_SCANNER, Setting.HUD_SCALE, 200);
            tools.set(Tool.VEIN_SCANNER, Setting.HUD_Y, 1200);
        });
        context.waitTicks(40);
        shot("vein_scanner");

        command("clear @a");
        command("gamemode spectator @a");
        gamma(0.5);
    }

    private void tunnelImages() {
        gui(2);
        gamma(0.9);
        only(Tool.ORE_FINDER);
        view("6000", TUNNEL, 100);
        context.runOnClient(client -> {
            XrayState.getInstance().getTools().set(Tool.ORE_FINDER, "range", 24);
            center(XrayState.getInstance().getTools(), Tool.ORE_FINDER, 200);
        });
        context.waitTicks(50);
        shot("ore_finder");

        // Lava behind the walls and below the floor.
        command("fill 212 14 894 214 16 897 minecraft:lava");
        command("fill 202 15 898 204 17 900 minecraft:lava");
        command("fill 207 11 895 209 11 898 minecraft:lava");
        only(Tool.LAVA_FINDER);
        context.runOnClient(client -> XrayState.getInstance().getTools().set(Tool.LAVA_FINDER, "range", 16));
        context.waitTicks(30);
        shot("lava_finder");
        command("fill 200 10 890 216 19 905 minecraft:deepslate replace minecraft:lava");

        gui(3);
        // Real mining for the statistics.
        only(Tool.MINING_STATS);
        command("gamemode creative @a");
        command("tp @a 208.5 14 900 0 4");
        String[] ores = {"iron_ore", "iron_ore", "iron_ore", "iron_ore", "iron_ore", "iron_ore", "iron_ore", "gold_ore", "gold_ore", "gold_ore", "gold_ore", "diamond_ore", "diamond_ore"};
        BlockPos pos = new BlockPos(208, 15, 903);
        for (String ore : ores) {
            command("setblock 208 15 903 minecraft:deepslate_" + ore);
            context.waitTicks(3);
            context.runOnClient(client -> client.gameMode.startDestroyBlock(pos, Direction.NORTH));
            context.waitTicks(7);
        }
        command("gamemode spectator @a");
        command("tp @a " + TUNNEL);
        context.waitTicks(20);
        context.runOnClient(client -> center(XrayState.getInstance().getTools(), Tool.MINING_STATS, 267));
        context.waitTicks(20);
        shot("mining_stats");

        command("setblock 210 16 896 minecraft:lantern");
        command("setblock 210 15 896 minecraft:cobbled_deepslate");
        command("gamemode survival @a");
        only(Tool.CREEPER_ALERT);
        command("tp @a 208.5 14 893 0 4");
        command("summon minecraft:creeper 208.6 14 897 {NoAI:1b,Silent:1b,Tags:[\"radar\"],Rotation:[180f,0f]}");
        context.waitTicks(40);
        shot("creeper_alert");
        command("tp @e[tag=radar] 0 -200 0");
        context.waitTicks(5);

        // A creeper right in front of the player.
        only(Tool.HEALTH_WARNING);
        context.runOnClient(client -> XrayState.getInstance().getTools().set(Tool.HEALTH_WARNING, "hearts", 6));
        command("setblock 210 16 896 minecraft:air");
        command("tp @a 208.5 14 893 0 6");
        command("summon minecraft:creeper 209.4 14 896 {NoAI:1b,Silent:1b,Tags:[\"radar\"],Rotation:[180f,0f]}");
        context.waitTicks(40);
        command("execute as @a run damage @s 15");
        context.waitTicks(22);
        shot("health_warning");
        command("tp @e[tag=radar] 0 -200 0");
        command("gamemode spectator @a");

        command("fill 206 14 886 210 17 914 minecraft:air replace minecraft:lantern");
        gamma(0.5);
        view("6000", TUNNEL, 40);
        only(null);
        context.waitTicks(20);
        shot("fullbright-off");
        only(Tool.FULLBRIGHT);
        context.waitTicks(20);
        shot("fullbright-on");
    }

    /** A small house on the meadow south of the village, its front looks south. */
    private void buildCabin() {
        command("fill 195 70 923 205 70 931 minecraft:cobblestone");
        command("fill 196 71 924 204 74 930 minecraft:spruce_planks hollow");
        command("fill 197 74 925 203 74 929 minecraft:air");
        command("fill 196 71 924 204 71 930 minecraft:cobblestone replace minecraft:spruce_planks");
        command("fill 197 71 925 203 73 929 minecraft:air");
        for (int x : new int[] {196, 204}) {
            for (int z : new int[] {924, 930}) command("fill " + x + " 71 " + z + " " + x + " 74 " + z + " minecraft:stripped_oak_log");
            command("fill " + x + " 75 925 " + x + " 75 929 minecraft:spruce_planks");
            command("fill " + x + " 76 926 " + x + " 76 928 minecraft:spruce_planks");
            command("setblock " + x + " 77 927 minecraft:spruce_planks");
            command("fill " + x + " 72 926 " + x + " 73 928 minecraft:glass_pane[north=true,south=true]");
        }
        for (int i = 0; i < 4; i++) {
            command("fill 195 " + (74 + i) + " " + (931 - i) + " 205 " + (74 + i) + " " + (931 - i) + " minecraft:dark_oak_stairs[facing=north]");
            command("fill 195 " + (74 + i) + " " + (923 + i) + " 205 " + (74 + i) + " " + (923 + i) + " minecraft:dark_oak_stairs[facing=south]");
        }
        command("fill 195 78 927 205 78 927 minecraft:dark_oak_slab");
        command("fill 197 72 930 198 73 930 minecraft:glass_pane[east=true,west=true]");
        command("fill 202 72 930 203 73 930 minecraft:glass_pane[east=true,west=true]");
        command("setblock 200 71 930 minecraft:spruce_door[half=lower,facing=north]");
        command("setblock 200 72 930 minecraft:spruce_door[half=upper,facing=north]");
        command("setblock 199 73 931 minecraft:wall_torch[facing=south]");
        command("setblock 201 73 931 minecraft:wall_torch[facing=south]");
        command("setblock 200 73 927 minecraft:lantern");
        command("fill 197 71 931 198 71 931 minecraft:flowering_azalea_leaves[persistent=true]");
        command("fill 202 71 931 203 71 931 minecraft:flowering_azalea_leaves[persistent=true]");
        command("fill 200 70 931 200 70 936 minecraft:dirt_path");
    }

    /** A mine in the deepslate below the village with ore veins in and behind its walls. */
    private void buildTunnel() {
        command("tp @a 208.5 14 900 0 0");
        context.waitTicks(20);
        command("fill 196 8 882 220 24 918 minecraft:deepslate");
        command("fill 206 14 886 210 17 914 minecraft:cave_air");
        Random random = new Random(7);
        String[] rough = {"tuff", "cobbled_deepslate", "deepslate", "tuff", "deepslate"};
        for (int z = 886; z <= 914; z++) {
            for (int y = 13; y <= 18; y++) {
                for (int x : new int[] {205, 211}) {
                    if (random.nextInt(3) == 0) command("setblock " + x + " " + y + " " + z + " minecraft:" + rough[random.nextInt(rough.length)]);
                }
            }
            for (int x = 206; x <= 210; x++) {
                command("setblock " + x + " 13 " + z + " minecraft:" + (random.nextInt(3) == 0 ? "gravel" : rough[random.nextInt(rough.length)]));
            }
            for (int x : new int[] {206, 210}) {
                if (z > 890 && z % 6 != 5 && random.nextInt(4) == 0) command("setblock " + x + " 14 " + z + " minecraft:cobbled_deepslate");
                if (z % 6 != 5 && random.nextInt(3) == 0) command("setblock " + x + " 17 " + z + " minecraft:tuff");
            }
            if (random.nextInt(8) != 0) command("setblock 208 14 " + z + " minecraft:rail");
        }
        for (int z = 893; z <= 914; z += 6) {
            command("fill 206 14 " + z + " 206 16 " + z + " minecraft:oak_fence");
            command("fill 210 14 " + z + " 210 16 " + z + " minecraft:oak_fence");
            command("fill 206 17 " + z + " 210 17 " + z + " minecraft:oak_planks");
            command("setblock " + (z % 4 == 1 ? 207 : 209) + " 16 " + z + " minecraft:lantern[hanging=true]");
        }
        String[] veins = {
            "diamond_ore 211 15 897", "diamond_ore 211 14 897", "diamond_ore 211 15 898", "diamond_ore 212 14 898", "diamond_ore 212 16 899",
            "redstone_ore 205 14 896", "redstone_ore 205 15 896", "redstone_ore 204 14 897", "redstone_ore 204 15 897", "redstone_ore 205 14 897",
            "gold_ore 205 16 901", "gold_ore 204 16 902", "gold_ore 204 17 902", "gold_ore 205 16 902",
            "emerald_ore 212 17 903", "lapis_ore 211 14 905", "lapis_ore 212 14 905", "lapis_ore 212 15 906", "lapis_ore 211 15 906",
            "gold_ore 207 19 900", "gold_ore 208 19 900", "gold_ore 208 19 901", "diamond_ore 207 15 917", "diamond_ore 208 15 917", "diamond_ore 208 16 917",
            "redstone_ore 209 12 899", "redstone_ore 208 12 899", "redstone_ore 208 12 900"};
        for (String vein : veins) {
            String[] v = vein.split(" ", 2);
            command("setblock " + v[1] + " minecraft:deepslate_" + v[0]);
        }
    }

    private void view(String time, String position, int ticks) {
        command("time set " + time);
        command("tp @a " + position);
        context.waitTicks(ticks);
    }

    private void gui(int scale) {
        context.runOnClient(client -> {
            client.options.guiScale().set(scale);
            client.resizeGui();
        });
    }

    private void gamma(double gamma) {
        context.runOnClient(client -> client.options.gamma().set(gamma));
    }

    private void command(String command) {
        world.getServer().runCommand(command);
    }

    private void only(Tool tool) {
        context.runOnClient(client -> {
            ToolSettings tools = new ToolSettings();
            if (tool != null) tools.setEnabled(tool, true);
            XrayState.getInstance().setTools(tools);
        });
    }

    private static void center(ToolSettings tools, Tool tool, int scale) {
        tools.set(tool, Setting.HUD_X, 5000);
        tools.set(tool, Setting.HUD_Y, tool == Tool.ORE_FINDER ? 600 : 5000);
        tools.set(tool, Setting.HUD_SCALE, scale);
    }

    /** Only this tool's HUD element, big and in the middle. */
    private void hud(Tool tool, int scale) {
        only(tool);
        context.runOnClient(client -> {
            ToolSettings tools = XrayState.getInstance().getTools();
            center(tools, tool, scale);
            // The frame rate of the computer that takes the pictures says nothing.
            tools.set(Tool.INFO_HUD, "fps", 0);
            tools.set(Tool.INFO_HUD, "other_dimension", 1);
        });
        context.waitTicks(30);
        shot(tool.id);
    }

    private void shot(String name) {
        context.runOnClient(client -> client.gui.toastManager().clear());
        context.waitTick();
        context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir));
    }
}
