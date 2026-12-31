package com.xtoxray.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.xtoxray.XrayState;
import com.xtoxray.client.ScreenSwitcher;
import com.xtoxray.client.gui.HudEditorScreen;
import com.xtoxray.client.gui.ToolSettingsScreen;
import com.xtoxray.client.gui.XrayConfigScreen;
import com.xtoxray.client.tools.HudLayout;
import com.xtoxray.client.tools.ToolsController;
import com.xtoxray.tools.Tool;
import com.xtoxray.tools.ToolSettings;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;

/** Toggles every tool in the list of the config screen and checks in a world that the tools do something. */
public class MoreToolsClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        if (System.getenv("XTOXRAY_SCREENSHOTS") != null || System.getenv("XTOXRAY_TOOL_IMAGES") != null) return; // that run only takes pictures
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(20);
            XrayConfigScreen screen = context.computeOnClient(client -> {
                XrayConfigScreen created = new XrayConfigScreen();
                ScreenSwitcher.open(created);
                return created;
            });
            context.waitTicks(5);
            context.takeScreenshot("3-more-tools-off");
            context.runOnClient(client -> {
                for (Tool tool : Tool.values()) click(screen, tool);
            });
            context.waitTicks(5);
            context.takeScreenshot("4-more-tools-on");
            context.runOnClient(client -> screen.onClose());
            context.waitTicks(5);
            context.runOnClient(client -> {
                for (Tool tool : Tool.values()) check(XrayState.getInstance().getTools().isEnabled(tool), tool + " was not switched on");
                check(client.player.hasEffect(MobEffects.NIGHT_VISION), "Fullbright has no effect");
            });

            command(world, "time set noon");
            command(world, "gamemode survival @a");
            command(world, "tp @a 0.5 -60 0.5 0 40");
            command(world, "setblock 5 -62 5 minecraft:diamond_ore"); // below the ground
            command(world, "setblock -5 -62 5 minecraft:chest");
            command(world, "summon minecraft:husk 0 -60 12 {NoAI:1b,Silent:1b}");
            command(world, "summon minecraft:pig 3 -60 12 {NoAI:1b,Silent:1b}");
            command(world, "item replace entity @a hotbar.0 with minecraft:dirt");
            command(world, "item replace entity @a hotbar.3 with minecraft:iron_pickaxe[damage=230]");
            context.waitTicks(50);
            context.takeScreenshot("5-tools-in-world");
            context.runOnClient(client -> {
                String state = ToolsController.debugState();
                check(state.contains("ores=2 "), "Ore Finder (ore and chest are whitelisted): " + state);
                check(state.contains("storage=1 "), "Storage Finder: " + state);
                boolean husk = false;
                for (Entity entity : client.level.entitiesForRendering()) {
                    if (entity instanceof Enemy) husk |= client.shouldEntityAppearGlowing(entity);
                    if (entity instanceof Animal) check(!client.shouldEntityAppearGlowing(entity), "Animals are off by default");
                }
                check(husk, "Mob Radar does not mark the husk");
            });

            menu(context);
            newTools(context, world);
            oreTools(context, world);

            // Mine an ore with the pickaxe in slot 3.
            //#if >=1.21.5
            context.runOnClient(client -> client.player.getInventory().setSelectedSlot(3));
            //#else
            //$ context.runOnClient(client -> client.player.getInventory().selected = 3);
            //#endif
            command(world, "setblock 0 -60 2 minecraft:diamond_ore");
            context.waitTicks(5);
            context.getInput().holdKey(options -> options.keyAttack);
            context.waitTicks(30);
            context.getInput().releaseKey(options -> options.keyAttack);
            context.waitTicks(15);
            check(!context.computeOnClient(client -> ToolsController.debugState()).contains("mined=0 "), "Mining Stats counted nothing");

            editHud(context);

            world.getServer().runCommand("execute as @a run damage @s 15");
            context.waitTicks(5);
            check(context.computeOnClient(client -> ToolsController.debugState()).contains("lowHealth=true"), "Health Alert");
            context.takeScreenshot("7-health-warning");
            command(world, "execute as @a at @s run tp @s ~40 ~ ~");
            context.waitTicks(5);
            command(world, "kill @a");
            context.waitTicks(10);
            context.runOnClient(client -> client.player.respawn());
            context.waitTicks(20);
            context.runOnClient(client -> client.player.setYRot(-90));
            context.waitTicks(5);
            check(context.computeOnClient(client -> ToolsController.debugState()).contains("death=true"), "Death Marker");
            context.takeScreenshot("8-death-marker");

            context.runOnClient(client -> XrayState.getInstance().setTools(new ToolSettings()));
            context.waitTicks(3);
            check(!context.computeOnClient(client -> client.player.hasEffect(MobEffects.NIGHT_VISION)), "Fullbright stays on");
        }
    }

    /** Drags, scales and resets elements in the HUD editor with real screen events. */
    private static void editHud(ClientGameTestContext context) {
        HudEditorScreen editor = context.computeOnClient(client -> {
            HudEditorScreen created = new HudEditorScreen(null, XrayState.getInstance().getTools(), null);
            ScreenSwitcher.open(created);
            return created;
        });
        context.waitTicks(3);
        context.runOnClient(client -> {
            drag(editor, Tool.INFO_HUD, editor.width, editor.height);
            HudLayout.Element moved = element(editor, Tool.INFO_HUD);
            check(moved.x() + moved.width() == editor.width && moved.y() + moved.height() == editor.height, "Not in the corner: " + moved);
            drag(editor, Tool.ORE_FINDER, editor.width - 260, 80);
            HudLayout.Element ore = element(editor, Tool.ORE_FINDER);
            for (int i = 0; i < 10; i++) editor.mouseScrolled(ore.x() + ore.width() / 2.0, ore.y() + ore.height() / 2.0, 0, 1);
            HudLayout.Element big = element(editor, Tool.ORE_FINDER);
            check(Math.abs(big.width() - 2 * ore.width()) <= 1, "Not twice as big: " + ore + " -> " + big);
            drag(editor, Tool.MINING_STATS, 200, 60);
            HudLayout.Element clock = element(editor, Tool.MINING_STATS);
            editor.mouseClicked(mouse(clock.x() + 2, clock.y() + 2, InputConstants.MOUSE_BUTTON_RIGHT), false);
            check(!HudLayout.isMoved(XrayState.getInstance().getTools(), Tool.MINING_STATS), "Right click does not reset");
        });
        context.waitTicks(3);
        context.takeScreenshot("9-hud-editor");
        context.runOnClient(client -> client.setScreen(null));
        context.waitTicks(3);
        context.takeScreenshot("10-hud-moved");
        context.runOnClient(client -> ScreenSwitcher.open(new ToolSettingsScreen(null, Tool.INFO_HUD, new ToolSettings())));
        context.waitTicks(3);
        context.takeScreenshot("11-hud-tool-settings");
        context.runOnClient(client -> client.setScreen(null));
    }

    private static void setTool(ClientGameTestContext context, Tool tool, String setting, int value) {
        context.runOnClient(client -> XrayState.getInstance().getTools().set(tool, setting, value));
    }

    /** Presses a button of the open screen by its (English) text. */
    private static void press(ClientGameTestContext context, String text) {
        context.runOnClient(client -> {
            for (var child : client.screen.children()) {
                if (child instanceof AbstractWidget widget && widget.active && widget.getMessage().getString().equals(text)) {
                    //#if >=1.21.9
                    client.screen.mouseClicked(mouse(widget.getX() + 5, widget.getY() + 5, InputConstants.MOUSE_BUTTON_LEFT), false);
                    //#else
                    //$ client.screen.mouseClicked(widget.getX() + 5, widget.getY() + 5, InputConstants.MOUSE_BUTTON_LEFT);
                    //#endif
                    return;
                }
            }
            throw new AssertionError("No button \"" + text + "\" in " + client.screen);
        });
        context.waitTicks(2);
    }

    /** Switches Xray in the list, and uses the profiles of Xray and of a tool with real clicks. */
    private static void menu(ClientGameTestContext context) {
        context.runOnClient(client -> ScreenSwitcher.open(new XrayConfigScreen()));
        context.waitTicks(3);
        press(context, "OFF"); // the first one is Xray, all others are on
        press(context, "Configure");
        press(context, "Profile: Default");
        press(context, "Copy");
        context.takeScreenshot("4b-profiles");
        press(context, "Back");
        press(context, "Back");
        press(context, "Done");
        context.runOnClient(client -> {
            check(XrayState.getInstance().isActive(), "Xray was not switched on in the list");
            check(XrayState.getInstance().getActiveProfile().equals("Default copy"), "Xray profile: " + XrayState.getInstance().getActiveProfile());
            XrayConfigScreen screen = new XrayConfigScreen();
            ScreenSwitcher.open(screen);
        });
        context.waitTicks(3);
        press(context, "ON");
        press(context, "Configure");
        press(context, "Profile: Default copy");
        press(context, "Delete");
        context.waitTicks(25); // the buttons of the question are locked for a moment
        press(context, "Yes");
        press(context, "Back");
        press(context, "Back");
        press(context, "Done");
        check(!context.computeOnClient(client -> XrayState.getInstance().isActive()), "Xray was not switched off in the list");
        check(context.computeOnClient(client -> XrayState.getInstance().getActiveProfile()).equals("Default"), "Xray profile was not deleted");

        ToolSettings settings = new ToolSettings();
        settings.set(Tool.TUNNEL_PLANNER, "veins", 5);
        context.runOnClient(client -> ScreenSwitcher.open(new ToolSettingsScreen(null, Tool.TUNNEL_PLANNER, settings)));
        context.waitTicks(3);
        context.takeScreenshot("4c-tunnel-settings");
        press(context, "Profile: Default");
        press(context, "New");
        press(context, "Back");
        check(settings.activeProfile(Tool.TUNNEL_PLANNER).equals("Profile"), "The tool has no new profile");
        check(settings.get(Tool.TUNNEL_PLANNER, "veins") == 3, "A new profile starts with the defaults");
        check(settings.activeProfile(Tool.ORE_COMPASS).equals("Default"), "Profiles of other tools changed");
        press(context, "Profile: Profile");
        press(context, "Default");
        check(settings.get(Tool.TUNNEL_PLANNER, "veins") == 5, "The first profile lost its values");
        context.runOnClient(client -> client.setScreen(null));
        context.waitTicks(3);
    }

    private static void oreTools(ClientGameTestContext context, TestSingleplayerContext world) {
        // The diamond ore below the ground is the only ore.
        context.waitTicks(60);
        checkState(context, "compass=DIAMOND", "Ore Compass");
        checkState(context, "plan=1 ", "Tunnel Planner");
        checkState(context, "DEPTH_PROFILE", "Depth Profile");
        // The planner only goes to the ores that are chosen.
        setTool(context, Tool.TUNNEL_PLANNER, "ore_diamond", 0);
        setTool(context, Tool.ORE_COMPASS, "ore_diamond", 0);
        context.waitTicks(30);
        checkState(context, "plan=0 ", "Tunnel Planner without diamonds");
        checkState(context, "compass=null", "Ore Compass without diamonds");
        setTool(context, Tool.TUNNEL_PLANNER, "ore_diamond", 1);
        setTool(context, Tool.ORE_COMPASS, "ore_diamond", 1);
        context.waitTicks(30);
        checkState(context, "plan=1 ", "Tunnel Planner with diamonds again");
        context.takeScreenshot("5d-ore-tools");

        // A vein right in front of the player.
        command(world, "fill 0 -60 3 1 -59 3 minecraft:iron_ore");
        command(world, "tp @a 0.5 -60 0.5 0 20");
        context.waitTicks(8);
        checkState(context, "scanned=4 ", "Vein Scanner");
        command(world, "fill 0 -60 3 1 -59 3 minecraft:air");

        // An ore behind a wall of lava: the tunnel has to go around it.
        command(world, "fill 20 -60 -10 44 -50 10 minecraft:stone");
        command(world, "fill 32 -60 -4 32 -56 4 minecraft:lava");
        command(world, "setblock 38 -60 0 minecraft:diamond_ore");
        command(world, "setblock 5 -62 5 minecraft:dirt");
        command(world, "tp @a 26.5 -60 0.5 -90 0");
        command(world, "fill 26 -60 0 26 -59 0 minecraft:air");
        context.waitTicks(110);
        checkState(context, "plan=1 ", "Tunnel Planner behind lava");
        context.runOnClient(client -> {
            List<Vec3> plan = ToolsController.debugPlan();
            check(plan.getLast().x > 34, "The tunnel does not reach the ore: " + plan);
            for (Vec3 point : plan) {
                BlockPos feet = BlockPos.containing(point);
                for (BlockPos pos : List.of(feet, feet.above())) {
                    for (Direction direction : Direction.values()) {
                        check(!client.level.getFluidState(pos.relative(direction)).is(FluidTags.LAVA), "The tunnel touches lava at " + pos);
                    }
                }
            }
        });
        command(world, "fill 20 -60 -10 44 -50 10 minecraft:air");

        // Walk past an ore in a dark tunnel.
        command(world, "fill -21 -60 -40 -15 -55 -10 minecraft:stone");
        command(world, "fill -18 -59 -39 -18 -58 -11 minecraft:cave_air");
        command(world, "setblock -20 -58 -35 minecraft:gold_ore");
        command(world, "tp @a -17.5 -59 -34.5 0 0");
        context.waitTicks(30);
        checkState(context, "missed=0 ", "Missed Ores: too early");
        command(world, "tp @a -17.5 -59 -15 0 0");
        context.waitTicks(10);
        checkState(context, "missed=1 ", "Missed Ores");
        command(world, "fill -21 -60 -40 -15 -55 -10 minecraft:air");
        context.waitTicks(5);
        checkState(context, "missed=0 ", "Missed Ores: a mined ore is not missed");

        command(world, "gamemode creative @a");
        command(world, "tp @a 0.5 -60 0.5 0 40");
        context.runOnClient(client -> ToolsController.debugQuest("DIAMOND"));
        for (int i = 0; i < 3; i++) {
            checkState(context, "streak=0", "Mining Quests: too early");
            command(world, "setblock 0 -60 3 minecraft:diamond_ore");
            context.waitTicks(6);
            context.runOnClient(client -> client.gameMode.startDestroyBlock(new BlockPos(0, -60, 3), Direction.NORTH));
            context.waitTicks(6);
        }
        checkState(context, "streak=1", "Mining Quests");
        command(world, "gamemode survival @a");
        command(world, "kill @e[type=minecraft:item]");
        context.waitTicks(5);
    }

    private static void newTools(ClientGameTestContext context, TestSingleplayerContext world) {
        command(world, "setblock 3 -62 -4 minecraft:lava"); // below the grass
        command(world, "tp @a 0.5 -60 0.5 0 40");
        context.waitTicks(15);
        checkState(context, "lava=1 ", "Lava Finder");
        checkState(context, "INVENTORY_HUD", "Inventory HUD");
        command(world, "setblock 3 -62 -4 minecraft:dirt");

        context.runOnClient(client -> client.player.setXRot(4)); // at the husk
        context.waitTicks(3);
        checkState(context, "MOB_HEALTH", "Mob Health");

        command(world, "summon minecraft:item 6 -60 6 {Item:{id:\"minecraft:diamond\",count:3},PickupDelay:32767}");
        command(world, "summon minecraft:creeper 0 -60 -6 {NoAI:1b,Silent:1b}");
        context.waitTicks(10);
        checkState(context, "creeper=true", "Creeper Alert");
        context.takeScreenshot("5b-new-tools");
        context.runOnClient(client -> {
            boolean marked = false;
            for (Entity entity : client.level.entitiesForRendering()) {
                if (entity instanceof ItemEntity) marked |= client.shouldEntityAppearGlowing(entity);
            }
            check(marked, "Item Finder does not mark the diamonds");
        });
        command(world, "kill @e[type=minecraft:creeper]");
        command(world, "kill @e[type=minecraft:item]");

        command(world, "tp @a 0.5 -60 0.5 0 40");
        context.waitTicks(5);
    }

    private static void checkState(ClientGameTestContext context, String part, String tool) {
        String state = context.computeOnClient(client -> ToolsController.debugState());
        check(state.contains(part), tool + ": " + state);
    }

    private static void command(TestSingleplayerContext world, String command) {
        world.getServer().runCommand(command);
    }

    private static HudLayout.Element element(HudEditorScreen editor, Tool tool) {
        return editor.elements().stream().filter(e -> e.tool() == tool).findFirst().orElseThrow();
    }

    /** Grabs the element at its top left corner. */
    private static void drag(HudEditorScreen editor, Tool tool, int x, int y) {
        HudLayout.Element e = element(editor, tool);
        editor.mouseClicked(mouse(e.x(), e.y(), InputConstants.MOUSE_BUTTON_LEFT), false);
        editor.mouseDragged(mouse(x, y, InputConstants.MOUSE_BUTTON_LEFT), x - e.x(), y - e.y());
        editor.mouseReleased(mouse(x, y, InputConstants.MOUSE_BUTTON_LEFT));
    }

    private static MouseButtonEvent mouse(double x, double y, int button) {
        return new MouseButtonEvent(x, y, new MouseButtonInfo(button, 0));
    }

    /** Scrolls to the tool's card and clicks its on/off button with the mouse events the game would send. */
    private static void click(XrayConfigScreen screen, Tool tool) {
        for (int i = 0; i < 150; i++) screen.mouseScrolled(screen.width - 50, 60, 0, 1);
        for (int i = 0; i < 150 && screen.toolToggle(tool) == null; i++) screen.mouseScrolled(screen.width - 50, 60, 0, -1);
        AbstractWidget button = screen.toolToggle(tool);
        check(button != null, "No card for " + tool);
        screen.mouseClicked(mouse(button.getX() + 5, button.getY() + 5, InputConstants.MOUSE_BUTTON_LEFT), false);
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
