package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import com.maniac.mod.location.camp.CampItemSpots;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ChristmasFactoryItems {
    final Game g;
    public ChristmasFactoryItems(Game g) {
        this.g = g;
    }
    void spread(ServerWorld w, List<List<BlockPos>> groups, ItemStack... items) {
        List<List<BlockPos>> pool = new ArrayList<>(groups);
        Collections.shuffle(pool, g.rnd);
        for (int i = 0; i < items.length && i < pool.size(); i++) {
            List<BlockPos> group = pool.get(i);
            if (!group.isEmpty()) pickup(w, group.get(g.rnd.nextInt(group.size())), items[i]);
        }
    }
    void pickup(ServerWorld w, BlockPos pos, ItemStack stack) {
        Vec3d c = Vec3d.ofBottomCenter(pos);
        float[] size = hitbox(stack);
        var d = Ents.item(w, c, stack.copy(), 1f, g.rnd.nextInt(360), null);
        InteractionEntity e = Ents.interaction(w, c, size[0], size[1]);
        if (e != null && d != null) g.objs.put(e.getUuid(), new Game.Obj("pickup", stack, d.getUuid(), null));
    }
    static float[] hitbox(ItemStack stack) {
        Identifier model = stack.get(DataComponentTypes.ITEM_MODEL);
        String id = model == null ? "" : model.getPath();
        if (id.startsWith("kluch_")) return new float[]{0.6f, 0.15f};
        return switch (id) {
            case "kanistra" -> new float[]{0.7f, 1f};
            case "med_box" -> new float[]{0.6f, 0.3f};
            case "izolenta" -> new float[]{0.4f, 0.2f};
            case "boltorez" -> new float[]{0.9f, 0.1f};
            case "otvertka" -> new float[]{0.9f, 0.2f};
            default -> new float[]{1f, 1f};
        };
    }
    public void generate(ServerWorld w) {
        if (g.cfg.escapeHelicopter) spread(w, List.of(
                List.of(new BlockPos(-170, 10, 3)), List.of(new BlockPos(-166, 10, 3)),
                List.of(new BlockPos(-140, 10, -12)), List.of(new BlockPos(-142, 10, -10))), Items.tape());
        spread(w, ChristmasFactory.SCREWDRIVER_SPOTS.stream().map(List::of).toList(), Items.screwdriver());
        var keys = ChristmasFactory.locks().stream().map(ChristmasFactory.Lock::key).distinct()
                .map(Items::key).toArray(ItemStack[]::new);
        spread(w, ChristmasFactory.KEY_SPOTS.stream().map(List::of).toList(), keys);
    }
}

