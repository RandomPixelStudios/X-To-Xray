package net.fabricmc.fabric.api.client.gametest.v1.context;

public final class TestSingleplayerContext implements AutoCloseable {
    private final ClientGameTestContext context;

    TestSingleplayerContext(ClientGameTestContext context) {
        this.context = context;
    }

    public TestSingleplayerContext getServer() {
        return this;
    }

    public void runCommand(String command) {
        var server = context.computeOnClient(client -> client.getSingleplayerServer());
        server.submit(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command)).join();
    }

    @Override
    public void close() {
        context.runOnClient(client -> {
            client.level.disconnect();
            client.disconnect(new net.minecraft.client.gui.screens.TitleScreen());
        });
        context.waitTicks(10);
    }
}
