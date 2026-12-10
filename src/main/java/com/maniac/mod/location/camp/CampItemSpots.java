package com.maniac.mod.location.camp;

import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

/** Item spawn tables of the camp. Every item picks its own random group, then a random spot inside that group. */
public final class CampItemSpots {
    private CampItemSpots() {}

    /** Ключ от охраны */
    public static final List<List<BlockPos>> GUARD_KEY = List.of(
            group(8, 9, -164),
            group(-37, 9, -151),
            group(-24, 17, -176),
            group(-1, 16, -186),
            group(-11, 9, -129),
            group(-29, 10, -63),
            group(-52, 8, -130),
            group(-34, 8, -113),
            group(-24, 10, -186),
            group(-18, 12, -192));

    /** Ключ от электрощитовой (комната управления) */
    public static final List<List<BlockPos>> ELECTRIC_KEY = List.of(
            group(-157, 13, 1, -157, 10, 3, -151, 12, 1, -151, 12, 5),
            group(-141, 11, 14, -141, 11, 21, -145, 11, 21, -145, 11, 14),
            group(-140, 12, 10, -143, 11, 9, -144, 12, 7, -140, 10, 11));

    /** Канистры с топливом */
    public static final List<List<BlockPos>> FUEL = List.of(
            group(-59, 8, -150),
            group(-35, 8, -72),
            group(-13, 8, -79),
            group(22, 9, -54),
            group(18, 8, -73),
            group(45, 8, -111),
            group(30, 8, -116),
            group(42, 8, -133),
            group(19, 8, -146),
            group(3, 8, -126),
            group(-23, 8, -123),
            group(-35, 8, -99),
            group(-56, 8, -108),
            group(-37, 9, -129),
            group(-33, 8, -133),
            group(-54, 9, -139),
            group(-57, 9, -140),
            group(-62, 9, -160),
            group(-40, 8, -182),
            group(-29, 8, -176),
            group(-11, 8, -152),
            group(-20, 9, -183),
            group(-25, 9, -180),
            group(4, 8, -160),
            group(5, 8, -151));

    /** Отвёртка */
    public static final List<List<BlockPos>> SCREWDRIVER = List.of(
            group(20, 10, -51),
            group(24, 9, -49));

    /** Монтировки */
    public static final List<List<BlockPos>> CROWBAR = List.of(
            group(-34, 17, -63),
            group(-21, 10, -63),
            group(-20, 10, -52),
            group(-25, 10, -57),
            group(4, 7, -89));

    /** Ключи: библиотека, генераторная, секретарь, кухня */
    public static final List<List<BlockPos>> OFFICE_KEYS = List.of(
            group(24, 8, -113),
            group(-43, 8, -118),
            group(-15, 12, -182),
            group(-24, 18, -192),
            group(-12, 16, -187),
            group(-56, 9, -103),
            group(21, 9, -148),
            group(31, 8, -59));

    /** Таблетки */
    public static final List<List<BlockPos>> MEDKITS = List.of(
            group(-36, 16, -82),
            group(-32, 16, -82),
            group(-32, 9, -83),
            group(-33, 10, -107),
            group(-29, 11, -103),
            group(-4, 8, -97),
            group(-53, 8, -87),
            group(-14, 18, -70),
            group(24, 10, -47),
            group(22, 10, -51),
            group(40, 11, -142),
            group(39, 11, -148),
            group(23, 11, -139),
            group(8, 10, -166),
            group(-22, 11, -189),
            group(-1, 17, -191),
            group(-58, 10, -154),
            group(-61, 16, -159),
            group(-33, 9, -144),
            group(-36, 16, -143),
            group(-54, 9, -132),
            group(-58, 16, -139),
            group(-34, 10, -127),
            group(-35, 16, -127),
            group(-59, 10, -134));

    /** Ключ от мастерской */
    public static final List<List<BlockPos>> WORKSHOP_KEY = List.of(
            group(27, 8, -128, -28, 8, -115, 35, 8, -122, -25, 8, -147),
            group(21, 8, -108, -11, 8, -113, -48, 8, -62),
            group(-3, 9, -129, 19, 8, -144, 15, 8, -162, -47, 8, -181));

    /** Ключи от вожатских домиков */
    public static final List<List<BlockPos>> COUNSELOR_KEYS = List.of(
            group(-22, 8, -10, -64, 8, -147, -32, 8, -181),
            group(2, 8, -146, -19, 8, -149, -8, 10, -177),
            group(1, 7, -83, -2, 8, -77, -25, 9, -172, -25, 11, -183),
            group(-3, 17, -181, 37, 10, -138),
            group(37, 8, -84, 17, 8, -65),
            group(-61, 9, -68, -43, 8, -57, -25, 17, -182),
            group(0, 10, -169, -30, 8, -138, 52, 8, -161));

    /** Ключ от вышки */
    public static final List<List<BlockPos>> TOWER_KEY = List.of(
            group(-3, 18, -68, -6, 18, -69, -5, 17, -66),
            group(-33, 18, -67, -35, 17, -69));

    /** Батарейка для рации */
    public static final List<List<BlockPos>> BATTERY_A = List.of(
            group(-7, 10, -62, -10, 10, -57, -1, 10, -57));

    /** Ключи: запасной выход, лодочная станция */
    public static final List<List<BlockPos>> EXIT_KEYS = List.of(
            group(-34, 18, -52),
            group(-2, 17, -60),
            group(-5, 17, -60));

    /** Батарейка и ключ медпункта */
    public static final List<List<BlockPos>> COUNSELOR_ROOMS = List.of(
            group(-64, 9, -101),
            group(-66, 9, -99),
            group(-64, 9, -89),
            group(-66, 9, -87),
            group(-64, 9, -83));

    /** Батарейка и ключ электрощитовой (главное здание) */
    public static final List<List<BlockPos>> MAIN_BUILDING = List.of(
            group(-1, 17, -176, -11, 17, -187),
            group(-20, 16, -192, -15, 16, -189));

    /** Детали мотора */
    public static final List<List<BlockPos>> MOTOR_PARTS = List.of(
            group(-18, 9, -183),
            group(-1, 16, -201),
            group(-8, 8, -162),
            group(36, 8, -160),
            group(43, 10, -164),
            group(19, 9, -181),
            group(8, 11, -175),
            group(9, 10, -166),
            group(44, 8, -123),
            group(-18, 9, -68),
            group(-29, 18, -52),
            group(-34, 18, -57),
            group(-35, 17, -65),
            group(-7, 17, -70),
            group(-1, 10, -69));

    /** Items with a fixed place. */
    public static final BlockPos DIRECTOR_KEY = new BlockPos(-51, 10, -184);
    public static final List<BlockPos> BIG_MEDKITS = List.of(new BlockPos(-3, 18, -52), new BlockPos(-4, 18, -63));

    private static List<BlockPos> group(int... c) {
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < c.length; i += 3) spots.add(new BlockPos(c[i], c[i + 1], c[i + 2]));
        return spots;
    }
}
