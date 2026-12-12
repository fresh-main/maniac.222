package com.maniac.mod.game.lever;

import java.util.HashMap;
import java.util.Map;

/** Last activation time (server ticks) per lever. A cooldown counts from the press, not from the lever reset. */
public final class CooldownManager {
    public static final int COOLDOWN_TICKS = 60 * 20;

    private final Map<String, Integer> lastActivation = new HashMap<>();

    public void markActivated(String leverId, int now) {
        lastActivation.put(leverId, now);
    }

    public int remainingTicks(String leverId, int now) {
        Integer last = lastActivation.get(leverId);
        return last == null ? 0 : Math.max(0, last + COOLDOWN_TICKS - now);
    }

    public boolean isReady(String leverId, int now) {
        return remainingTicks(leverId, now) == 0;
    }

    public void clear() {
        lastActivation.clear();
    }
}
