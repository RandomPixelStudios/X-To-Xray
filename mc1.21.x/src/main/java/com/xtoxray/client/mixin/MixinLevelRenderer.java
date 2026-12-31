package com.xtoxray.client.mixin;

import com.xtoxray.client.tools.WorldDraw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws the markers of the tools before 1.21.11, see {@link WorldDraw}. */
@Mixin(LevelRenderer.class)
public class MixinLevelRenderer {
    //#if <1.21.11
    //$ @Inject(method = "renderLevel", at = @At("TAIL"))
    //$ private void xtoxray$drawMarkers(CallbackInfo ci) {
    //$     WorldDraw.render(Minecraft.getInstance());
    //$ }
    //#endif
}
