package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.location.camp.Camp;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public final class ChristmasFactory {
    public static final int[][] PLAIN_DOORS = {
            {-137, 23, -15},{-136,23,18},{-137,23,19},{}
    };
    public record Lock(String key, List<BlockPos> doors) {}
    public static List<Camp.Lock> locks() {
        List<Camp.Lock> l = new ArrayList<>();
        l.add(lock("generator_1", -137, 23, 27));
        l.add(lock("medpoint", -141, 23, -5));
        l.add(lock("secretary", -136, 23, 27));
        l.add(lock("snegur", -136, 23, 27));
        return l;
    }
    private static Camp.Lock lock(String key, int... c) {
        List<BlockPos> p = new ArrayList<>();
        for (int i = 0; i < c.length; i += 3) p.add(new BlockPos(c[i], c[i + 1], c[i + 2]));
        return new Camp.Lock(key, p);
    }
}
