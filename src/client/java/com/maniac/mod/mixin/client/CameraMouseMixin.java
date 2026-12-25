package com.maniac.mod.mixin.client;

import com.maniac.mod.client.CameraControls;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Mouse.class)
public abstract class CameraMouseMixin {
    @Redirect(method = "updateMouse", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"))
    private void maniac$cameraLook(ClientPlayerEntity player, double dx, double dy) {
        if (CameraControls.active) CameraControls.look(dx, dy);
        else player.changeLookDirection(dx, dy);
    }
}
