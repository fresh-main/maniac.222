package com.maniac.mod;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.WorldSavePath;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class WorldData {
    private WorldData() {}

    /** A data file kept inside the world; taken over from the shared config folder the first time. */
    public static Path file(MinecraftServer server, String name) {
        Path file = server.getSavePath(WorldSavePath.ROOT).resolve("data").resolve(name);
        Path old = FabricLoader.getInstance().getConfigDir().resolve(name);
        try {
            Files.createDirectories(file.getParent());
            if (!Files.exists(file) && Files.exists(old)) Files.copy(old, file);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot move " + name + " into the world", e);
        }
        return file;
    }
}
