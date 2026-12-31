package com.xtoxray.client.mixin;

import com.xtoxray.client.XrayController;
import com.xtoxray.network.HandshakeState;
import net.minecraft.client.Minecraft;
import net.minecraft.network.DisconnectionDetails;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(net.minecraft.client.multiplayer.ClientCommonPacketListenerImpl.class)
public class MixinClientPacketListener {
    @Inject(method = "onDisconnect", at = @At("HEAD"))
    private void xtoxray$onDisconnect(DisconnectionDetails details, CallbackInfo ci) {
        HandshakeState.getInstance().setServerHasMod(false);
        XrayController.disable(Minecraft.getInstance(), false);
    }
}
