package com.xtoxray.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.xtoxray.XrayState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla chunk meshing. Runs on the section compiler threads; the filter only reads thread-safe state. */
@Pseudo
@Mixin(targets = {"net.minecraft.client.renderer.chunk.RenderSectionRegion"})
public class MixinRenderSectionRegion {
    @ModifyReturnValue(
        method = "getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;",
        at = @At("RETURN")
    )
    private BlockState xtoxray$modifyBlockState(BlockState original, @Local(argsOnly = true) BlockPos pos) {
        return XrayState.getInstance().filter(original, pos.getX(), pos.getY(), pos.getZ());
    }
}
