package com.maniac.mod.client;

import com.maniac.mod.location.christmas_factory.FactoryElevator;
import com.maniac.mod.net.Net;
import net.minecraft.client.MinecraftClient;

/** Supports the local player on the moving floor between server updates. */
final class ElevatorSupport {
    private static double floor;
    private static int remainingTicks;

    private ElevatorSupport() {}

    static void step(Net.ElevatorStep step) {
        var player = MinecraftClient.getInstance().player;
        if (player == null || !FactoryElevator.isOverCabin(player.getBoundingBox())) return;
        floor = step.floorY();
        remainingTicks = 5;
        double oldFloor = floor - step.dy();
        double y = player.getY();
        if (y <= oldFloor + 0.08 && player.getVelocity().y <= 0.05) y = floor;
        else y = Math.max(floor, y + step.dy());
        player.setPosition(player.getX(), y, player.getZ());
        support(player);
    }

    static void tick() {
        if (remainingTicks <= 0) return;
        var player = MinecraftClient.getInstance().player;
        if (player == null || !FactoryElevator.isOverCabin(player.getBoundingBox())) {
            clear();
            return;
        }
        support(player);
        remainingTicks--;
    }

    private static void support(net.minecraft.client.network.ClientPlayerEntity player) {
        if (player.getY() <= floor + 0.04 && player.getY() >= floor - 2 && player.getVelocity().y <= 0.05) {
            player.setPosition(player.getX(), floor, player.getZ());
            player.setVelocity(player.getVelocity().x, 0, player.getVelocity().z);
            player.setOnGround(true);
            player.fallDistance = 0;
        }
    }

    static void clear() { remainingTicks = 0; }
}
