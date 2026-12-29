package com.maniac.mod.mixin;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BulbBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractBlock.AbstractBlockState.class)
public abstract class BlockStateLightMixin {
    @Inject(method = "getLuminance", at = @At("HEAD"), cancellable = true)
    private void maniac$copperLight(CallbackInfoReturnable<Integer> cir) {
        if (com.maniac.mod.game.CopperLights.blackedOut()) {
            cir.setReturnValue(0);
            return;
        }
        var state = (AbstractBlock.AbstractBlockState) (Object) this;
        if (state.getBlock() instanceof BulbBlock) {
            cir.setReturnValue(state.get(BulbBlock.LIT) ? 14 : 0);
        }
    }
}
