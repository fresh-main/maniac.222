package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.world.GameMode;

public final class MenuModes {
    public static boolean allowed() {
        var client = MinecraftClient.getInstance();
        if (client.player == null || client.interactionManager == null) return false;
        GameMode mode = client.interactionManager.getCurrentGameMode();
        return mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE
                || (mode == GameMode.SPECTATOR && HudState.inMatch());
    }

    private MenuModes() {}
}
