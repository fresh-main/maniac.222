package com.maniac.mod.game.lever;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Game.Role;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Two independent basement levers that only the maniac can pull: "vents" locks the vent exits for 10 seconds,
 * "cold" starts the freeze countdown. Each lever has its own 60 second cooldown counted from the press.
 */
public final class LeverController {
    public static final String VENTS = "vents";
    public static final String COLD = "cold";
    static final List<String> IDS = List.of(VENTS, COLD);
    static final int RESET_TICKS = 200;
    static final int ANIM_TICKS = 10;
    static final float UP = -30f;
    static final float DOWN = 75f;
    static final float ROD = 0.6f;
    static final float LABEL_HEIGHT = 1.5f;

    static final class Lever {
        final String id;
        final Vec3d pos;
        final float yaw;
        UUID handle;
        final List<UUID> labels = new ArrayList<>();
        boolean down;
        int resetIn;

        Lever(String id, Vec3d pos, float yaw) {
            this.id = id;
            this.pos = pos;
            this.yaw = yaw;
        }
    }

    final Game g;
    final CooldownManager cooldowns = new CooldownManager();
    final FreezeEffect freeze;
    final Map<String, Lever> levers = new LinkedHashMap<>();
    final Map<UUID, String> hitboxes = new HashMap<>();

    public LeverController(Game g) {
        this.g = g;
        this.freeze = new FreezeEffect(g);
    }

    // ------------------------------------------------------------------ API

    public boolean canActivate(String leverId, UUID playerId) {
        return g.roleOf(playerId) == Role.MANIAC && levers.containsKey(leverId)
                && cooldowns.isReady(leverId, now());
    }

    /** Called when a lever is pulled. Returns false when the press was refused. */
    public boolean onLeverActivated(String leverId, ServerPlayerEntity player) {
        if (!canActivate(leverId, player.getUuid())) return false;
        Lever l = levers.get(leverId);
        cooldowns.markActivated(leverId, now());
        l.down = true;
        l.resetIn = RESET_TICKS;
        animate(g.world(), l, true);
        if (leverId.equals(VENTS)) g.vents.lockVents(true);
        else freeze.start(l.pos, player.getUuid());
        return true;
    }

    public boolean placed(String leverId) {
        return levers.containsKey(leverId);
    }

    /** Ticks until the lever goes back up (0 when it is up). */
    public int activeLeft(String leverId) {
        Lever l = levers.get(leverId);
        return l != null && l.down ? l.resetIn : 0;
    }

    public int cooldownLeft(String leverId) {
        return cooldowns.remainingTicks(leverId, now());
    }

    // ------------------------------------------------------------------ interaction

    public ActionResult onUse(ServerPlayerEntity p, Entity e) {
        String id = hitboxes.get(e.getUuid());
        if (id == null || !g.running()) return null;
        if (g.role(p) != Role.MANIAC) {
            if (!g.throttled(p, "lever_locked")) p.sendMessage(Text.literal("Недоступно").formatted(Formatting.GRAY), true);
            return ActionResult.SUCCESS;
        }
        if (!onLeverActivated(id, p)) {
            int left = cooldowns.remainingTicks(id, now());
            if (left > 0 && !g.throttled(p, "lever_cd_" + id)) {
                p.sendMessage(Text.literal("Рычаг перезаряжается: " + (left / 20 + 1) + " с").formatted(Formatting.GRAY), true);
            }
        }
        return ActionResult.SUCCESS;
    }

    // ------------------------------------------------------------------ lifecycle

    public void spawn(ServerWorld w) {
        cooldowns.clear();
        for (String id : IDS) spawnLever(w, id);
    }

    public void reset(ServerWorld w) {
        for (String id : List.copyOf(levers.keySet())) removeLever(w, id);
        freeze.reset();
        cooldowns.clear();
    }

    public void tick(ServerWorld w) {
        freeze.tick();
        for (Lever l : levers.values()) {
            if (!l.down || --l.resetIn > 0) continue;
            l.down = false;
            animate(w, l, false);
            if (l.id.equals(VENTS)) g.vents.lockVents(false);
        }
    }

    public void place(String id, Vec3d pos, float yaw) {
        String value = String.format(Locale.ROOT, "%.3f,%.3f,%.3f,%.1f", pos.x, pos.y, pos.z, yaw);
        if (id.equals(VENTS)) g.cfg.leverVents = value;
        else g.cfg.leverCold = value;
        g.cfg.save();
        if (!g.running()) return;
        ServerWorld w = g.world();
        removeLever(w, id);
        spawnLever(w, id);
    }

