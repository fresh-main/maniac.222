package com.maniac.mod.mixin.client;

import com.maniac.mod.client.HudState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
    @Inject(method = "renderStatusBars", at = @At("HEAD"), cancellable = true)
    private void maniac$bars(DrawContext ctx, CallbackInfo ci) { if (HudState.inMatch()) ci.cancel(); }

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void maniac$xp(DrawContext ctx, int x, CallbackInfo ci) { if (HudState.inMatch()) ci.cancel(); }
}
