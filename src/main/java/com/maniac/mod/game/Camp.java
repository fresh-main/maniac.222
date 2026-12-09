package com.maniac.mod.game;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** Location data for the summer camp map. The factory location has been removed entirely. */
public final class Camp {
    private Camp() {}

    public static final Vec3d LOBBY = new Vec3d(-21.5, 8, 13.5);

    public static final double[][] SURVIVOR_SPAWNS = {
            {29, 8, -60, -90}, {29, 8, -107, -90}, {-6, 8, -141, 0}, {-59, 8, -145, 180},
            {-31, 8, -114, -15}, {-47, 8, -58, 0}, {-58, 8, -97, 0}};
    public static final double[][] MANIAC_SPAWNS = {{-15, 9, -173, -90}, {35, 10, -141, 0}, {-61, 8, -182, -135}};
    public static final double[] POLICE_SPAWN = {-30, 26, -52, -55};

    public static final BlockPos GEN_A = new BlockPos(30, 9, -179);
    public static final BlockPos GEN_B = new BlockPos(9, 9, -173);
    public static final BlockPos KPP_GATE = new BlockPos(-52, 7, -187);
    public static final Vec3d PANEL = new Vec3d(40.75, 11.3125, -167.8125);
    public static final Vec3d MOTOR_TABLE = new Vec3d(-29, 17, -56);
    public static final Vec3d RADIO = new Vec3d(39, 30, -176);
    public static final Vec3d TRUCK = new Vec3d(-37, 8, -40);
    public static final Vec3d TRUCK_FUEL = new Vec3d(-35, 8.625, -41);
    public static final Vec3d TRUCK_IGNITION = new Vec3d(-37, 8.625, -40);
    public static final Vec3d BOAT = new Vec3d(54, 8, -86);
    public static final Vec3d CAMERA_PC = new Vec3d(-51, 10, -185);
    public static final BlockPos TRUCK_BARS_MIN = new BlockPos(-46, 8, -41), TRUCK_BARS_MAX = new BlockPos(-46, 11, -39);

    public static final Box ESCAPE_TRUCK = new Box(-45, 8, -40, -44, 12, -37);
    public static final Box ESCAPE_ROOF = new Box(-34, 27, -58, -27, 29, -55);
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

    /** Parses "x y z|x y z" groups. */
    public static List<List<BlockPos>> groups(String... gs) {
        List<List<BlockPos>> out = new ArrayList<>();
        for (String g : gs) {
            List<BlockPos> list = new ArrayList<>();
            for (String p : g.split("\\|")) {
                String[] s = p.trim().split("\\s+");
                list.add(new BlockPos(Integer.parseInt(s[0]), Integer.parseInt(s[1]), Integer.parseInt(s[2])));
            }
            out.add(list);
        }
        return out;
    }

    public static final String[] FUEL = {"-59 8 -150", "-35 8 -72", "-13 8 -79", "22 9 -54", "18 8 -73", "45 8 -111", "30 8 -116",
            "42 8 -133", "19 8 -146", "3 8 -126", "-23 8 -123", "-35 8 -99", "-56 8 -108", "-37 9 -129", "-33 8 -133",
            "-54 9 -139", "-57 9 -140", "-62 9 -160", "-40 8 -182", "-29 8 -176", "-11 8 -152", "-20 9 -183", "-25 9 -180",
            "4 8 -160", "5 8 -151"};
    public static final String[] GUARD_KEY = {"8 9 -164", "-37 9 -151", "-24 17 -176", "-1 16 -186", "-11 9 -129", "-29 10 -63",
            "-52 8 -130", "-34 8 -113", "-24 10 -186", "-18 12 -192"};
    public static final String[] SCREWDRIVER = {"20 10 -51", "24 9 -49"};
    public static final String[] CROWBAR = {"-34 17 -63", "-21 10 -63", "-20 10 -52", "-25 10 -57", "4 7 -89"};
    public static final String[] OFFICE_KEYS = {"24 8 -113", "-43 8 -118", "-15 12 -182", "-24 18 -192", "-12 16 -187",
            "-56 9 -103", "21 9 -148", "31 8 -59"};
    public static final String[] MEDKITS = {"-36 16 -82", "-32 16 -82", "-32 9 -83", "-33 10 -107", "-29 11 -103", "-4 8 -97",
            "-53 8 -87", "-14 18 -70", "24 10 -47", "22 10 -51", "40 11 -142", "39 11 -148", "23 11 -139", "8 10 -166",
            "-22 11 -189", "-1 17 -191", "-58 10 -154", "-61 16 -159", "-33 9 -144", "-36 16 -143", "-54 9 -132",
            "-58 16 -139", "-34 10 -127", "-35 16 -127", "-59 10 -134"};
    public static final String[] BIG_MEDKITS = {"-3 18 -52", "-4 18 -63"};
    public static final String[] WORKSHOP_KEY = {"27 8 -128|-28 8 -115|35 8 -122|-25 8 -147", "21 8 -108|-11 8 -113|-48 8 -62",
            "-3 9 -129|19 8 -144|15 8 -162|-47 8 -181"};
    public static final String[] COUNSELOR_KEYS = {"-22 8 -10|-64 8 -147|-32 8 -181", "2 8 -146|-19 8 -149|-8 10 -177",
            "1 7 -83|-2 8 -77|-25 9 -172|-25 11 -183", "-3 17 -181|37 10 -138", "37 8 -84|17 8 -65",
            "-61 9 -68|-43 8 -57|-25 17 -182", "0 10 -169|-30 8 -138|52 8 -161"};
    public static final String[] TOWER_KEY = {"-3 18 -68|-6 18 -69|-5 17 -66", "-33 18 -67|-35 17 -69"};
    public static final String[] BATTERY_A = {"-7 10 -62|-10 10 -57|-1 10 -57"};
    public static final String[] EXIT_KEYS = {"-34 18 -52", "-2 17 -60", "-5 17 -60"};
    public static final String[] COUNSELOR_ROOMS = {"-64 9 -101", "-66 9 -99", "-64 9 -89", "-66 9 -87", "-64 9 -83"};
    public static final String[] MAIN_BUILDING = {"-1 17 -176|-11 17 -187", "-20 16 -192|-15 16 -189"};
    public static final String[] MOTOR_PARTS = {"-18 9 -183", "-1 16 -201", "-8 8 -162", "36 8 -160", "43 10 -164", "19 9 -181",
            "8 11 -175", "9 10 -166", "44 8 -123", "-18 9 -68", "-29 18 -52", "-34 18 -57", "-35 17 -65", "-7 17 -70", "-1 10 -69"};
    public static final BlockPos DIRECTOR_KEY = new BlockPos(-51, 10, -184);

    /** Snow region (New Year theme). */
    public static final int SNOW_X1 = -73, SNOW_X2 = 39, SNOW_Z1 = -184, SNOW_Z2 = -32, SNOW_Y1 = 3, SNOW_Y2 = 47;
}
