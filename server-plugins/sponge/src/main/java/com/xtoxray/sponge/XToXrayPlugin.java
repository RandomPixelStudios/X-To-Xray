package com.xtoxray.sponge;

import com.google.inject.Inject;
import org.apache.logging.log4j.Logger;
import org.spongepowered.api.ResourceKey;
import org.spongepowered.api.event.Listener;
import org.spongepowered.api.event.lifecycle.RegisterChannelEvent;
import org.spongepowered.api.event.network.ServerSideConnectionEvent;
import org.spongepowered.api.network.channel.raw.RawDataChannel;
import org.spongepowered.plugin.builtin.jvm.Plugin;

/** Answers the X To Xray client at login, so that Xray and the tools work on this server. */
@Plugin("xtoxray")
public final class XToXrayPlugin {
    /** Must match HandshakeNetworking.PROTOCOL_VERSION of the client mod. */
    private static final int PROTOCOL_VERSION = 1;

    private final Logger logger;
    private volatile RawDataChannel channel;

    @Inject
    XToXrayPlugin(Logger logger) {
        this.logger = logger;
    }

    @Listener
    public void onRegisterChannel(RegisterChannelEvent event) {
        channel = event.register(ResourceKey.of("xtoxray", "handshake"), RawDataChannel.class);
        // Players without the mod do not answer the question. That is normal and not worth a log message.
        channel.setExceptionHandler((state, source, exception, future) -> {
            if (future != null) future.completeExceptionally(exception);
        });
        logger.info("X To Xray is allowed on this server for players who have the mod");
    }

    @Listener
    public void onHandshake(ServerSideConnectionEvent.Handshake event) {
        channel.handshake().sendTo(event.connection(), buf -> buf.writeInt(PROTOCOL_VERSION))
            .thenAccept(answer -> logger.info("{} has X To Xray", event.profile().name().orElse("A player")));
    }
}
