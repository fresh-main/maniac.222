package com.maniac.mod.mixin.client;

import com.maniac.mod.client.MenuPose;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Joy and sadness animations for the character on the results screen. */
@Mixin(PlayerEntityModel.class)
public abstract class MenuPoseMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V",
            at = @At("TAIL"), require = 0)
    private void maniac$mood(PlayerEntityRenderState state, CallbackInfo ci) {
        if (MenuPose.mood == 0) return;
        var model = (BipedEntityModel<?>) (Object) this;
        double t = System.currentTimeMillis() % 100000 / 1000.0;
        if (MenuPose.mood == MenuPose.JOY) {
            float wave = (float) Math.sin(t * 9) * 0.3f;
            model.rightArm.pitch = -2.8f + wave;
            model.leftArm.pitch = -2.8f - wave;
            model.rightArm.roll = 0.35f;
            model.leftArm.roll = -0.35f;
            model.head.pitch = -0.2f;
        } else {
            float breath = (float) Math.sin(t * 1.6) * 0.04f;
            model.rightArm.pitch = -0.15f + breath;
            model.leftArm.pitch = -0.15f + breath;
            model.rightArm.roll = 0.02f;
            model.leftArm.roll = -0.02f;
            model.head.pitch = 0.6f + breath;
            model.head.yaw = (float) Math.sin(t * 2.2) * 0.25f;
        }
    }
}
