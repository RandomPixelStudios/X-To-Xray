package com.xtoxray.bukkit;

import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Asks the client with a login query whether it has X To Xray, like the Fabric mod does on a Fabric server.
 *
 * <p>Bukkit has no API for login queries, so the packet is written directly. It is sent right before "login finished":
 * then encryption and compression are already set up, and the answer always arrives before the client leaves the login.
 * A client without the mod answers "not understood" and joins normally.
 */
final class LoginHandshake extends ChannelDuplexHandler {
    private static final String NAME = "xtoxray_handshake";
    private static final String ANSWER_NAME = "xtoxray_handshake_answer";
    /** From 1.21.2 on, before 1.21.2, and on Spigot before 26.1. */
    private static final Set<String> LOGIN_FINISHED = Set.of("ClientboundLoginFinishedPacket", "ClientboundGameProfilePacket", "PacketLoginOutSuccess");
    private static final String CHANNEL = "xtoxray:handshake";
    /** Must match HandshakeNetworking.PROTOCOL_VERSION of the client mod. */
    private static final int PROTOCOL_VERSION = 1;

    // Packet ids of the login phase.
    private static final int CLIENTBOUND_QUERY = 4;
    private static final int SERVERBOUND_ANSWER = 2;
    private static final int SERVERBOUND_ACKNOWLEDGED = 3;
    /** Any number that other plugins and proxies are unlikely to use. */
    private static final int TRANSACTION_ID = 0x58544F58;

    private final Logger logger;

    private LoginHandshake(Logger logger) {
        this.logger = logger;
    }

    static void install(Channel channel, Logger logger) {
        channel.eventLoop().execute(() -> {
            if (!channel.isActive() || channel.pipeline().get("packet_handler") == null || channel.pipeline().get(NAME) != null) return;
            channel.pipeline().addBefore("packet_handler", NAME, new LoginHandshake(logger));
        });
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
        if (LOGIN_FINISHED.contains(msg.getClass().getSimpleName())) {
            try {
                sendQuery(ctx);
            } catch (RuntimeException e) {
                // The player must be able to join anyway.
                logger.log(Level.WARNING, "Could not send the X To Xray handshake", e);
            }
            ctx.write(msg, promise);
            ctx.pipeline().remove(this);
            return;
        }
        ctx.write(msg, promise);
    }

    private void sendQuery(ChannelHandlerContext ctx) {
        ChannelHandlerContext encoder = ctx.pipeline().context("encoder");
        if (encoder == null || ctx.pipeline().get("decoder") == null) {
            throw new IllegalStateException("Unknown pipeline: " + ctx.pipeline().names());
        }
        ctx.pipeline().addBefore("decoder", ANSWER_NAME, new AnswerHandler(logger));

        byte[] channel = CHANNEL.getBytes(StandardCharsets.UTF_8);
        ByteBuf packet = ctx.alloc().directBuffer();
        writeVarInt(packet, CLIENTBOUND_QUERY);
        writeVarInt(packet, TRANSACTION_ID);
        writeVarInt(packet, channel.length);
        packet.writeBytes(channel);
        packet.writeInt(PROTOCOL_VERSION);
        // Starts behind the encoder, because this is already a finished packet.
        encoder.write(packet);
    }

    /** Takes the answer out of the stream: the server does not know the question and would disconnect the player. */
    private static final class AnswerHandler extends ChannelInboundHandlerAdapter {
        private final Logger logger;

        AnswerHandler(Logger logger) {
            this.logger = logger;
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            if (!(msg instanceof ByteBuf buf)) {
                ctx.fireChannelRead(msg);
                return;
            }
            ByteBuf view = buf.slice();
            int id = readVarInt(view);
            if (id == SERVERBOUND_ANSWER && readVarInt(view) == TRANSACTION_ID) {
                boolean hasMod = view.isReadable() && view.readBoolean() && view.readableBytes() >= 4;
                int version = hasMod ? view.readInt() : 0;
                buf.release();
                ctx.pipeline().remove(this);
                if (hasMod && version != PROTOCOL_VERSION) {
                    logger.warning("X To Xray client protocol mismatch: expected " + PROTOCOL_VERSION + ", got " + version);
                } else if (hasMod) {
                    logger.info("A player with X To Xray joined from " + ctx.channel().remoteAddress());
                }
                return;
            }
            if (id == SERVERBOUND_ACKNOWLEDGED) ctx.pipeline().remove(this);
            ctx.fireChannelRead(msg);
        }
    }

    private static void writeVarInt(ByteBuf buf, int value) {
        while ((value & ~0x7F) != 0) {
            buf.writeByte(value & 0x7F | 0x80);
            value >>>= 7;
        }
        buf.writeByte(value);
    }

    /** Returns -1 if there is no complete number. */
    private static int readVarInt(ByteBuf buf) {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            if (!buf.isReadable()) return -1;
            byte part = buf.readByte();
            value |= (part & 0x7F) << shift;
            if (part >= 0) return value;
        }
        return -1;
    }
}
