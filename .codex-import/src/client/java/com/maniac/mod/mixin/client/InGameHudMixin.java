package com.maniac.mod.mixin.client;

import com.maniac.mod.client.HudState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
    private void maniac$bars(DrawContext ctx, CallbackInfo ci) { if (HudState.customHud()) ci.cancel(); }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void maniac$xp(DrawContext ctx, int x, CallbackInfo ci) { if (HudState.customHud()) ci.cancel(); }

    @Inject(method = "renderHotbar", at = @At("HEAD"), cancellable = true)
    private void maniac$hotbar(DrawContext ctx, RenderTickCounter tickCounter, CallbackInfo ci) { if (HudState.customHud()) ci.cancel(); }

    @Inject(method = "renderHeldItemTooltip", at = @At("HEAD"), cancellable = true)
    private void maniac$tooltip(DrawContext ctx, CallbackInfo ci) { if (HudState.customHud()) ci.cancel(); }
}
