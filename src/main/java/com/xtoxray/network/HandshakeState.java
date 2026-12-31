package com.xtoxray.network;

/** Whether the server we are connected to answered the X To Xray login handshake. */
public final class HandshakeState {
    private static final HandshakeState INSTANCE = new HandshakeState();
    private volatile boolean serverHasMod;

    private HandshakeState() {
    }

    public static HandshakeState getInstance() {
        return INSTANCE;
    }

    public boolean isServerHasMod() {
        return serverHasMod;
    }

    public void setServerHasMod(boolean serverHasMod) {
        this.serverHasMod = serverHasMod;
    }
}
