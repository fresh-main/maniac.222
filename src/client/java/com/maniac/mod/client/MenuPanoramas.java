package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.CubeMapRenderer;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

/** Two independently replaceable six-face panoramas for the title screen. */
public final class MenuPanoramas {
    private static final long HOLD_NS = 12_000_000_000L;
    private static final long FADE_NS = 3_000_000_000L;
    private static final long HALF_CYCLE_NS = HOLD_NS + FADE_NS;
    private static final CubeMapRenderer FIRST = new CubeMapRenderer(base("first"));
    private static final CubeMapRenderer SECOND = new CubeMapRenderer(base("second"));
    private static volatile boolean firstAvailable;
    private static volatile boolean secondAvailable;
    private static volatile boolean preloadNeeded = true;
    private static long started;

    private MenuPanoramas() {}

    private static Identifier base(String name) {
        return Identifier.of("maniac", "textures/gui/panorama/" + name + "/panorama");
    }

    private static boolean hasAllFaces(ResourceManager manager, String name) {
        for (int face = 0; face < 6; face++) {
            if (manager.getResource(Identifier.of("maniac", base(name).getPath() + "_" + face + ".png")).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    public static void reload(ResourceManager manager) {
        firstAvailable = hasAllFaces(manager, "first");
        secondAvailable = hasAllFaces(manager, "second");
        preloadNeeded = true;
    }

    private static void preload(MinecraftClient client, String name) {
        String path = base(name).getPath();
        for (int face = 0; face < 6; face++) {
            client.getTextureManager().getTexture(Identifier.of("maniac", path + "_" + face + ".png"));
        }
    }

    /** Called with the same camera angles used by Minecraft's rotating renderer. */
    public static void draw(CubeMapRenderer original, MinecraftClient client, float pitch, float yaw, float opacity) {
        if (!(client.currentScreen instanceof net.minecraft.client.gui.screen.TitleScreen)) {
            original.draw(client, pitch, yaw, opacity);
            return;
        }
        if (preloadNeeded) {
            if (firstAvailable) preload(client, "first");
            if (secondAvailable) preload(client, "second");
            preloadNeeded = false;
        }
        if (!firstAvailable || !secondAvailable) {
            CubeMapRenderer available = firstAvailable ? FIRST : secondAvailable ? SECOND : original;
            available.draw(client, pitch, yaw, opacity);
            return;
        }
        long now = System.nanoTime();
        if (started == 0) started = now;
        long phase = Math.floorMod(now - started, 2 * HALF_CYCLE_NS);
        float mix;
        if (phase < HALF_CYCLE_NS) {
            mix = smooth((float) Math.max(0, phase - HOLD_NS) / FADE_NS);
        } else {
            mix = 1 - smooth((float) Math.max(0, phase - HALF_CYCLE_NS - HOLD_NS) / FADE_NS);
        }
        if (mix >= 1) {
            SECOND.draw(client, pitch, yaw, opacity);
        } else {
            FIRST.draw(client, pitch, yaw, opacity);
            if (mix > 0) SECOND.draw(client, pitch, yaw, sampleOpacity(mix) * opacity);
        }
    }

    private static float smooth(float t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    // Minecraft draws four blur samples with alpha a, a/2, a/3 and a/4.
    // Find a whose combined opacity is the requested crossfade weight.
    private static float sampleOpacity(float weight) {
        float low = 0, high = 1;
        for (int i = 0; i < 16; i++) {
            float a = (low + high) * 0.5f;
            float remaining = (1 - a) * (1 - a / 2) * (1 - a / 3) * (1 - a / 4);
            if (remaining > 1 - weight) low = a;
            else high = a;
        }
        return (low + high) * 0.5f;
    }
}
