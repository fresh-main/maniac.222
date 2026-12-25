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
    /** Where the center prompts were drawn this frame: the toast stack stays out of this band. */
    public static int centerTop = -1, centerBottom = -1, centerHalf;
    /** Top edge for the banner (below the timer); set by the HUD every frame. */
    public static int bannerTop;
    /** Extra right margin (sidebar scoreboard) that the toast stack keeps free. */
    public static int rightInset;

    public static boolean inMatch() { return hud != null && hud.phase() != 0 && hud.role() != 0; }
    public static boolean flag(int bit) { return hud != null && (hud.flags() & bit) != 0; }
    /** True once the server has talked to us: the custom HUD replaces the vanilla hotbar and the inventory is blocked. */
    public static boolean customHud() { return hud != null || lobby != null; }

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
        shownHp = shownStamina = shownCoins = 0;
        coins = -1;
        coinDelta = 0;
        Toasts.clear();
    }
}
