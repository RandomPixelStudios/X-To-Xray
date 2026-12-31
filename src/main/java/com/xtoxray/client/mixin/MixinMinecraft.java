package com.xtoxray.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.xtoxray.client.tools.ToolsController;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mob Radar: gives the mobs the outline of the Glowing effect, on this client only. */
@Mixin(Minecraft.class)
public class MixinMinecraft {
    @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
    private boolean xtoxray$mobRadar(boolean original, @Local(argsOnly = true) Entity entity) {
        return original || ToolsController.isOnRadar(entity);
    }
}
