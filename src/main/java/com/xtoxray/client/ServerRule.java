package com.xtoxray.client;

import com.xtoxray.network.HandshakeState;
import net.minecraft.client.Minecraft;

/** The one place that decides where Xray and the tools may work. */
public final class ServerRule {
    private ServerRule() {
    }

    /** Only in the player's own world, and on servers that answered the handshake because they have X To Xray installed. */
    public static boolean isAllowed() {
        return Minecraft.getInstance().hasSingleplayerServer() || HandshakeState.getInstance().isServerHasMod();
    }
}
