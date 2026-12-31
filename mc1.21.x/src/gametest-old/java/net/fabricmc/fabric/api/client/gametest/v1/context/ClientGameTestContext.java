package net.fabricmc.fabric.api.client.gametest.v1.context;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** The parts of Fabric's test API that the tests use, for versions that do not have it. Runs on its own thread. */
public final class ClientGameTestContext {
    public interface Action<E extends Throwable> {
        void run(Minecraft client) throws E;
    }

    public interface Compute<T, E extends Throwable> {
        T run(Minecraft client) throws E;
    }

    public static final AtomicInteger TICKS = new AtomicInteger();
    private int pictures;

    public void waitTicks(int ticks) {
        int end = TICKS.get() + ticks;
        long limit = System.nanoTime() + 60_000_000_000L;
        while (TICKS.get() < end) {
            if (System.nanoTime() > limit) throw new AssertionError("The game does not tick");
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    public <E extends Throwable> void runOnClient(Action<E> action) {
        computeOnClient(client -> {
            action.run(client);
            return null;
        });
    }

    public <T, E extends Throwable> T computeOnClient(Compute<T, E> action) {
        Minecraft client = Minecraft.getInstance();
        return client.submit(() -> {
            try {
                return action.run(client);
            } catch (Throwable e) {
                throw new IllegalStateException(e);
            }
        }).join();
    }

    public void takeScreenshot(String name) {
        waitTicks(2);
        String file = String.format("%04d_%s.png", pictures++, name);
        runOnClient(client -> Screenshot.grab(client.gameDirectory, file, client.getMainRenderTarget(), message -> { }));
        waitTicks(2);
    }

    public ClientGameTestContext getInput() {
        return this;
    }

    /** The same call as from GLFW. */
    public void pressKey(int key) {
        runOnClient(client -> {
            client.keyboardHandler.keyPress(client.getWindow().getWindow(), key, 0, 1, 0);
            client.keyboardHandler.keyPress(client.getWindow().getWindow(), key, 0, 0, 0);
        });
        waitTicks(1);
    }

    public void holdKey(Function<Options, KeyMapping> key) {
        runOnClient(client -> {
            client.mouseHandler.grabMouse();
            KeyMapping.set(InputConstants.getKey(key.apply(client.options).saveString()), true);
        });
    }

    public void releaseKey(Function<Options, KeyMapping> key) {
        runOnClient(client -> KeyMapping.set(InputConstants.getKey(key.apply(client.options).saveString()), false));
    }

    public ClientGameTestContext worldBuilder() {
        return this;
    }

    public TestSingleplayerContext create() {
        runOnClient(client -> {
            LevelSettings settings = new LevelSettings("Test", GameType.CREATIVE, false, Difficulty.EASY, true, rules(), WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("test" + System.nanoTime(), settings, new WorldOptions(1, false, false),
                //#if >=1.21.2
                //$ registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                //#else
                //$ registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
                //#endif
                client.screen);
        });
        for (int i = 0; i < 1200 && !computeOnClient(client -> client.player != null && client.screen == null); i++) waitTicks(1);
        waitTicks(20);
        TestSingleplayerContext world = new TestSingleplayerContext(this);
        world.runCommand("gamerule doDaylightCycle false");
        world.runCommand("gamerule doMobSpawning false");
        return world;
    }

    private static GameRules rules() {
        //#if >=1.21.2
        //$ return new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures());
        //#else
        //$ return new GameRules();
        //#endif
    }
}
