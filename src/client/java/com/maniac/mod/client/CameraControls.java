package com.maniac.mod.client;

import com.maniac.mod.net.Net;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

/** Per-viewer camera orientation. Mouse input never changes the shared camera entity. */
public final class CameraControls {
    public static boolean active;
    public static float yaw, pitch;
    private static boolean a, d;
    public static void view(Net.CameraView view) {
        active = view.active();
        yaw = view.yaw();
        pitch = view.pitch();
        a = d = false;
    }
    public static void look(double dx, double dy) {
        yaw += (float) dx * 0.15f;
        pitch = MathHelper.clamp(pitch + (float) dy * 0.15f, -90, 90);
    }
    static void tick(MinecraftClient client) {
        if (!active || client.currentScreen != null) { a = d = false; return; }
        long window = client.getWindow().getHandle();
        boolean left = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_A) == GLFW.GLFW_PRESS;
        boolean right = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_D) == GLFW.GLFW_PRESS;
        if (left && !a) ManiacClient.send("cam", "prev");
        if (right && !d) ManiacClient.send("cam", "next");
        a = left;
        d = right;
    }
}
