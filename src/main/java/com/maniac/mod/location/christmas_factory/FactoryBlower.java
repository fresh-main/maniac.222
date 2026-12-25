package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import com.maniac.mod.game.lever.FreezeEffect;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;

public final class FactoryBlower {
    private static final String KIND = "factory_blower:";
    private static final int FREEZE_TICKS = 100;
    private static final double RANGE = 5, RADIUS = 1.5;
    private static final DustParticleEffect AIR = new DustParticleEffect(0x40BFFF, 1.15f);
    private final Game g;
    private final Map<String, Device> devices = new LinkedHashMap<>();
    private final Map<BlockPos, BlockState> original = new HashMap<>();
    private final Map<UUID, Integer> exposure = new HashMap<>();
    private final Set<UUID> frozen = new HashSet<>();
    private final Map<UUID, Long> charges = new HashMap<>();
    private final List<Fork> forks = new ArrayList<>();

    private static final class Device {
        final Vec3d pos, direction;
        final Set<BlockPos> hatches = new HashSet<>();
        UUID hitbox;
        boolean active = true;
        Device(Vec3d pos, Vec3d direction) { this.pos = pos; this.direction = direction; }
        Box target() { return new Box(pos.x - 0.6, pos.y, pos.z - 0.6, pos.x + 0.6, pos.y + 1.5, pos.z + 0.6); }
    }

    private static final class Fork {
        Vec3d pos, velocity;
        final UUID display;
        int life = 60;
        Fork(Vec3d pos, Vec3d velocity, UUID display) {
            this.pos = pos; this.velocity = velocity; this.display = display;
        }
    }

    public FactoryBlower(Game g) { this.g = g; }

