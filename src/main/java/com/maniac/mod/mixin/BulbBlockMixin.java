package com.maniac.mod.mixin;

import net.minecraft.block.BulbBlock;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BulbBlock.class)
public abstract class BulbBlockMixin {
    // Copper bulbs are controlled by the lighting system, independently of redstone.
    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void maniac$ignoreRedstone(BlockState state, ServerWorld world, BlockPos pos, CallbackInfo ci) {
        ci.cancel();
    }
}
