package com.xtoxray.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.xtoxray.client.tools.ToolsController;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mob Radar: the color of the outline. */
@Mixin(Entity.class)
public class MixinEntity {
    @ModifyReturnValue(method = "getTeamColor", at = @At("RETURN"))
    private int xtoxray$radarColor(int original) {
        Entity self = (Entity) (Object) this;
        // The integrated server's entities are left alone.
        return self.level().isClientSide() && ToolsController.isOnRadar(self) ? ToolsController.radarColor(self) : original;
    }
}
