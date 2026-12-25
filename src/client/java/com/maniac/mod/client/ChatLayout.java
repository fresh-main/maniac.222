package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;

/** Shared screen-space geometry for chat, QR and the fixed role column. */
public final class ChatLayout {
    public static boolean active() {
        var mc = MinecraftClient.getInstance();
        return HudState.customHud() && !mc.options.hudHidden && !mc.getDebugHud().shouldShowDebugHud();
    }

    public static int width(int screenWidth) { return Math.max(90, screenWidth / 2 - 16); }
    public static int bottom(int screenHeight) {
        int base = HudState.roleTop >= 0 ? HudState.roleTop - 6 : screenHeight - 12;
        if (SocialQrHud.inLeftColumn()) base = SocialQrHud.top(screenHeight) - 6;
        return Math.max(24, base);
    }
    public static int baseline(int screenHeight) {
        return Math.max(12, bottom(screenHeight) - (MinecraftClient.getInstance().currentScreen instanceof ChatScreen ? 16 : 0));
    }
    public static int offset() {
        if (!active()) return 0;
        int height = MinecraftClient.getInstance().getWindow().getScaledHeight();
        return Math.max(0, height - 40 - baseline(height));
    }
    private ChatLayout() {}
}
