package com.maniac.mod.client;

import com.maniac.mod.net.Net;

public final class HudState {
    public static Net.Hud hud;
    public static float shownHp, shownStamina;
    public static int coins = -1, coinDelta;
    public static long coinDeltaAt;
    public static float shownCoins;
    /** Where the top-right toast stack may start and where the banner may be drawn; set by the HUD every frame. */
    public static int toastTop = 8, bannerTop, leftRight = 8;
    public static boolean inMatch() { return hud != null && hud.phase() != 0 && hud.role() != 0; }
    public static boolean flag(int bit) { return hud != null && (hud.flags() & bit) != 0; }
}
