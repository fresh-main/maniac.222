package com.maniac.mod.client;

import com.maniac.mod.net.Net;

public final class HudState {
    public static Net.Hud hud;
    public static Net.LobbyInfo lobby;
    public static long lobbyAt;
    public static float shownHp, shownStamina;
    public static int coins = -1, coinDelta;
    public static long coinDeltaAt;
    public static float shownCoins;
    public static int[] upgrades;
    /** Where the center prompts were drawn this frame: the toast stack stays out of this band. */
    public static int centerTop = -1, centerBottom = -1, centerHalf;
    /** Top edge for the banner (below the timer); set by the HUD every frame. */
    public static int bannerTop;
    /** Extra right margin (sidebar scoreboard) that the toast stack keeps free. */
    public static int rightInset;
    /** Top of the fixed left HUD column, in scaled screen coordinates. */
    public static int roleTop = -1;

    public static boolean inMatch() { return hud != null && hud.phase() != 0 && hud.role() != 0; }
    public static boolean flag(int bit) { return hud != null && (hud.flags() & bit) != 0; }
    /** The replacement HUD owns vanilla elements only in modes where it can render them. */
    public static boolean customHud() { return MenuModes.allowed() && (inMatch() || lobby != null); }

    /** True only when the replacement tray is actually drawn in this view. */
    public static boolean replacesTray() {
        if (!customHud()) return false;
        if (inMatch()) return !flag(4) && hud.role() >= 1 && hud.role() <= 3;
        return !net.minecraft.client.MinecraftClient.getInstance().getDebugHud().shouldShowDebugHud();
    }

    public static void onHud(Net.Hud next) {
        Net.Hud old = hud;
        if (next != null && next.phase() != 0 && (old == null || old.phase() == 0)) {
            shownHp = next.hp();
            shownStamina = next.stamina();
        }
        hud = next;
    }

    public static void reset() {
        hud = null;
        lobby = null;
        roleTop = -1;
        shownHp = shownStamina = shownCoins = 0;
        coins = -1;
        upgrades = null;
        coinDelta = 0;
        Toasts.clear();
    }
}
