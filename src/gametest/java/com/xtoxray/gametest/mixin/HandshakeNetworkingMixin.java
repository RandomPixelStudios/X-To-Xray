package com.xtoxray.gametest.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.xtoxray.gametest.ServerRuleClientTest;
import com.xtoxray.network.HandshakeNetworking;
import net.fabricmc.fabric.api.networking.v1.LoginPacketSender;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lets the test server stay silent at login, like a server that does not have X To Xray. */
@Mixin(HandshakeNetworking.class)
public class HandshakeNetworkingMixin {
    @WrapWithCondition(method = "/^lambda\\$registerServer\\$/", at = @At(value = "INVOKE",
        target = "Lnet/fabricmc/fabric/api/networking/v1/LoginPacketSender;sendPacket(Lnet/minecraft/resources/Identifier;Lnet/minecraft/network/FriendlyByteBuf;)V"))
    private static boolean xtoxray$sendHandshake(LoginPacketSender sender, Identifier channel, FriendlyByteBuf payload) {
        return ServerRuleClientTest.serverHasMod;
    }
}
