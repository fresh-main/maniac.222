package com.maniac.mod.game;

import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Direction;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/** Moves the map's existing phone displays and interaction entities as one assembly. */
public final class PhoneSpawns {
    private static final Logger LOG = LoggerFactory.getLogger("maniac/phone");
    private final Game game;
    private final Set<Long> forced = new HashSet<>();
    private Pose destination;
    private int waitTicks;
    private int releaseTicks;

    private record Pose(Vec3d pos, float yaw) {
        static Pose parse(String value) {
            if (value == null) return null;
            String[] parts = value.split(",");
            if (parts.length != 4) return null;
            try {
                double x = Double.parseDouble(parts[0]), y = Double.parseDouble(parts[1]), z = Double.parseDouble(parts[2]);
                float yaw = Float.parseFloat(parts[3]);
                if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Float.isFinite(yaw)) return null;
                return new Pose(new Vec3d(x, y, z), yaw);
            } catch (NumberFormatException ignored) { return null; }
        }

        String encode() {
            return String.format(Locale.ROOT, "%.4f,%.4f,%.4f,%.3f", pos.x, pos.y, pos.z, yaw);
        }
    }

    public PhoneSpawns(Game game) { this.game = game; }

    public Vec3d anchor() {
        Pose pose = Pose.parse(game.cfg.phoneAnchor);
        return pose == null ? null : pose.pos;
    }

    public float anchorYaw() {
        Pose pose = Pose.parse(game.cfg.phoneAnchor);
        return pose == null ? 0 : pose.yaw;
    }

    public boolean moving() { return destination != null; }

    public Map<String, String> variants() {
        if (game.cfg.phoneSpawns == null) game.cfg.phoneSpawns = new LinkedHashMap<>();
        return game.cfg.phoneSpawns.computeIfAbsent(game.cfg.location, k -> new LinkedHashMap<>());
    }

    public boolean add(String id, ServerPlayerEntity player) {
        if (game.running() || variants().containsKey(id)) return false;
        variants().put(id, new Pose(player.getPos(), player.getYaw()).encode());
        game.cfg.save();
        return true;
    }

    /** Save the screen anchor on the face the player is looking at. Existing IDs are updated. */
    public String setWall(String id, ServerPlayerEntity player, double distance) {
        if (game.running() || moving()) return "Остановите игру и дождитесь завершения переноса.";
        if (player.getWorld() != game.world()) return "Перейдите в основной мир.";
        if (!Double.isFinite(distance) || distance < -1 || distance > 1)
            return "Отступ должен быть от -1 до 1 блока.";
        HitResult hit = player.raycast(6, 1.0f, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK)
            return "Наведите прицел на стену в пределах 6 блоков.";
        Direction face = block.getSide();
        if (face.getAxis() == Direction.Axis.Y)
            return "Наведите прицел на боковую грань блока.";
        Vec3d normal = new Vec3d(face.getOffsetX(), 0, face.getOffsetZ());
        Pose pose = new Pose(block.getPos().add(normal.multiply(distance)), face.asRotation());
        variants().put(id, pose.encode());
        game.cfg.save();
        return null;
    }

    public boolean remove(String id) {
        if (game.running() || variants().remove(id) == null) return false;
        game.cfg.save();
        return true;
    }

    public boolean bind(ServerPlayerEntity player) {
        if (game.running() || destination != null || player.getWorld() != game.world()) return false;
        Entity nearest = null;
        double distance = 64;
        for (Entity e : game.world().getOtherEntities(null, player.getBoundingBox().expand(8))) {
            if (!e.getCommandTags().contains("phone_display")) continue;
            double d = e.squaredDistanceTo(player);
            if (d <= distance) { nearest = e; distance = d; }
        }
        if (nearest == null) return false;
        game.cfg.phoneAnchor = new Pose(nearest.getPos(), nearest.getYaw()).encode();
        game.cfg.save();
        return true;
    }

    public boolean preview(String id) {
        if (game.running() || destination != null) return false;
        return request(Pose.parse(variants().get(id)));
    }

    public void randomize() {
        List<Pose> poses = new ArrayList<>();
        for (String value : variants().values()) {
            Pose pose = Pose.parse(value);
            if (pose != null) poses.add(pose);
        }
        if (!poses.isEmpty()) request(poses.get(game.rnd.nextInt(poses.size())));
    }

    private boolean request(Pose pose) {
        if (pose == null || Pose.parse(game.cfg.phoneAnchor) == null) return false;
        cancel();
        destination = pose;
        waitTicks = 0;
        return true;
    }

    private void loadAround(ServerWorld world, Vec3d pos) {
        int cx = ((int) Math.floor(pos.x)) >> 4, cz = ((int) Math.floor(pos.z)) >> 4;
        for (int x = cx - 1; x <= cx + 1; x++) for (int z = cz - 1; z <= cz + 1; z++) {
            long key = ChunkPos.toLong(x, z);
            if (!world.getForcedChunks().contains(key)) {
                world.setChunkForced(x, z, true);
                forced.add(key);
            }
        }
    }

    public void cancel() {
        if (game.server != null) {
            ServerWorld world = game.world();
            for (long key : forced) world.setChunkForced(ChunkPos.getPackedX(key), ChunkPos.getPackedZ(key), false);
        }
        forced.clear();
        destination = null;
        releaseTicks = 0;
    }

    public void tick(ServerWorld world) {
        if (destination == null) return;
        // Keep the destination loaded until entity tracking has caught up with the move.
        if (releaseTicks > 0) {
            if (--releaseTicks == 0) cancel();
            return;
        }
        Pose source = Pose.parse(game.cfg.phoneAnchor);
        if (source == null) { cancel(); return; }
        if (waitTicks++ == 0) {
            loadAround(world, source.pos);
            loadAround(world, destination.pos);
            return;
        }
        // Entity chunks load asynchronously after the tickets have been added.
        if (waitTicks < 20) return;
        List<Entity> group = new ArrayList<>();
        int screens = 0, buttons = 0;
        for (Entity e : world.getOtherEntities(null, new net.minecraft.util.math.Box(source.pos, source.pos).expand(3))) {
            if (e.hasVehicle() || e.squaredDistanceTo(source.pos) > 9) continue;
            Set<String> tags = e.getCommandTags();
            if (tags.contains("phone_display")) screens++;
            if (tags.contains("phone_interaction")) buttons++;
            if (tags.contains("phone") || tags.contains("phone_interaction") || tags.contains("phone_wire_fix")) group.add(e);
        }
        if (screens != 1 || buttons != 13) {
            if (waitTicks < 200) return;
            LOG.warn("Phone move skipped at {}: expected one screen and 13 interactions, found {} and {}. Use /maniac phone_spawn bind near the phone.", source.encode(), screens, buttons);
            cancel();
            return;
        }
        double angle = Math.toRadians(destination.yaw - source.yaw);
        double cos = Math.cos(angle), sin = Math.sin(angle);
        float yawDelta = destination.yaw - source.yaw;
        for (Entity e : group) {
            Vec3d offset = e.getPos().subtract(source.pos);
            Vec3d at = destination.pos.add(cos * offset.x - sin * offset.z, offset.y, sin * offset.x + cos * offset.z);
            e.refreshPositionAndAngles(at.x, at.y, at.z, e.getYaw() + yawDelta, e.getPitch());
        }
        game.cfg.phoneAnchor = destination.encode();
        game.cfg.save();
        LOG.info("Moved {} phone entities to {}", group.size(), destination.encode());
        releaseTicks = 40;
    }
}
