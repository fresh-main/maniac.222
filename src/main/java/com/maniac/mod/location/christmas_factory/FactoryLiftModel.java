package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/** Standalone lift model, independent of the ventilation device. */
public final class FactoryLiftModel {
    private static final String KIND = "factory_lift", HOLD = "factory_lift_break";
    private final Game g;
    private UUID display, hitbox;
    private boolean broken;

    public FactoryLiftModel(Game g) { this.g = g; }

    public void spawn(ServerWorld w) {
        String[] parts = g.cfg.factoryLift.split(",");
        if (parts.length != 4) return;
        try {
            Vec3d pos = new Vec3d(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]));
            float yaw = Float.parseFloat(parts[3]);
            pos = pos.add(0, 10.0 / 16.0, 0);
            var entity = Ents.display(w, pos, g.model("podemnik"), ModelTransformationMode.FIXED,
                    yaw, null, new Quaternionf(), new Vector3f(2));
            if (entity != null) display = entity.getUuid();
            var hit = Ents.interaction(w, pos, 3.6f, 3.6f);
            if (hit != null) {
                hitbox = hit.getUuid();
                g.objs.put(hitbox, new Game.Obj(KIND, net.minecraft.item.ItemStack.EMPTY, display, null));
            }
        } catch (NumberFormatException ignored) {}
    }

    private boolean crowbar(ServerPlayerEntity p) {
        var held = g.held(p);
        return Items.mid(held).equals("key") && Items.data(held).getString("key").equals("crowbar");
    }

    public ActionResult use(ServerPlayerEntity p, Game.PState s, Game.Obj obj) {
        if (!KIND.equals(obj.kind())) return null;
        if (s.role != Game.Role.PEACEFUL && s.role != Game.Role.POLICE) return ActionResult.FAIL;
        if (broken) g.notice(p, "Подъёмник уже сломан", 0);
        else if (!crowbar(p)) g.notice(p, "Нужна монтировка", 3);
        else g.hold(p, s, HOLD, 60, "Разборка подъёмника");
        return ActionResult.SUCCESS;
    }

    public void onHoldComplete(ServerPlayerEntity p, String key) {
        if (!HOLD.equals(key) || broken || !crowbar(p)) return;
        var role = g.role(p);
        if (role != Game.Role.PEACEFUL && role != Game.Role.POLICE) return;
        broken = true;
        if (display != null && g.world().getEntity(display) instanceof DisplayEntity.ItemDisplayEntity d)
            d.setItemStack(g.model("podemnik_broken"));
        g.spendCrowbar(p, g.held(p), 2);
        p.getInventory().offerOrDrop(Items.factoryFork());
        g.notice(p, "Вы получили вилы подъёмника", 1);
    }

    public void reset(ServerWorld w) {
        Ents.kill(w, display);
        Ents.kill(w, hitbox);
        if (hitbox != null) g.objs.remove(hitbox);
        display = hitbox = null;
        broken = false;
    }
}
