package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Game.Role;
import com.maniac.mod.game.Items;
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
    private static final List<List<BlockPos>> GUARD_MEDPOINT_KEYS = List.of(
            group(-164, 14, -10, -165, 12, -8, -165, 14, -9, -164, 11, -10),
            group(-146, 14, -8, -147, 12, -10, -144, 14, -9, -146, 11, -8),
            group(-144, 14, -12, -147, 12, -14, -146, 14, -12, -146, 11, -12),
            group(-164, 13, -14, -164, 11, -14, -163, 14, -14, -163, 11, -14),
            group(-157, 12, -8, -159, 11, -10, -158, 11, -10, -158, 13, -10),
            group(-157, 14, -12, -159, 11, -14, -157, 12, -12, -160, 14, -12));

    private static final List<List<BlockPos>> ENGINEERING_LAB_KEYS = List.of(
            group(-162, 2, 21, -164, 3, 21),
            group(-144, 2, 7, -143, 2, 7),
            group(-155, 2, 24, -155, 2, 25),
            group(-129, 2, 4, -130, 2, 3));

    private static final List<List<BlockPos>> TAPE = List.of(
            group(-145, 14, 32),
            group(-145, 14, 26));

    private static final List<List<BlockPos>> BASEMENT_CABINET_KEYS = List.of(
            group(-127, 3, 12, -130, 2, 13, -128, 2, 12, -132, 2, 13, -126, 1, 16, -132, 3, 12, -126, 2, 13),
            group(-137, 2, 23, -133, 3, 22, -132, 2, 23, -142, 2, 25, -137, 3, 25, -134, 2, 22, -145, 3, 26),
            group(-164, 2, 3, -161, 2, 7, -171, 1, 9, -161, 1, 3, -163, 2, 3, -164, 2, 9, -161, 2, 5, -167, 2, 3),
            group(-158, 3, -5, -160, 2, -9, -165, 2, -13, -164, 2, -8, -170, 2, -5, -160, 2, -8, -168, 2, -9, -157, 2, -7));

    private static final List<List<BlockPos>> CONTROL_ELECTRIC_KEYS = List.of(
            group(-157, 13, 1, -157, 10, 3, -151, 12, 1, -151, 12, 5),
            group(-141, 11, 14, -141, 11, 21, -145, 11, 21, -145, 11, 14),
            group(-140, 12, 10, -143, 11, 9, -144, 12, 7, -140, 10, 11));

    private static final List<List<BlockPos>> FUEL_BASEMENT = List.of(
            group(-150, 2, 1),
            group(-155, 2, -6),
            group(-146, 1, 10),
            group(-132, 2, 10),
            group(-127, 2, 26));

    private static final List<List<BlockPos>> FUEL_FIRST = List.of(
            group(-135, 11, -14),
            group(-162, 10, -5),
            group(-170, 11, -14),
            group(-159, 10, 5),
            group(-134, 10, 26),
            group(-143, 10, 13),
            group(-144, 10, 1),
            group(-153, 12, 2));

    private static final List<List<BlockPos>> FUEL_SECOND = List.of(
            group(-151, 19, 12),
            group(-154, 19, 21),
            group(-135, 19, -14),
            group(-137, 19, 25),
            group(-157, 19, -8),
            group(-134, 19, -1),
            group(-138, 19, 11),
            group(-170, 21, -14),
            group(-162, 19, 1),
            group(-159, 19, -4));

    private static final List<List<BlockPos>> TOOLS = List.of(
            group(-143, 20, -5, -142, 20, -8, -149, 20, -5),
            group(-144, 20, 10, -149, 19, 9, -143, 20, 9, -142, 20, 9));

    private static final List<List<BlockPos>> OFFICE_KEYS = List.of(
            group(-148, 21, -10, -138, 21, -6, -138, 19, -8),
            group(-130, 19, 18, -130, 21, 15, -138, 19, 9),
            group(-135, 19, 29, -135, 19, 28, -132, 20, 25, -126, 19, 25),
            group(-167, 19, -14, -162, 19, -14),
            group(-165, 20, -5, -163, 19, -6),
            group(-155, 20, 1, -150, 20, 1, -151, 19, 9),
            group(-152, 19, 27, -150, 20, 23, -151, 20, 23),
            group(-139, 19, 32, -137, 19, 28),
            group(-169, 19, -3, -169, 19, -5));

    private static final List<List<BlockPos>> MEDKITS = List.of(
            group(-149, 3, -14),
            group(-155, 2, -7),
            group(-163, 2, -14),
            group(-163, 2, 9),
            group(-163, 3, 21),
            group(-138, 2, 24),
            group(-129, 2, 26),
            group(-131, 2, 10),
            group(-159, 2, 6),
            group(-126, 12, 22),
            group(-147, 11, 14),
            group(-148, 11, 11),
            group(-142, 11, 8),
            group(-155, 11, 2),
            group(-141, 11, -14),
            group(-147, 10, -8),
            group(-158, 11, -14),
            group(-163, 11, -10),
            group(-168, 11, -14),
            group(-165, 10, 1),
            group(-170, 11, 7),
            group(-137, 11, -14),
            group(-121, 10, 11),
            group(-167, 20, -8),
            group(-148, 20, -11),
            group(-144, 20, -8),
            group(-134, 19, 4),
            group(-144, 20, 9),
            group(-157, 20, 9),
            group(-170, 20, 13),
            group(-141, 21, 16),
            group(-134, 21, 13),
            group(-129, 20, 25),
            group(-149, 21, 23));

    private static final List<List<BlockPos>> CELLAR_KEY = List.of(
            group(-127, 15, 13),
            group(-131, 24, 1),
            group(-143, 24, 29));

    private static final List<List<BlockPos>> GUARD_KEY = List.of(
            group(-167, 24, 19),
            group(-172, 22, -5),
            group(-156, 15, 13),
            group(-128, 24, -17),
            group(-141, 23, 21));

    private static final List<List<BlockPos>> SHARED = List.of(
            group(-172, 16, 18),
            group(-140, 23, -18),
            group(-147, 23, -1),
            group(-139, 23, 24),
            group(-151, 14, -1),
            group(-137, 24, 31),
            group(-158, 14, -6),
            group(-142, 15, -1));

    private static final List<List<BlockPos>> SCREWDRIVER = List.of(
            group(-161, 7, 4),
            group(-159, 7, 11));

    private static final BlockPos BIG_MEDKIT = new BlockPos(-146, 20, 23);

    final Game g;

    public ChristmasFactoryItems(Game g) {
        this.g = g;
    }

    public void generate(ServerWorld w) {
        spread(w, GUARD_KEY, Items.key("security"));
        spread(w, GUARD_MEDPOINT_KEYS, Items.key("medpoint"));
        spread(w, ENGINEERING_LAB_KEYS, Items.key("engineering"));
        spread(w, TAPE, Items.tape());
        spread(w, CELLAR_KEY, Items.key("cellar"));
        spread(w, BASEMENT_CABINET_KEYS, Items.key("generator"));
        spread(w, CONTROL_ELECTRIC_KEYS, Items.key("room of control"), Items.key("electric"));
        spread(w, FUEL_BASEMENT, Items.fuel(), Items.fuel());
        spread(w, FUEL_FIRST, Items.fuel(), Items.fuel());
        spread(w, FUEL_SECOND, Items.fuel(), Items.fuel());
        spread(w, TOOLS, Items.shears());
        spread(w, SCREWDRIVER, Items.screwdriver());
        spread(w, OFFICE_KEYS, Items.key("generator"), Items.key("director"));
        spread(w, SHARED, Items.key("kitchen", 3), Items.key("secretary"), Items.key("W-house_1"),
                Items.crowbar(), Items.crowbar());
        int peaceful = g.withRole(Role.PEACEFUL).size();
        ItemStack[] pills = new ItemStack[Math.min(g.cfg.maxMedkits, peaceful * g.cfg.medkitsPerPlayer)];
        Arrays.setAll(pills, i -> Items.pills());
        spread(w, MEDKITS, pills);
        pickup(w, BIG_MEDKIT, Items.medkit());
    }

    void spread(ServerWorld w, List<List<BlockPos>> groups, ItemStack... items) {
        List<List<BlockPos>> pool = new ArrayList<>(groups);
        Collections.shuffle(pool, g.rnd);
        for (int i = 0; i < items.length && i < pool.size(); i++) {
            List<BlockPos> group = pool.get(i);
            pickup(w, group.get(g.rnd.nextInt(group.size())), items[i]);
        }
    }

    void pickup(ServerWorld w, BlockPos pos, ItemStack stack) {
        Vec3d c = Vec3d.ofBottomCenter(pos);
        float[] size = hitbox(stack);
        float lift = Items.worldLift(stack);
        var d = Ents.item(w, c, stack.copy(), 1f, g.rnd.nextInt(360), new org.joml.Vector3f(0, lift, 0));
        InteractionEntity e = Ents.interaction(w, c, size[0], size[1] + lift);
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

    private static List<BlockPos> group(int... c) {
        List<BlockPos> spots = new ArrayList<>();
        for (int i = 0; i < c.length; i += 3) spots.add(new BlockPos(c[i], c[i + 1], c[i + 2]));
        return spots;
    }
}
