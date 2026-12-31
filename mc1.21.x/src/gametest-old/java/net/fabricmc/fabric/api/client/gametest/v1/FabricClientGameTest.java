package net.fabricmc.fabric.api.client.gametest.v1;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public interface FabricClientGameTest {
    void runTest(ClientGameTestContext context);
}
