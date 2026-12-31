package com.xtoxray.client.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.xtoxray.client.XrayToggleHandler;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets the keys of the mod work before 1.21.9 even if the game uses the same key, see XrayToggleHandler.onKey. */
@Mixin(KeyMapping.class)
public class MixinKeyMapping {
    //#if <1.21.9
    //$ @Inject(method = "click", at = @At("HEAD"))
    //$ private static void xtoxray$onKey(InputConstants.Key key, CallbackInfo ci) {
    //$     XrayToggleHandler.onKey(key);
    //$ }
    //#endif
}
