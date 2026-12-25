package com.maniac.mod.game;

import net.minecraft.block.DoorBlock;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Keeps locked doors impassable to survivors while the maniac has them open. */
public final class LockedDoorGuard {
    public static void tick(Game game, ServerWorld world, BlockPos lower) {
        var state = world.getBlockState(lower);
        if (!(state.getBlock() instanceof DoorBlock)) return;
        Direction facing = state.get(DoorBlock.FACING);
        boolean xAxis = facing.getAxis() == Direction.Axis.X;
        Vec3d center = Vec3d.ofCenter(lower);
        for (ServerPlayerEntity player : world.getPlayers()) {
            Game.Role role = game.role(player);
            if (player.isSpectator() || (role != Game.Role.PEACEFUL && role != Game.Role.POLICE)) continue;
            double dx = player.getX() - center.x, dz = player.getZ() - center.z;
            double along = xAxis ? dx : dz;
            double across = xAxis ? dz : dx;
            if (Math.abs(along) > 1.1 || Math.abs(across) > 0.8
                    || player.getY() >= lower.getY() + 2 || player.getY() + player.getHeight() <= lower.getY()) continue;
            if (Math.abs(along) >= 0.78) continue;
            double motion = xAxis ? player.getVelocity().x : player.getVelocity().z;
            int side = Math.abs(along) > 0.12 ? (along > 0 ? 1 : -1) : (motion > 0 ? -1 : 1);
            double x = xAxis ? center.x + side * 0.85 : player.getX();
            double z = xAxis ? player.getZ() : center.z + side * 0.85;
            player.teleport(world, x, player.getY(), z, java.util.Set.of(), player.getYaw(), player.getPitch(), true);
            player.setVelocity(0, player.getVelocity().y, 0);
        }
    }
}
