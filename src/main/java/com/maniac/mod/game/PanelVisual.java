package com.maniac.mod.game;

import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.UUID;

/** The electrical panel's handle and sparks, matching the map's resistor display. */
public final class PanelVisual {
    private UUID display;
    private Vec3d position;
    private boolean fixed;

    public void spawn(ServerWorld world, Vec3d pos) {
        position = pos;
        fixed = false;
        display = null;
        if (pos == null) return;
        for (Entity e : world.getOtherEntities(null, new net.minecraft.util.math.Box(pos, pos).expand(2))) {
            if (e instanceof DisplayEntity.BlockDisplayEntity && e.getCommandTags().contains("resistor")
                    && e.squaredDistanceTo(pos) < 4) {
                display = e.getUuid();
                break;
            }
        }
        if (display == null) {
            var handle = Ents.block(world, pos, Blocks.LIGHT_GRAY_CONCRETE.getDefaultState(),
                    new Vector3f(0.08f, 0.3031f, 0.08f), new Vector3f());
            if (handle != null) display = handle.getUuid();
        }
        rotate(world);
    }

    private void rotate(ServerWorld world) {
        Entity e = display == null ? null : world.getEntity(display);
        if (e != null) e.refreshPositionAndAngles(e.getX(), e.getY(), e.getZ(), e.getYaw(), fixed ? 0 : 15);
    }

    public void repair(ServerWorld world) {
        fixed = true;
        rotate(world);
    }

    public void tick(ServerWorld world, long tick) {
        if (position == null || fixed || tick % 10 != 0) return;
        world.spawnParticles(ParticleTypes.ELECTRIC_SPARK, position.x, position.y + 0.3, position.z + 0.1,
                1, 0.005, 0.005, 0.005, 0.05);
    }

    public void reset(ServerWorld world) {
        fixed = false;
        rotate(world);
        display = null;
        position = null;
    }
}
