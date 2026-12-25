package com.maniac.mod.mixin.client;

import com.maniac.mod.client.HudState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The inventory and every vanilla container screen stay closed on a Maniac server; the mod's own screens are not container screens. */
@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void maniac$noContainers(Screen screen, CallbackInfo ci) {
        if (screen instanceof HandledScreen<?> && HudState.customHud()) ci.cancel();
    }
}
