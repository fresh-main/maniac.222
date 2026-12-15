package com.maniac.mod.mixin.client;

import com.maniac.mod.client.VentClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {
    @Inject(method = "tick", at = @At("TAIL"), require = 0)
    private void maniac$vent(CallbackInfo ci) {
        if (VentClient.active) {
            this.movementForward = 0;
            this.movementSideways = 0;
        }
    }
}
