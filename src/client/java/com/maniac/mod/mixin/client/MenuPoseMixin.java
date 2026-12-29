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
        var m = (BipedEntityModel<?>) (Object) this;
        float t = System.currentTimeMillis() % 72000 / 1000f;
        if (MenuPose.mood == MenuPose.JOY) joy(m, t);
        else if (MenuPose.mood == MenuPose.SAD) sad(m, t);
        else dead(m, t);
    }

    /** Three acts of three seconds: cheering, dancing, a spin with applause. */
    private static void joy(BipedEntityModel<?> m, float t) {
        int act = (int) (t / 3) % 3;
        float in = t % 3;
        if (act == 0) {
            float wave = sin(t * 11) * 0.35f;
            arms(m, -2.8f + wave, -2.8f - wave, 0, -0.45f);
            legs(m, 0, 0, 0.12f + Math.abs(sin(t * 5)) * 0.1f);
            m.head.pitch = -0.25f;
        } else if (act == 1) {
            float beat = sin(t * 8);
            arms(m, -1.4f + 1.3f * beat, -1.4f - 1.3f * beat, 0, -0.2f);
            legs(m, 0.6f * beat, -0.6f * beat, 0.05f);
            m.getRootPart().yaw = sin(t * 4) * 0.45f;
            m.head.roll = beat * 0.2f;
        } else {
            float turn = Math.min(1, in / 1.2f);
            m.getRootPart().yaw = (float) Math.PI * 2 * turn * turn * (3 - 2 * turn);
            if (turn < 1) arms(m, 0, 0, 0, 1.6f);
            else {
                float clap = Math.abs(sin(t * 10)) * 0.45f;
                arms(m, -1.45f, -1.45f, 0.1f - clap, 0);
                m.head.pitch = Math.abs(sin(t * 5)) * 0.15f;
            }
        }
    }

    /** Head shaking, hiding the face, kicking at the floor. */
    private static void sad(BipedEntityModel<?> m, float t) {
        int act = (int) (t / 3) % 3;
        float breath = sin(t * 1.8f) * 0.05f;
        m.head.pitch = 0.55f + breath;
        arms(m, -0.1f + breath, -0.1f + breath, 0, 0.03f);
        if (act == 0) m.head.yaw = sin(t * 4) * 0.35f;
        else if (act == 1) {
            float sob = sin(t * 18) * 0.05f;
            arms(m, -2.05f + sob, -2.05f + sob, -0.55f, 0);
            m.head.pitch = 0.4f + sob;
            m.head.yaw = 0;
        } else {
            m.head.yaw = 0.2f;
            m.rightLeg.pitch = -Math.max(0, sin(t * 4)) * 0.7f;
        }
    }

    /** Sitting on the floor, now and then looking up and shaking the head. */
    private static void dead(BipedEntityModel<?> m, float t) {
        m.getRootPart().pivotY += 10;
        legs(m, -1.45f, -1.45f, 0.18f);
        float breath = sin(t * 1.4f) * 0.05f;
        arms(m, -0.55f + breath, -0.55f + breath, -0.15f, 0.05f);
        boolean look = t % 6 > 4;
        m.head.pitch = look ? 0 : 0.65f + breath;
        m.head.yaw = look ? sin(t * 6) * 0.45f : 0;
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    /** Yaw and roll are given for the right arm and mirrored onto the left one. */
    private static void arms(BipedEntityModel<?> m, float right, float left, float yaw, float roll) {
        m.rightArm.pitch = right;
        m.leftArm.pitch = left;
        m.rightArm.yaw = yaw;
        m.leftArm.yaw = -yaw;
        m.rightArm.roll = roll;
        m.leftArm.roll = -roll;
    }

    private static void legs(BipedEntityModel<?> m, float right, float left, float spread) {
        m.rightLeg.pitch = right;
        m.leftLeg.pitch = left;
        m.rightLeg.roll = spread;
        m.leftLeg.roll = -spread;
    }
}
