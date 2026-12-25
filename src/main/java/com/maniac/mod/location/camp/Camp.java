package com.maniac.mod.location.camp;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Location data for the summer camp map. The factory location has been removed entirely. */
public final class Camp {
    private Camp() {}


    public static final double[][] SURVIVOR_SPAWNS = {
            {29, 8, -60, -90}, {29, 8, -107, -90}, {-6, 8, -141, 0}, {-59, 8, -145, 180},
            {-31, 8, -114, -15}, {-47, 8, -58, 0}, {-58, 8, -97, 0}};
    public static final double[][] MANIAC_SPAWNS = {{-15, 9, -173, -90}, {35, 10, -141, 0}, {-61, 8, -182, -135}};
    public static final double[] POLICE_SPAWN = {-30, 26, -52, -55};

    public static final BlockPos GEN_A = new BlockPos(30, 9, -179);
    public static final BlockPos GEN_B = new BlockPos(9, 9, -173);
    public static final BlockPos KPP_GATE = new BlockPos(-52, 7, -187);
    public static final Vec3d PANEL = new Vec3d(40.75, 11.3125, -167.8125);
    public static final Vec3d MOTOR_TABLE = new Vec3d(-28.5, 17, -55.5);
    public static final Vec3d RADIO = new Vec3d(39.5, 30, -175.5);
    public static final Vec3d TRUCK = new Vec3d(-36.5, 8, -39.5);
    public static final Vec3d TRUCK_FUEL = new Vec3d(-34.5, 8.625, -40.5);
    public static final Vec3d TRUCK_IGNITION = new Vec3d(-36.5, 8.625, -39.5);
    public static final Vec3d BOAT = new Vec3d(54.5, 8, -85.5);
    public static final Vec3d CAMERA_PC = new Vec3d(-51, 10, -185);
    public static final BlockPos TRUCK_BARS_MIN = new BlockPos(-46, 8, -41), TRUCK_BARS_MAX = new BlockPos(-46, 11, -39);

    public static final Box ESCAPE_TRUCK = new Box(-45, 8, -40, -44, 12, -37);
    public static final Box ESCAPE_ROOF = new Box(-34, 27, -58, -27, 29, -55);
    // Впишите нижний блок двери на крышу вместо null.
    public static final BlockPos HELICOPTER_ROOF_DOOR = null;
    // Зона посадки и точка полиции (x, y, z, yaw).
    public static final Box HELICOPTER_ESCAPE_ZONE = ESCAPE_ROOF;
    public static final double[] HELICOPTER_POLICE_SPAWN = POLICE_SPAWN;
    public static final Box ESCAPE_KPP = new Box(-53, 7, -190, -52, 10, -186);
    public static final Box MAP = new Box(-80, -10, -210, 70, 80, -30);

    /** Safezone doorways the maniac cannot pass (except during a hunt). dir = side the safe room is on. */
    public record Safezone(BlockPos pos, Direction dir) {}

    public static final List<Safezone> SAFEZONES = List.of(
            sz(-61, 7, -94, Direction.WEST), sz(-16, 7, -65, Direction.NORTH), sz(-17, 7, -69, Direction.EAST),
            sz(-13, 7, -69, Direction.WEST), sz(28, 5, -145, Direction.SOUTH), sz(20, 6, -142, Direction.EAST),
            sz(27, 6, -136, Direction.NORTH), sz(-18, 6, -112, Direction.EAST), sz(-12, 6, -116, Direction.WEST),
            sz(-20, 7, -190, Direction.NORTH), sz(-12, 14, -195, Direction.WEST), sz(-14, 14, -193, Direction.NORTH),
            sz(-15, 1, -84, Direction.SOUTH), sz(10, 3, -88, Direction.EAST));

    private static Safezone sz(int x, int y, int z, Direction d) { return new Safezone(new BlockPos(x, y, z), d); }

    /** Doors that are only closed at the start (no lock). */
    public static final int[][] PLAIN_DOORS = {
            {-37, 9, -106}, {-37, 9, -105}, {-56, 9, -115}, {-56, 9, -116}, {-36, 9, -126}, {-36, 9, -125},
            {-55, 9, -135}, {-55, 9, -136}, {-37, 9, -147}, {-37, 9, -146}, {-56, 9, -155}, {-56, 9, -156},
            {-36, 9, -86}, {-36, 9, -85}, {-2, 16, -185}, {-4, 16, -197}, {-2, 16, -199}, {-23, 16, -185},
            {-23, 16, -180}, {-23, 9, -177}, {-21, 9, -180}, {-23, 9, -185}, {-13, 9, -188}, {14, 9, -180},
            {24, 9, -52}, {-33, 9, -56}, {12, 9, -171}, {12, 9, -178}, {28, 9, -176}, {-12, 17, -58}};

    public record Lock(String key, List<BlockPos> doors) {}

    public static List<Lock> locks() {
        List<Lock> l = new ArrayList<>();
        l.add(lock("director", -4, 16, -189));
        l.add(lock("guard", -48, 9, -177));
        l.add(lock("secretary", -2, 16, -180));
        l.add(lock("electric", 38, 10, -167));
        l.add(lock("library", -21, 16, -189));
        for (int z : new int[]{-102, -98, -90, -86, -82}) l.add(lock("counselor", -61, 9, z));
        l.add(lock("boat", 45, 9, -100));
        l.add(lock("tower", 40, 8, -173));
        l.add(lock("generator", 12, 9, -165, 13, 9, -165));
        l.add(lock("generator", 26, 9, -172));
        l.add(lock("workshop", -31, 17, -59));
        l.add(lock("kitchen", -13, 9, -51));
        l.add(lock("kitchen", -2, 9, -64));
        l.add(lock("roof", -3, 25, -60));
        l.add(lock("exit", -3, 9, -49, -2, 9, -49));
        l.add(lock("medpoint", -10, 17, -56));
        l.add(lock("medpoint", -8, 17, -58));
        l.add(lock("crowbar", -31, 17, -64));
        l.add(lock("crowbar", -4, 17, -59));
        l.add(lock("crowbar", -9, 17, -64));
        return l;
    }

    private static Lock lock(String key, int... c) {
        List<BlockPos> p = new ArrayList<>();
        for (int i = 0; i < c.length; i += 3) p.add(new BlockPos(c[i], c[i + 1], c[i + 2]));
        return new Lock(key, p);
    }

    /** Snow region (New Year theme). */
    public static final int SNOW_X1 = -73, SNOW_X2 = 39, SNOW_Z1 = -184, SNOW_Z2 = -32, SNOW_Y1 = 3, SNOW_Y2 = 47;
}
