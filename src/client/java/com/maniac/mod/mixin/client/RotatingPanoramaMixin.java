package com.maniac.mod.mixin.client;

import com.maniac.mod.client.MenuPanoramas;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.CubeMapRenderer;
import net.minecraft.client.gui.RotatingCubeMapRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RotatingCubeMapRenderer.class)
public abstract class RotatingPanoramaMixin {
    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/CubeMapRenderer;draw(Lnet/minecraft/client/MinecraftClient;FFF)V"))
    private void maniac$drawPanoramas(CubeMapRenderer original, MinecraftClient client, float pitch, float yaw, float opacity) {
        MenuPanoramas.draw(original, client, pitch, yaw, opacity);
    }
}
