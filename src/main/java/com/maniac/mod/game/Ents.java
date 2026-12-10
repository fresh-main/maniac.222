package com.maniac.mod.game;

import net.minecraft.block.BlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Entity / sound helpers. Every entity spawned by the game is tagged so it can be wiped on reset. */
public final class Ents {
    private Ents() {}

    public static final String TAG = "maniac_obj";

    public static DisplayEntity.ItemDisplayEntity item(ServerWorld w, Vec3d p, ItemStack s, float scale, float yaw, Vector3f translation) {
        var e = EntityType.ITEM_DISPLAY.create(w, SpawnReason.COMMAND);
        if (e == null) return null;
        e.refreshPositionAndAngles(p.x, p.y, p.z, 0, 0);
        e.setItemStack(s);
        e.setTransformationMode(ModelTransformationMode.GROUND);
        e.setTransformation(new AffineTransformation(translation == null ? new Vector3f() : translation,
                new Quaternionf().rotateY((float) Math.toRadians(-yaw)), new Vector3f(scale), new Quaternionf()));
        e.setViewRange(1.5f);
        e.addCommandTag(TAG);
        w.spawnEntity(e);
        return e;
    }

    public static DisplayEntity.ItemDisplayEntity display(ServerWorld w, Vec3d p, ItemStack s, ModelTransformationMode mode, float yaw,
                                                          Vector3f translation, Quaternionf leftRotation, Vector3f scale) {
        var e = EntityType.ITEM_DISPLAY.create(w, SpawnReason.COMMAND);
        if (e == null) return null;
        e.refreshPositionAndAngles(p.x, p.y, p.z, yaw, 0);
        e.setItemStack(s);
        e.setTransformationMode(mode);
        e.setTransformation(new AffineTransformation(translation == null ? new Vector3f() : translation, leftRotation, scale, new Quaternionf()));
        e.setViewRange(1.5f);
        e.addCommandTag(TAG);
        w.spawnEntity(e);
        return e;
    }

    public static DisplayEntity.BlockDisplayEntity block(ServerWorld w, Vec3d p, BlockState st, Vector3f scale, Vector3f translation) {
        var e = EntityType.BLOCK_DISPLAY.create(w, SpawnReason.COMMAND);
        if (e == null) return null;
        e.refreshPositionAndAngles(p.x, p.y, p.z, 0, 0);
        e.setBlockState(st);
        e.setTransformation(new AffineTransformation(translation, new Quaternionf(), scale, new Quaternionf()));
        e.addCommandTag(TAG);
        w.spawnEntity(e);
        return e;
    }

    public static InteractionEntity interaction(ServerWorld w, Vec3d p, float width, float height) {
        var e = EntityType.INTERACTION.create(w, SpawnReason.COMMAND);
        if (e == null) return null;
        e.refreshPositionAndAngles(p.x, p.y, p.z, 0, 0);
        e.setInteractionWidth(width);
        e.setInteractionHeight(height);
        e.setResponse(true);
        e.addCommandTag(TAG);
        w.spawnEntity(e);
        return e;
    }

    public static void kill(ServerWorld w, java.util.UUID id) {
        if (id == null) return;
        Entity e = w.getEntity(id);
        if (e != null) e.discard();
    }

    public static void wipe(ServerWorld w) {
        java.util.List<Entity> list = new java.util.ArrayList<>();
        for (Entity e : w.iterateEntities()) if (e != null && e.getCommandTags().contains(TAG)) list.add(e);
        list.forEach(Entity::discard);
    }

    public static RegistryEntry<SoundEvent> sound(String id) {
        Identifier i = id.contains(":") ? Identifier.of(id) : Identifier.ofVanilla(id);
        return RegistryEntry.of(SoundEvent.of(i));
    }

    public static void play(ServerPlayerEntity p, String id, float vol, float pitch) {
        p.networkHandler.sendPacket(new PlaySoundS2CPacket(sound(id), SoundCategory.MASTER, p.getX(), p.getY(), p.getZ(), vol, pitch, p.getRandom().nextLong()));
    }

    public static void playAt(ServerWorld w, Vec3d pos, String id, float vol, float pitch) {
        double range = 16 * Math.max(1, vol);
        for (ServerPlayerEntity p : w.getPlayers()) {
            if (p.squaredDistanceTo(pos) < range * range)
                p.networkHandler.sendPacket(new PlaySoundS2CPacket(sound(id), SoundCategory.MASTER, pos.x, pos.y, pos.z, vol, pitch, p.getRandom().nextLong()));
        }
    }
}
