package net.fabricmc.fabric.api.client.gametest.v1;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.TitleScreen;

/** Runs the tests and ends the game, with exit code 1 if one failed. */
public final class OldRunner implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        if (!Boolean.getBoolean("xtoxray.test")) return;
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientGameTestContext.TICKS.incrementAndGet());
        Thread thread = new Thread(() -> {
            try {
                ClientGameTestContext context = new ClientGameTestContext();
                context.waitTicks(20);
                context.runOnClient(client -> {
                    client.options.pauseOnLostFocus = false;
                    client.options.onboardAccessibility = false;
                    client.setScreen(new TitleScreen());
                });
                context.waitTicks(40);
                for (FabricClientGameTest test : FabricLoader.getInstance().getEntrypoints("fabric-client-gametest", FabricClientGameTest.class)) test.runTest(context);
                System.out.println("ALL TESTS PASSED");
                context.runOnClient(client -> client.stop());
            } catch (Throwable e) {
                e.printStackTrace();
                Runtime.getRuntime().halt(1);
            }
        }, "Test thread");
        thread.setDaemon(true);
        thread.start();
    }
}
