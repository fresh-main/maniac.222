package com.maniac.mod.location.camp;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game.Obj;
import com.maniac.mod.game.Game.Role;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import java.util.*;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/** Item generator of the camp: distributes keys, fuel, tools, medkits and radio/boat parts over the map. */
public final class CampItems {
    final Game g;

    public CampItems(Game g) {
        this.g = g;
    }

    public void generate(ServerWorld w) {
        int peaceful = g.withRole(Role.PEACEFUL).size();
        spread(w, Camp.groups(Camp.GUARD_KEY), Items.key("guard"));
        spread(w, Camp.groups(Camp.FUEL), Items.fuel(), Items.fuel(), Items.fuel(), Items.fuel(), Items.fuel(), Items.fuel(),
                Items.fuel(), Items.fuel(), Items.fuel());
        spread(w, Camp.groups(Camp.SCREWDRIVER), Items.screwdriver());
        spread(w, Camp.groups(Camp.CROWBAR), Items.crowbar(), Items.crowbar());
        spread(w, Camp.groups(Camp.OFFICE_KEYS), Items.key("library"), Items.key("generator"), Items.key("secretary"),
                Items.key("kitchen"), Items.key("generator"));
        int medkits = Math.min(g.cfg.maxMedkits, Math.max(2, peaceful * g.cfg.medkitsPerPlayer));
        ItemStack[] pills = new ItemStack[medkits];
        Arrays.setAll(pills, i -> Items.pills());
        spread(w, Camp.groups(Camp.MEDKITS), pills);
        for (List<BlockPos> g : Camp.groups(Camp.BIG_MEDKITS)) pickup(w, g.get(0), Items.medkit());
        spread(w, Camp.groups(Camp.WORKSHOP_KEY), Items.key("workshop"));
        spread(w, Camp.groups(Camp.COUNSELOR_KEYS), Items.key("counselor"), Items.key("counselor"), Items.key("counselor"),
                Items.key("counselor"), Items.key("counselor"));
        spread(w, Camp.groups(Camp.TOWER_KEY), Items.key("tower"));
        if (g.cfg.escapeRadio) spread(w, Camp.groups(Camp.BATTERY_A), Items.battery());
        spread(w, Camp.groups(Camp.EXIT_KEYS), Items.key("exit"), Items.key("boat"));
        pickup(w, Camp.DIRECTOR_KEY, Items.key("director"));
        spread(w, Camp.groups(Camp.COUNSELOR_ROOMS), g.cfg.escapeRadio ? Items.battery() : Items.pills(), Items.key("medpoint"));
        spread(w, Camp.groups(Camp.MAIN_BUILDING), g.cfg.escapeRadio ? Items.battery() : Items.pills(), Items.key("electric"));
        if (g.cfg.escapeBoat) spread(w, Camp.groups(Camp.MOTOR_PARTS), Items.motorPart("body"), Items.motorPart("part_1"),
                Items.motorPart("part_2"), Items.motorPart("part_3"));
    }

    /** Places each item into a different random group, at a random position inside the group. */
    void spread(ServerWorld w, List<List<BlockPos>> groups, ItemStack... items) {
        List<List<BlockPos>> pool = new ArrayList<>(groups);
        Collections.shuffle(pool, (Random) w.random);

        for (int i = 0; i < items.length; i++) {
            List<BlockPos> g = pool.get(i % pool.size());
            if (!g.isEmpty()) {
                pickup(w, g.get(w.random.nextInt(g.size())), items[i]);
            }
        }
    }

    void pickup(ServerWorld w, BlockPos pos, ItemStack stack) {
        Vec3d c = Vec3d.ofBottomCenter(pos);
        boolean small = Items.mid(stack).equals("key");
        var d = Ents.item(w, c.add(0, small ? 0.08 : 0.2, 0), stack.copy(), small ? 0.55f : 0.7f, g.rnd.nextInt(360), null);
        InteractionEntity e = Ents.interaction(w, c, small ? 0.6f : 0.7f, small ? 0.25f : 0.6f);
        if (e != null && d != null) g.objs.put(e.getUuid(), new Obj("pickup", stack, d.getUuid(), null));
    }
}
