package com.maniac.mod.client;

/** Mood of the character currently being drawn in a menu; 0 outside that draw call. */
public final class MenuPose {
    public static final int JOY = 1, SAD = 2, DEAD = 3;
    public static int mood;

    private MenuPose() {}
}
