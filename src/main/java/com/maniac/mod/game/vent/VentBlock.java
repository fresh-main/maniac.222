package com.maniac.mod.game.vent;

import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One grate of the ventilation network. The tunnel runs between the back points of linked blocks. */
public final class VentBlock {
    public String id;
    public double fx, fy, fz;
    public double bx, by, bz;
    public float yaw;
    /** This grate can be used to enter the network, but never to leave it. */
    public boolean exitLocked;
    public List<String> neighbors = new ArrayList<>();

    public transient UUID hitbox;
    public transient UUID model;
    public transient boolean destroyed;

    public Vec3d front() {
        return new Vec3d(fx, fy, fz);
    }

    public Vec3d back() {
        return new Vec3d(bx, by, bz);
    }

    public Vec3d direction() {
        double r = Math.toRadians(yaw);
        return new Vec3d(-Math.sin(r), 0, Math.cos(r));
    }

    public Vec3d center() {
        return front().add(direction().multiply(0.8));
    }
}
