package com.maniac.mod.game;

import com.google.gson.Gson;
import com.mojang.serialization.JsonOps;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Persistent camera placements, keyed by location and number. */
public final class CameraSpawns {
    private static final Gson JSON = new Gson();
    public record Placement(double x, double y, double z, float yaw, float pitch, String profile) {}
    private static final String HEAD = "{\"id\":[2080793942,-524468218,-1541115779,1949756395],"
            + "\"properties\":[{\"name\":\"textures\",\"value\":\"eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTQ0MjJhODJjODk5YTljMTQ1NDM4NGQzMmNjNTRjNGFlN2ExYzRkNzI0MzBlNmU0NDZkNTNiOGIzODVlMzMwIn19fQ==\"}]}";
    private final Game game;
    public CameraSpawns(Game game) { this.game = game; }

    public boolean add(ServerPlayerEntity player, String location, int number) {
        if (game.running() || player.getWorld() != game.world()
                || !(location.equals("camp") || location.equals("christmas_factory"))) return false;
        if (game.cfg.cameraSpawns == null) game.cfg.cameraSpawns = new java.util.LinkedHashMap<>();
        Vec3d pos = player.getEyePos();
        String profile = ProfileComponent.CODEC.encodeStart(JsonOps.INSTANCE,
                new ProfileComponent(player.getGameProfile())).getOrThrow().toString();
        game.cfg.cameraSpawns.put(location + ":" + number, JSON.toJson(
                new Placement(pos.x, pos.y, pos.z, player.getYaw(), player.getPitch(), profile)));
        game.cfg.save();
        return true;
    }

    public boolean remove(String location, int number) {
        if (game.running() || game.cfg.cameraSpawns == null) return false;
        boolean removed = game.cfg.cameraSpawns.remove(location + ":" + number) != null;
        if (removed) game.cfg.save();
        return removed;
    }

    public void spawn(ServerWorld world) {
        if (game.cfg.cameraSpawns == null) return;
        String prefix = game.cfg.location + ":";
        for (var entry : game.cfg.cameraSpawns.entrySet()) {
            if (!entry.getKey().startsWith(prefix)) continue;
            try {
                int number = Integer.parseInt(entry.getKey().substring(prefix.length()));
                Placement p = JSON.fromJson(entry.getValue(), Placement.class);
                Vec3d pos = new Vec3d(p.x(), p.y(), p.z());
                ArmorStandEntity view = EntityType.ARMOR_STAND.create(world, SpawnReason.COMMAND);
                if (view == null) continue;
                var marker = new net.minecraft.nbt.NbtCompound();
                marker.putBoolean("Marker", true);
                marker.putBoolean("Invisible", true);
                view.readCustomDataFromNbt(marker);
                view.setInvisible(true);
                view.setNoGravity(true);
                view.refreshPositionAndAngles(pos.x, pos.y, pos.z, p.yaw(), p.pitch());
                view.addCommandTag(Ents.TAG);
                view.addCommandTag("maniac_cam_" + number);
                world.spawnEntity(view);
                ItemStack head = new ItemStack(net.minecraft.item.Items.PLAYER_HEAD);
                head.set(DataComponentTypes.PROFILE, ProfileComponent.CODEC.parse(JsonOps.INSTANCE,
                        com.google.gson.JsonParser.parseString(HEAD)).getOrThrow());
                Vec3d headPos = pos.subtract(Vec3d.fromPolar(p.pitch(), p.yaw()).multiply(0.45));
                Ents.display(world, headPos, head, ModelTransformationMode.NONE, p.yaw(), null,
                        new Quaternionf().rotateX((float) Math.toRadians(p.pitch()))
                                .mul(new Quaternionf(-0.15860552f, 0.25140426f, 0.030394338f, 0.95431465f)),
                        new Vector3f(1.0000045f, 1.0000049f, 1.0000046f));
            } catch (RuntimeException exception) {
                org.slf4j.LoggerFactory.getLogger("maniac/cameras").warn("Invalid camera {}", entry.getKey(), exception);
            }
        }
    }
}
