package com.maniac.mod.location.camp;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Game.Obj;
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

/** Item generator of the camp: distributes keys, fuel, tools, medkits and radio/boat parts over the map. */
public final class CampItems {
    final Game g;

    public CampItems(Game g) {
        this.g = g;
    }

    public void generate(ServerWorld w) {
        boolean radio = g.cfg.escapeRadio && !g.cfg.escapeHelicopter;
        int peaceful = g.withRole(Role.PEACEFUL).size();
        spread(w, CampItemSpots.GUARD_KEY, Items.key("guard"));
        spread(w, CampItemSpots.ELECTRIC_KEY, Items.key("electric"));
        spread(w, CampItemSpots.FUEL, Items.fuel(), Items.fuel(), Items.fuel(), Items.fuel(), Items.fuel(), Items.fuel(),
                Items.fuel(), Items.fuel(), Items.fuel());
        spread(w, CampItemSpots.SCREWDRIVER, Items.screwdriver());
        spread(w, CampItemSpots.CROWBAR, Items.crowbar(), Items.crowbar());
        spread(w, CampItemSpots.OFFICE_KEYS, Items.key("library"), Items.key("generator"), Items.key("secretary"),
                Items.key("kitchen"), Items.key("generator"));
        int medkits = Math.min(g.cfg.maxMedkits, Math.max(2, peaceful * g.cfg.medkitsPerPlayer));
        ItemStack[] pills = new ItemStack[medkits];
        Arrays.setAll(pills, i -> Items.pills());
        spread(w, CampItemSpots.MEDKITS, pills);
        for (BlockPos spot : CampItemSpots.BIG_MEDKITS) pickup(w, spot, Items.medkit());
        spread(w, CampItemSpots.WORKSHOP_KEY, Items.key("workshop"));
        spread(w, CampItemSpots.COUNSELOR_KEYS, Items.key("counselor"), Items.key("counselor"), Items.key("counselor"),
                Items.key("counselor"), Items.key("counselor"));
        spread(w, CampItemSpots.TOWER_KEY, Items.key("tower"));
        if (radio) spread(w, CampItemSpots.BATTERY_A, Items.battery());
        if (g.cfg.escapeHelicopter) spread(w, CampItemSpots.BATTERY_A, Items.tape());
        spread(w, CampItemSpots.EXIT_KEYS, Items.key("exit"), Items.key("boat"));
        pickup(w, CampItemSpots.DIRECTOR_KEY, Items.key("director"));
        spread(w, CampItemSpots.COUNSELOR_ROOMS, radio ? Items.battery() : Items.pills(), Items.key("medpoint"));
        spread(w, CampItemSpots.MAIN_BUILDING, radio ? Items.battery() : Items.pills(), Items.key("electric"));
        if (g.cfg.escapeBoat) spread(w, CampItemSpots.MOTOR_PARTS, Items.motorPart("body"), Items.motorPart("part_1"),
                Items.motorPart("part_2"), Items.motorPart("part_3"));
    }

    /** Puts every item into its own random group, at a random position inside the group. */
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
        if (e != null && d != null) g.objs.put(e.getUuid(), new Obj("pickup", stack, d.getUuid(), null));
    }

    /** Interaction size {width, height} per item model, as in the datapack. */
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
}
