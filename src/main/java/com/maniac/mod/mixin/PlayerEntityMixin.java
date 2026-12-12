package com.maniac.mod.mixin;

import com.maniac.mod.game.Crawl;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntity.class)
public abstract class PlayerEntityMixin {
    @Inject(method = "updatePose", at = @At("HEAD"), cancellable = true)
    private void maniac$crawl(CallbackInfo ci) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (Crawl.is(self)) {
            self.setPose(EntityPose.SWIMMING);
            ci.cancel();
        }
    }
}
