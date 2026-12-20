package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.location.camp.Camp;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public final class ChristmasFactory {

    // Укажите координаты блоков карты. null означает, что точка ещё не настроена.
    public static final BlockPos EXIT_COMPUTER = null; // компьютер в кабинете директора
    public static final BlockPos EXIT_BUTTON = null;   // кнопка в комнате охраны
    public static final BlockPos EXIT_DOOR = null;     // нижняя половина двери главного выхода
    public static final Vec3d ELECTRICAL_PANEL = null; // нижний центр хитбокса щитка

    // Возможные места бумажки на поверхности. За раунд выбирается одно.
    public static final List<BlockPos> EXIT_NOTE_SPOTS = List.of();
    // Все блоки, которые нужно убрать при открытии турникетов.
    public static final List<BlockPos> EXIT_TURNSTILE_BLOCKS = List.of();
    public static final List<BlockPos> SCREWDRIVER_SPOTS = List.of(); // места отвёртки, минимум одно

    public static final BlockPos GEN_A = new BlockPos(-142, 6, 30);
    public static final BlockPos GEN_B = new BlockPos(-132, 23, 25);
    public static final int[][] PLAIN_DOORS = {
            {-134, 23, -15},{-140,23,19},{-134,23,18},
            {-141,14,14},{-135,14,17},{-135,14,18},{-142,14,30},{-142,14,27},{-137,14,-3},
            {-152,6,16},{-133,6,2},{-128,6,10},{-135,6,-16},{-131,6,-1}
    };
    public record Lock(String key, List<BlockPos> doors) {}
    public static List<ChristmasFactory.Lock> locks() {
        List<ChristmasFactory.Lock> l = new ArrayList<>();
        l.add(lock("director", -134,23,7));
        l.add(lock("director", -134,23,8));
        l.add(lock("generator_1", -135, 23, 27));
        l.add(lock("medpoint", -143, 23, -5));
        l.add(lock("secretary", -140, 23, 27));
        l.add(lock("snegur", -136, 23, 27));
        l.add(lock("snegur", -136, 23, 27));

        l.add(lock("W-house_1", -135,14,-1));
        l.add(lock("W-house_2", -139,14,-5));
        l.add(lock("security", -135,14,13));
        l.add(lock("kitchen", -135,14,28));
        l.add(lock("kitchen", -133,14,25));
        l.add(lock("garage", -148,14,-4));

        l.add(lock("cellar", -133,6,-4));
        l.add(lock("generator_2", -144, 6, 24));
        l.add(lock("electric", -135, 6, 22));
        l.add(lock("room of control", -147, 6, -3));
        l.add(lock("engineering", -158, 6, 5));
        return l;
    }
    private static ChristmasFactory.Lock lock(String key, int... c) {
        List<BlockPos> p = new ArrayList<>();
        for (int i = 0; i < c.length; i += 3) p.add(new BlockPos(c[i], c[i + 1], c[i + 2]));
        return new ChristmasFactory.Lock(key, p);
    }
}
