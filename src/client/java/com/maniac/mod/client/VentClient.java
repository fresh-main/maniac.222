package com.maniac.mod.client;

/** Client side of the vent movement controller: while active the game ignores W/A/S/D and the server moves us. */
public final class VentClient {
    public static boolean active;
    static int axis;

    private VentClient() {}
}
