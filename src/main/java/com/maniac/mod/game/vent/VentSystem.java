package com.maniac.mod.game.vent;

import java.util.ArrayDeque;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.Blocks;
import net.minecraft.block.BlockState;
import org.joml.Vector3f;
import org.joml.Quaternionf;
import net.minecraft.item.ModelTransformationMode;
import com.maniac.mod.game.Crawl;
import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Game.PState;
import com.maniac.mod.game.Game.Role;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ventilation network of entity blocks. A survivor enters through the front of a block and crawls through the
 * tunnel that connects the back points of linked blocks; exits can be locked from outside with {@link #lockVents}.
 */
public final class VentSystem {
    static final String BLOCK_TAG = "vent_block";
    static final String ID_TAG = "vent_id_";
    static final int ENTER_TICKS = 15;
    static final double CORRIDOR = 0.75;
    static final double HOLD = 0.45;
    static final double EXIT_REACH = 2.2;
    static final float LOOK_LIMIT = 75f;
    static final float MODEL_YAW_OFFSET = 180f;

    record Segment(VentBlock a, VentBlock b) {}

    record Hit(Segment seg, Vec3d point, double dist) {}

    static final class Session {
        public Vec3d anchor;
        public double axis;
        VentBlock entry;
        boolean inside;
        int timer = ENTER_TICKS;
        Vec3d from;
    }

    final Game g;
    final Map<String, VentBlock> blocks = new LinkedHashMap<>();
    final Map<UUID, Session> sessions = new HashMap<>();
    boolean locked;

    public VentSystem(Game g) {
        this.g = g;
    }

    public void load(java.nio.file.Path file) {
        blocks.clear();
        sessions.clear();
        VentStore.open(file);
        for (VentBlock b : VentStore.load()) {
            if (b.id == null) continue;
            if (b.neighbors == null) b.neighbors = new ArrayList<>();
            blocks.put(b.id, b);
        }
    }

    // ------------------------------------------------------------------ public API

    public void lockVents(boolean value) {
        locked = value;
    }

    public boolean isLocked() {
        return locked;
    }

    public boolean isPlayerInVent(UUID playerId) {
        Session s = sessions.get(playerId);
        return s != null && s.inside;
    }

    public List<ServerPlayerEntity> getPlayersInVent() {
        List<ServerPlayerEntity> out = new ArrayList<>();
        for (ServerPlayerEntity p : g.online()) if (isPlayerInVent(p.getUuid())) out.add(p);
        return out;
    }

    /** Everyone whose position lies on a tunnel between back points, whether or not a session is running. */
    public List<UUID> getPlayersInVentZone() {
        List<UUID> out = new ArrayList<>();
        for (ServerPlayerEntity p : g.online()) if (!p.isSpectator() && inZone(p.getPos())) out.add(p.getUuid());
        return out;
    }

    public List<UUID> getPlayersNearLever(Vec3d leverPos, float radius) {
        List<UUID> out = new ArrayList<>();
        for (ServerPlayerEntity p : g.online()) {
            if (!p.isSpectator() && p.getPos().distanceTo(leverPos) <= radius) out.add(p.getUuid());
        }
        return out;
    }

    public boolean inZone(Vec3d pos) {
        Hit h = nearest(pos);
        return h != null && h.dist() <= CORRIDOR;
    }

    // ------------------------------------------------------------------ editing

    public boolean add(String id, Vec3d front, float yaw, boolean exitLocked) {
        if (blocks.containsKey(id)) return false;
        VentBlock b = new VentBlock();
        b.id = id;
        b.fx = front.x; b.fy = front.y; b.fz = front.z;
        b.yaw = yaw;
        b.exitLocked = exitLocked;
        Vec3d back = front.add(b.direction().multiply(1.6));
        b.bx = back.x; b.by = back.y; b.bz = back.z;
        blocks.put(id, b);
        save();
        if (g.running()) spawnBlock(g.world(), b);
        return true;
    }

    public boolean setBack(String id, Vec3d back) {
        VentBlock b = blocks.get(id);
        if (b == null) return false;
        b.bx = back.x; b.by = back.y; b.bz = back.z;
        save();
        return true;
    }

    public boolean link(String a, String b, boolean connect) {
        VentBlock x = blocks.get(a), y = blocks.get(b);
        if (x == null || y == null || x == y) return false;
        if (connect) {
            if (!x.neighbors.contains(b)) x.neighbors.add(b);
            if (!y.neighbors.contains(a)) y.neighbors.add(a);
        } else {
            x.neighbors.remove(b);
            y.neighbors.remove(a);
        }
        save();
        return true;
    }

    public boolean remove(String id) {
        VentBlock b = blocks.get(id);
        if (b == null) return false;
        if (g.running()) destroy(g.world(), b);
        blocks.remove(id);
        for (VentBlock o : blocks.values()) o.neighbors.remove(id);
        save();
        return true;
    }

    public List<String> describe() {
        List<String> out = new ArrayList<>();
        for (VentBlock b : blocks.values()) {
            out.add(b.id + (b.exitLocked ? " (только вход)" : "") + (b.destroyed ? " (разрушен)" : "") + " → " + (b.neighbors.isEmpty() ? "нет связей" : String.join(", ", b.neighbors)));
        }
        return out;
    }

    void save() {
        VentStore.save(blocks.values());
    }

    // ------------------------------------------------------------------ lifecycle

    public void spawn(ServerWorld w) {
        locked = false;
        for (VentBlock b : blocks.values()) spawnBlock(w, b);
    }

    void spawnBlock(ServerWorld w, VentBlock b) {
        b.destroyed = false;
        InteractionEntity e = Ents.interaction(w, b.center(), 1.0f, 1.0f);
        if (e == null) return;
        e.addCommandTag(BLOCK_TAG);
        e.addCommandTag(ID_TAG + b.id);
        b.hitbox = e.getUuid();
        Vec3d origin = Vec3d.ofCenter(BlockPos.ofFloored(b.center())).add(b.direction().multiply(-4.0 / 16.0));
        var model = Ents.display(w, origin, g.model("vent"), ModelTransformationMode.FIXED, b.yaw + MODEL_YAW_OFFSET,
                null, new Quaternionf(), new Vector3f(1, 1, 1));
        if (model != null) b.model = model.getUuid();
    }

    public void reset(ServerWorld w) {
        for (Map.Entry<UUID, Session> en : sessions.entrySet()) {
            Crawl.set(w.getServer(), en.getKey(), "vent", false);
        }
        sessions.clear();
        for (VentBlock b : blocks.values()) {
            Ents.kill(w, b.hitbox);
            Ents.kill(w, b.model);
            b.hitbox = null;
            b.model = null;
            b.destroyed = false;
        }
        locked = false;
    }

    /** Removes the player from the network without moving them (disconnect, death). */
    public void evict(UUID playerId) {
        Session s = sessions.remove(playerId);
        if (s == null) return;
        Crawl.set(g.world().getServer(), playerId, "vent", false);
    }

    public void evict(ServerPlayerEntity p) {
        evict(p.getUuid());
    }

    ServerPlayerEntity find(UUID id) {
        for (ServerPlayerEntity p : g.online()) if (p.getUuid().equals(id)) return p;
        return null;
    }

    // ------------------------------------------------------------------ interaction

    public ActionResult onUse(ServerPlayerEntity p, Entity e) {
        if (!g.running() || !e.getCommandTags().contains(BLOCK_TAG)) return null;
        VentBlock b = null;
        for (String t : e.getCommandTags()) if (t.startsWith(ID_TAG)) b = blocks.get(t.substring(ID_TAG.length()));
        if (b == null || b.destroyed || !e.getUuid().equals(b.hitbox)) return null;
        Session s = sessions.get(p.getUuid());
        if (s == null) enter(p, b);
        else if (s.inside) leave(p, s, b);
        return ActionResult.SUCCESS;
    }

    void enter(ServerPlayerEntity p, VentBlock b) {
        PState ps = g.st(p);
        if (ps.role != Role.PEACEFUL || ps.stun > 0 || ps.down > 0 || ps.inCam) return;
        if (p.getPos().distanceTo(b.front()) > 3.0) return;
        Session s = new Session();
        s.entry = b;
        s.from = p.getPos();
        Crawl.set(p.server, p.getUuid(), "vent", true);
        sessions.put(p.getUuid(), s);
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, ENTER_TICKS + 5, 6, false, false, false));
        Ents.playAt(g.world(), p.getPos(), "minecraft:block.iron_trapdoor.open", 1, 0.9f);
    }

    void leave(ServerPlayerEntity p, Session s, VentBlock b) {
        if (p.getPos().distanceTo(b.back()) > EXIT_REACH) return;
        if (locked || b.exitLocked) {
            ServerWorld w = g.world();
            Ents.playAt(w, b.center(), "minecraft:block.chain.hit", 1.2f, 0.7f);
            Ents.playAt(w, b.center(), "minecraft:block.iron_trapdoor.close", 0.8f, 0.6f);
            p.sendMessage(Text.literal("Выход закрыт").formatted(Formatting.RED, Formatting.BOLD), true);
            return;
        }
        exit(p, s, b.front(), b.yaw + 180f);
    }

    void exit(ServerPlayerEntity p, Session s, Vec3d at, float yaw) {
        ServerWorld w = g.world();
        release(p, s);
        p.teleport(w, at.x, at.y, at.z, Set.of(), yaw, 0, true);
        Ents.playAt(w, at, "minecraft:block.iron_trapdoor.open", 1, 1.1f);
    }

    void release(ServerPlayerEntity p, Session s) {
        sessions.remove(p.getUuid());
        Crawl.set(p.server, p.getUuid(), "vent", false);
        p.removeStatusEffect(StatusEffects.SLOWNESS);
        if (s.inside && g.role(p) == Role.PEACEFUL) g.joinTeam(p, "peaceful");
    }

    // ------------------------------------------------------------------ tick

    public void tick(ServerWorld w) {
        if (blocks.isEmpty()) return;
        checkDestroyed(w);
        if (sessions.isEmpty()) return;
        Map<UUID, ServerPlayerEntity> online = new HashMap<>();
        for (ServerPlayerEntity p : g.online()) online.put(p.getUuid(), p);
        for (Map.Entry<UUID, Session> en : new ArrayList<>(sessions.entrySet())) {
            ServerPlayerEntity p = online.get(en.getKey());
            Session s = en.getValue();
            if (p == null || g.role(p) != Role.PEACEFUL) {
                sessions.remove(en.getKey());
                Crawl.set(w.getServer(), en.getKey(), "vent", false);
                continue;
            }
            if (!s.inside) {
                if (--s.timer <= 0) enterTunnel(w, p, s);
                continue;
            }
        }
    }

    void enterTunnel(ServerWorld w, ServerPlayerEntity p, Session s) {
        VentBlock b = s.entry;
        if (b.destroyed) {
            release(p, s);
            return;
        }
        Vec3d back = b.back();
        p.teleport(w, back.x, back.y, back.z, Set.of(), b.yaw, 0, true);
        s.inside = true;
        Crawl.set(p.server, p.getUuid(), "vent", false);
        g.joinTeam(p, "vent");
        Ents.playAt(w, back, "minecraft:block.iron_trapdoor.close", 0.8f, 1.2f);
        p.sendMessage(Text.literal("Вы в вентиляции").formatted(Formatting.GRAY), true);
    }

    // ------------------------------------------------------------------ destroyed blocks

    void checkDestroyed(ServerWorld w) {
        for (VentBlock b : blocks.values()) {
            if (b.hitbox == null || b.destroyed) continue;
            Vec3d c = b.center();
            if (!w.isChunkLoaded(MathHelper.floor(c.x) >> 4, MathHelper.floor(c.z) >> 4)) continue;
            Entity e = w.getEntity(b.hitbox);
            if (e == null || e.isRemoved()) destroy(w, b);
        }
    }

    void destroy(ServerWorld w, VentBlock b) {
        List<UUID> affected = new ArrayList<>();
        for (Map.Entry<UUID, Session> en : sessions.entrySet()) {
            ServerPlayerEntity p = g.online().stream().filter(o -> o.getUuid().equals(en.getKey())).findFirst().orElse(null);
            if (p == null) continue;
            if (en.getValue().entry == b || touches(p.getPos(), b)) affected.add(en.getKey());
        }
        b.destroyed = true;
        Ents.kill(w, b.hitbox);
        Ents.kill(w, b.model);
        b.hitbox = null;
        b.model = null;
        for (UUID id : affected) {
            Session s = sessions.get(id);
            ServerPlayerEntity p = g.online().stream().filter(o -> o.getUuid().equals(id)).findFirst().orElse(null);
            if (s != null && p != null) evacuate(w, p, s);
        }
    }

    boolean touches(Vec3d pos, VentBlock b) {
        if (pos.distanceTo(b.back()) <= 2.5) return true;
        for (String n : b.neighbors) {
            VentBlock o = blocks.get(n);
            if (o != null && pos.distanceTo(closest(pos, b.back(), o.back())) <= CORRIDOR) return true;
        }
        return false;
    }

    void evacuate(ServerWorld w, ServerPlayerEntity p, Session s) {
        VentBlock best = null;
        double bestDist = Double.MAX_VALUE;
        for (VentBlock b : blocks.values()) {
            if (b.destroyed || b.exitLocked || b.hitbox == null) continue;
            double d = p.getPos().distanceTo(b.back());
            if (d < bestDist) { bestDist = d; best = b; }
        }
        if (best != null) {
            p.sendMessage(Text.literal("Вентиляция повреждена — вы эвакуированы").formatted(Formatting.YELLOW), true);
            exit(p, s, best.front(), best.yaw + 180f);
        } else if (s.entry != null && !s.entry.exitLocked) {
            p.sendMessage(Text.literal("Вентиляция повреждена — вы эвакуированы").formatted(Formatting.YELLOW), true);
            exit(p, s, s.from, p.getYaw());
        } else {
            p.sendMessage(Text.literal("Выход закрыт. Ищите другой выход из вентиляции").formatted(Formatting.YELLOW), true);
        }
    }

    // ------------------------------------------------------------------ geometry

    List<Segment> segments() {
        List<Segment> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (VentBlock a : blocks.values()) {
            if (a.destroyed) continue;
            out.add(new Segment(a, a));
            for (String n : a.neighbors) {
                VentBlock b = blocks.get(n);
                if (b == null || b.destroyed) continue;
                String key = a.id.compareTo(b.id) < 0 ? a.id + "|" + b.id : b.id + "|" + a.id;
                if (seen.add(key)) out.add(new Segment(a, b));
            }
        }
        return out;
    }

    Hit nearest(Vec3d pos) {
        Hit best = null;
        for (Segment seg : segments()) {
            Vec3d point = closest(pos, seg.a().back(), seg.b().back());
            double d = pos.distanceTo(point);
            if (best == null || d < best.dist()) best = new Hit(seg, point, d);
        }
        return best;
    }

    static Vec3d closest(Vec3d p, Vec3d a, Vec3d b) {
        Vec3d ab = b.subtract(a);
        double len2 = ab.lengthSquared();
        if (len2 < 1.0E-6) return a;
        double t = Math.max(0, Math.min(1, p.subtract(a).dotProduct(ab) / len2));
        return a.add(ab.multiply(t));
    }

    static float segmentYaw(Segment seg) {
        Vec3d d = seg.b().back().subtract(seg.a().back());
        if (d.x * d.x + d.z * d.z < 1.0E-4) return seg.a().yaw;
        return (float) Math.toDegrees(Math.atan2(-d.x, d.z));
    }
}
