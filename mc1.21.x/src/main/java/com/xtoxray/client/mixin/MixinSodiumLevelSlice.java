package com.xtoxray.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.xtoxray.XrayState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sodium chunk meshing. Uses the same filter as the vanilla mixin, so "Render Distance" and
 * "Render While Moving" behave the same with and without Sodium.
 * Sodium is not remapped by Loom, so the names are the ones in the finished game (intermediary).
 */
@Pseudo
@Mixin(targets = {"net.caffeinemc.mods.sodium.client.world.LevelSlice"})
public class MixinSodiumLevelSlice {
    @ModifyReturnValue(
        method = "getBlockState(III)Lnet/minecraft/class_2680;",
        remap = false,
        at = @At("RETURN")
    )
    private BlockState xtoxray$modifyBlockState(BlockState original,
                                                @Local(argsOnly = true, ordinal = 0) int blockX,
                                                @Local(argsOnly = true, ordinal = 1) int blockY,
                                                @Local(argsOnly = true, ordinal = 2) int blockZ) {
        return XrayState.getInstance().filter(original, blockX, blockY, blockZ);
    }

    // If Sodium forwards this to getBlockState(III), the second pass gets air back and returns at once.
    @ModifyReturnValue(
        method = "method_8320(Lnet/minecraft/class_2338;)Lnet/minecraft/class_2680;",
        remap = false,
        at = @At("RETURN")
    )
    private BlockState xtoxray$modifyBlockStateFromPos(BlockState original, @Local(argsOnly = true) BlockPos pos) {
        return XrayState.getInstance().filter(original, pos.getX(), pos.getY(), pos.getZ());
    }
}
