package com.maniac.mod.mixin;

import com.maniac.mod.game.CopperLights;
import net.minecraft.block.BlockState;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldChunk.class)
public abstract class WorldChunkLightMixin {
    @Inject(method = "setBlockState", at = @At("RETURN"))
    private void maniac$trackBulb(BlockPos pos, BlockState state, boolean moved,
                                  CallbackInfoReturnable<BlockState> cir) {
        WorldChunk chunk = (WorldChunk) (Object) this;
        if (cir.getReturnValue() != null && chunk.getWorld() instanceof ServerWorld world) {
            CopperLights.changed(world, pos, cir.getReturnValue(), state);
        }
    }
}
