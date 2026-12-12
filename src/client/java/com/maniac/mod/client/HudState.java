package com.maniac.mod.client;

import com.maniac.mod.net.Net;

public final class HudState {
    public static Net.Hud hud;
    public static float shownHp, shownStamina;
    public static int coins = -1, coinDelta;
    public static long coinDeltaAt;
    public static float shownCoins;
    public static boolean inMatch() { return hud != null && hud.phase() != 0 && hud.role() != 0; }
    public static boolean flag(int bit) { return hud != null && (hud.flags() & bit) != 0; }
}
