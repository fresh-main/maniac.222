package com.maniac.mod.mixin.client;

import com.maniac.mod.client.ChatLayout;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
    @Shadow protected TextFieldWidget chatField;

    @Inject(method = "render", at = @At("HEAD"))
    private void maniac$positionInput(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        var window = MinecraftClient.getInstance().getWindow();
        // Command suggestions are anchored to the screen height, so it has to end where the chat does.
        ((ChatScreen) (Object) this).height = ChatLayout.active()
                ? ChatLayout.bottom(window.getScaledHeight()) : window.getScaledHeight();
        if (!ChatLayout.active() || chatField == null) return;
        chatField.setY(ChatLayout.bottom(window.getScaledHeight()) - 12);
        chatField.setWidth(Math.min(window.getScaledWidth() - 8, ChatLayout.width(window.getScaledWidth()) + 4));
    }

    @Redirect(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;fill(IIIII)V"))
    private void maniac$inputBackground(DrawContext ctx, int x1, int y1, int x2, int y2, int color) {
        if (!ChatLayout.active()) { ctx.fill(x1, y1, x2, y2, color); return; }
        var window = MinecraftClient.getInstance().getWindow();
        int right = Math.min(x2, ChatLayout.width(window.getScaledWidth()) + 8);
        ctx.fill(x1, y1, right, y2, 0xE51A1D27);
        ctx.fill(x1, y1, x1 + 2, y2, 0xFF71C7E8);
    }
}