    // ------------------------------------------------------------------ entities

    void spawnLever(ServerWorld w, String id) {
        String[] a = (id.equals(VENTS) ? g.cfg.leverVents : g.cfg.leverCold).split(",");
        if (a.length != 4) return;
        Vec3d pos;
        float yaw;
        try {
            pos = new Vec3d(Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]));
            yaw = Float.parseFloat(a[3]);
        } catch (NumberFormatException ex) {
            return;
        }
        Lever l = new Lever(id, pos, yaw);
        spawnBlock(w, pos, yaw, Blocks.IRON_BLOCK.getDefaultState(),
                new AffineTransformation(new Vector3f(-0.225f, 0, -0.225f), new Quaternionf(), new Vector3f(0.45f, 0.12f, 0.45f), new Quaternionf()));
        DisplayEntity.BlockDisplayEntity handle = spawnBlock(w, pos, yaw, Blocks.LIGHTNING_ROD.getDefaultState(), handleTransform(UP));
        if (handle != null) l.handle = handle.getUuid();
        InteractionEntity hitbox = Ents.interaction(w, pos, 0.7f, 0.9f);
        if (hitbox != null) hitboxes.put(hitbox.getUuid(), id);
        label(w, l, pos.add(0, LABEL_HEIGHT, 0), id.equals(VENTS) ? "закрыть\nвентиляцию" : "заморозка");
        levers.put(id, l);
    }

    /** White text with a black outline, made of four black copies shifted by about one text pixel. */
    void label(ServerWorld w, Lever l, Vec3d at, String text) {
        float o = 0.013f;
        float[][] shifts = {{o, o}, {-o, o}, {o, -o}, {-o, -o}};
        for (float[] sh : shifts) textDisplay(w, l, at, Text.literal(text).formatted(Formatting.BLACK), new Vector3f(sh[0], sh[1], 0));
        textDisplay(w, l, at, Text.literal(text).formatted(Formatting.WHITE), new Vector3f(0, 0, 0.003f));
    }

    void textDisplay(ServerWorld w, Lever l, Vec3d at, Text text, Vector3f offset) {
        var e = EntityType.TEXT_DISPLAY.create(w, SpawnReason.COMMAND);
        if (e == null) return;
        e.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
        e.setText(text);
        e.setBackground(0);
        e.setBillboardMode(DisplayEntity.BillboardMode.CENTER);
        e.setTransformation(new AffineTransformation(offset, new Quaternionf(), new Vector3f(0.6f, 0.6f, 0.6f), new Quaternionf()));
        e.addCommandTag(Ents.TAG);
        w.spawnEntity(e);
        l.labels.add(e.getUuid());
    }

    void removeLever(ServerWorld w, String id) {
        Lever l = levers.remove(id);
        if (l != null) {
            Ents.kill(w, l.handle);
            for (UUID label : l.labels) Ents.kill(w, label);
        }
        hitboxes.entrySet().removeIf(e -> {
            if (!e.getValue().equals(id)) return false;
            Ents.kill(w, e.getKey());
            return true;
        });
    }

    void animate(ServerWorld w, Lever l, boolean down) {
        Entity e = l.handle == null ? null : w.getEntity(l.handle);
        if (!(e instanceof DisplayEntity.BlockDisplayEntity d)) return;
        d.setStartInterpolation(0);
        d.setInterpolationDuration(ANIM_TICKS);
        d.setTransformation(handleTransform(down ? DOWN : UP));
    }

    static AffineTransformation handleTransform(float angleDeg) {
        Quaternionf rotation = new Quaternionf().rotationX((float) Math.toRadians(angleDeg));
        Vector3f pivotOffset = new Vector3f(0.5f * ROD, 0, 0.5f * ROD);
        rotation.transform(pivotOffset);
        Vector3f translation = new Vector3f(0, 0.12f, 0).sub(pivotOffset);
        return new AffineTransformation(translation, rotation, new Vector3f(ROD, ROD, ROD), new Quaternionf());
    }

    static DisplayEntity.BlockDisplayEntity spawnBlock(ServerWorld w, Vec3d pos, float yaw, BlockState state, AffineTransformation t) {
        var e = EntityType.BLOCK_DISPLAY.create(w, SpawnReason.COMMAND);
        if (e == null) return null;
        e.refreshPositionAndAngles(pos.x, pos.y, pos.z, yaw, 0);
        e.setBlockState(state);
        e.setTransformation(t);
        e.addCommandTag(Ents.TAG);
        w.spawnEntity(e);
        return e;
    }

    int now() {
        return g.world().getServer().getTicks();
    }
}