    public void spawn(ServerWorld w) {
        Map<String, String> settings = new LinkedHashMap<>();
        if (g.cfg.factoryBlower != null && !g.cfg.factoryBlower.isBlank())
            settings.put("default", g.cfg.factoryBlower);
        if (g.cfg.factoryBlowers != null) settings.putAll(g.cfg.factoryBlowers);
        for (var entry : settings.entrySet()) {
            String[] parts = entry.getValue().split(",");
            if (parts.length != 5) continue;
            try {
                Vec3d pos = new Vec3d(Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]));
                Vec3d dir = Vec3d.fromPolar(Float.parseFloat(parts[4]), Float.parseFloat(parts[3])).normalize();
                Device d = new Device(pos, dir);
                var hit = Ents.interaction(w, pos, 1.2f, 1.5f);
                if (hit != null) {
                    d.hitbox = hit.getUuid();
                    g.objs.put(d.hitbox, new Game.Obj(KIND + entry.getKey(), net.minecraft.item.ItemStack.EMPTY, null, null));
                }
                devices.put(entry.getKey(), d);
                BlockPos center = BlockPos.ofFloored(pos);
                List<BlockPos> nearbyHatches = new ArrayList<>();
                for (BlockPos q : BlockPos.iterate(center.add(-2, -2, -2), center.add(2, 2, 2))) {
                    if (q.getSquaredDistance(center) <= 4 && w.getBlockState(q).isOf(Blocks.IRON_TRAPDOOR))
                        nearbyHatches.add(q.toImmutable());
                }
                nearbyHatches.sort(Comparator.comparingDouble((BlockPos q) -> q.getSquaredDistance(center))
                        .thenComparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
                for (BlockPos key : nearbyHatches.stream().limit(4).toList()) {
                    d.hatches.add(key);
                    if (original.containsKey(key)) continue;
                    BlockState state = w.getBlockState(key);
                    original.put(key, state);
                }
            } catch (NumberFormatException ignored) {}
        }
    }

    public ActionResult use(ServerPlayerEntity p, Game.Obj obj) {
        if (!obj.kind().startsWith(KIND)) return null;
        Device d = devices.get(obj.kind().substring(KIND.length()));
        g.notice(p, d == null || !d.active ? "Поток остановлен" : "Поток слишком сильный", 0);
        return ActionResult.SUCCESS;
    }

    public void forkAction(ServerPlayerEntity p, boolean charging) {
        UUID id = p.getUuid();
        boolean valid = (g.role(p) == Game.Role.PEACEFUL || g.role(p) == Game.Role.POLICE)
                && g.st(p).stun <= 0 && Items.mid(g.held(p)).equals("factory_fork");
        if (charging) {
            if (valid) charges.put(id, g.currentTick());
            return;
        }
        Long start = charges.remove(id);
        if (!valid || start == null) return;
        long ticks = g.currentTick() - start;
        if (ticks < 10) { g.notice(p, "Удерживайте ПКМ для зарядки", 3); return; }
        double speed = 0.6 + Math.min(ticks, 40) / 40.0 * 1.4;
        Vec3d at = p.getEyePos().add(p.getRotationVec(1).multiply(0.7));
        Vec3d velocity = p.getRotationVec(1).multiply(speed);
        var display = Ents.display(g.world(), at, Items.factoryFork(), ModelTransformationMode.FIXED,
                p.getYaw(), null, new Quaternionf().rotateX((float) Math.toRadians(p.getPitch())), new Vector3f(1));
        if (display == null) return;
        g.consumeHeld(p);
        forks.add(new Fork(at, velocity, display.getUuid()));
    }

    private void stop(ServerWorld w, Device d) {
        d.active = false;
        for (BlockPos q : d.hatches) {
            boolean shared = devices.values().stream().anyMatch(other -> other.active && other.hatches.contains(q));
            if (!shared && original.containsKey(q))
                w.setBlockState(q, original.get(q), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
        }
        Ents.playAt(w, d.pos, "minecraft:block.anvil.land", 1, 1);
        g.noticeAll("Поток воздуха остановлен!", 1);
    }

    private void tickForks(ServerWorld w) {
        var it = forks.iterator();
        while (it.hasNext()) {
            Fork f = it.next();
            Vec3d next = f.pos.add(f.velocity);
            var block = w.raycast(new RaycastContext(f.pos, next, RaycastContext.ShapeType.COLLIDER,
                    RaycastContext.FluidHandling.NONE, ShapeContext.absent()));
            Vec3d end = block.getType() == HitResult.Type.MISS ? next : block.getPos();
            Device hit = null;
            double nearest = Double.POSITIVE_INFINITY;
            for (Device d : devices.values()) {
                if (!d.active) continue;
                var intersection = d.target().raycast(f.pos, end);
                if (intersection.isPresent()) {
                    double distance = intersection.get().squaredDistanceTo(f.pos);
                    if (distance < nearest) { nearest = distance; hit = d; }
                }
            }
            if (hit != null) {
                stop(w, hit);
                Ents.kill(w, f.display);
                it.remove();
                continue;
            }
            if (block.getType() != HitResult.Type.MISS || --f.life <= 0) {
                Ents.kill(w, f.display);
                w.spawnEntity(new ItemEntity(w, end.x, end.y, end.z, Items.factoryFork()));
                it.remove();
                continue;
            }
            f.pos = next;
            f.velocity = f.velocity.add(0, -0.035, 0);
            if (w.getEntity(f.display) instanceof DisplayEntity display) display.setPosition(next);
        }
    }

    public void tick(ServerWorld w) {
        tickForks(w);
        if (g.currentTick() % 20 == 0) {
            boolean open = (g.currentTick() / 20) % 2 == 0;
            Set<BlockPos> updated = new HashSet<>();
            for (Device d : devices.values()) {
                if (!d.active) continue;
                for (BlockPos q : d.hatches) {
                    if (!updated.add(q)) continue;
                    BlockState state = w.getBlockState(q);
                    if (state.isOf(Blocks.IRON_TRAPDOOR) && state.get(TrapdoorBlock.OPEN) != open)
                        w.setBlockState(q, state.with(TrapdoorBlock.OPEN, open), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
                }
            }
        }
        for (Device d : devices.values()) {
            if (d.active) continue;
            for (ServerPlayerEntity p : new ArrayList<>(w.getPlayers())) {
                if ((g.role(p) == Game.Role.PEACEFUL || g.role(p) == Game.Role.POLICE)
                        && d.target().intersects(p.getBoundingBox())) {
                    if (g.vents.isPlayerInVent(p.getUuid())) g.vents.evict(p.getUuid());
                    g.escape(p, "через вентиляцию");
                }
            }
        }
        for (Device d : devices.values()) {
            if (!d.active) continue;
            Vec3d start = d.pos.add(0, 0.8, 0);
            for (int i = 1; i <= 5; i++) {
                Vec3d point = start.add(d.direction.multiply(i));
                if (g.currentTick() % 3 == 0)
                    w.spawnParticles(AIR, point.x, point.y, point.z, 12, 0.65, 0.65, 0.65, 0);
            }
        }
        Set<UUID> inside = new HashSet<>();
        for (ServerPlayerEntity p : w.getPlayers()) {
            if (p.isSpectator()) continue;
            Device stream = null;
            for (Device d : devices.values()) {
                if (!d.active) continue;
                Vec3d relative = p.getPos().add(0, 0.8, 0).subtract(d.pos.add(0, 0.8, 0));
                double forward = relative.dotProduct(d.direction);
                if (forward >= 0 && forward <= RANGE &&
                        relative.subtract(d.direction.multiply(forward)).lengthSquared() <= RADIUS * RADIUS) {
                    stream = d;
                    break;
                }
            }
            if (stream == null) continue;
            p.setVelocity(p.getVelocity().add(stream.direction.multiply(0.12)));
            p.velocityModified = true;
            if (g.role(p) != Game.Role.PEACEFUL && g.role(p) != Game.Role.POLICE) continue;
            UUID id = p.getUuid();
            inside.add(id);
            if (frozen.contains(id)) continue;
            int ticks = exposure.merge(id, 1, Integer::sum);
            p.setFrozenTicks(Math.min(139, ticks * 139 / FREEZE_TICKS));
            if (ticks >= FREEZE_TICKS) {
                FreezeEffect.finishFreeze(g, p, null);
                exposure.remove(id);
                frozen.add(id);
            }
        }
        for (UUID id : new HashSet<>(exposure.keySet())) {
            if (inside.contains(id)) continue;
            exposure.remove(id);
            var p = w.getPlayerByUuid(id);
            if (p != null) p.setFrozenTicks(0);
        }
        frozen.removeIf(id -> !inside.contains(id));
    }

    public void reset(ServerWorld w) {
        for (Fork f : forks) Ents.kill(w, f.display);
        forks.clear();
        charges.clear();
        original.forEach((q, state) -> w.setBlockState(q, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE));
        original.clear();
        for (Device d : devices.values()) {
            Ents.kill(w, d.hitbox);
            if (d.hitbox != null) g.objs.remove(d.hitbox);
        }
        devices.clear();
        exposure.clear();
        frozen.clear();
    }
}
