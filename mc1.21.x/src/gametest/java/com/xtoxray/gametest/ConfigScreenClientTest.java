package com.xtoxray.gametest;

import com.xtoxray.client.ScreenSwitcher;
import com.xtoxray.client.gui.XrayConfigScreen;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

/** Opens the config screen in a real client and takes screenshots of the list, the Xray settings and the bug report. */
public class ConfigScreenClientTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        XrayConfigScreen screen = context.computeOnClient(client -> {
            XrayConfigScreen created = new XrayConfigScreen();
            ScreenSwitcher.open(created);
            return created;
        });
        context.waitTicks(10);
        context.takeScreenshot("0-list");
        context.runOnClient(client -> screen.openTab(XrayConfigScreen.Tab.XRAY));
        context.waitTicks(10);
        context.takeScreenshot("1-xray-settings");
        context.runOnClient(client -> screen.openTab(XrayConfigScreen.Tab.BUG_REPORT));
        context.waitTicks(10);
        context.takeScreenshot("2-bug-report");
        // The first one goes back to the list, the second one closes the screen.
        context.runOnClient(client -> screen.onClose());
        context.runOnClient(client -> screen.onClose());
        context.waitTicks(5);
    }
}
