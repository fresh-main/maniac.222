package com.maniac.mod.mixin.client;

import com.maniac.mod.client.ChatLayout;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.ChatHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @Shadow public abstract double getChatScale();
    @Shadow public abstract int getWidth();
    @Shadow private void refresh() { throw new AssertionError(); }
    @Unique private int maniac$lastWidth = -1;

    @Inject(method = "render", at = @At("HEAD"))
    private void maniac$push(DrawContext ctx, int ticks, int mouseX, int mouseY, boolean focused, CallbackInfo ci) {
        int width = getWidth();
        if (width != maniac$lastWidth) {
            maniac$lastWidth = width;
            refresh();
        }
        ctx.getMatrices().push();
        ctx.getMatrices().translate(0, -ChatLayout.offset(), 0);
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void maniac$pop(DrawContext ctx, int ticks, int mouseX, int mouseY, boolean focused, CallbackInfo ci) {
        ctx.getMatrices().pop();
    }

    // Keep vanilla link hit testing, hover, selection and scrolling aligned with the moved text.
    @ModifyVariable(method = "toChatLineY", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double maniac$mouseY(double y) { return y + ChatLayout.offset(); }

    /** Replace the message background in the same pass that draws its text. */
    @Redirect(method = "render", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"))
    private void maniac$messagePlate(DrawContext ctx, int x1, int y1, int x2, int y2, int color) {
        if (!ChatLayout.active()) { ctx.fill(x1, y1, x2, y2, color); return; }
        int opacity = Math.max(175, color >>> 24);
        ctx.fill(x1, y1, x2, y2, (opacity << 24) | 0x1A1D27);
        ctx.fill(x1, y1, x1 + 2, y2, (opacity << 24) | 0x71C7E8);
    }

    @Inject(method = "getWidth()I", at = @At("RETURN"), cancellable = true)
    private void maniac$width(CallbackInfoReturnable<Integer> cir) {
        if (ChatLayout.active()) cir.setReturnValue(Math.min(cir.getReturnValue(),
                ChatLayout.width(MinecraftClient.getInstance().getWindow().getScaledWidth())));
    }

    @Inject(method = "getVisibleLineCount", at = @At("RETURN"), cancellable = true)
    private void maniac$lines(CallbackInfoReturnable<Integer> cir) {
        if (!ChatLayout.active()) return;
        var window = MinecraftClient.getInstance().getWindow();
        int available = ChatLayout.baseline(window.getScaledHeight()) - 6;
        int lineHeight = (int) Math.ceil(9 * getChatScale());
        cir.setReturnValue(Math.max(1, Math.min(cir.getReturnValue(), available / Math.max(1, lineHeight))));
    }
}
