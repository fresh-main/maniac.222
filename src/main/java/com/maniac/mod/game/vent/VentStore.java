package com.maniac.mod.game.vent;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

final class VentStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private VentStore() {}

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("maniac_vents.json");
    }

    static List<VentBlock> load() {
        try {
            if (Files.exists(path())) {
                VentBlock[] blocks = GSON.fromJson(Files.readString(path()), VentBlock[].class);
                if (blocks != null) return new ArrayList<>(List.of(blocks));
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>();
    }

    static void save(Collection<VentBlock> blocks) {
        try {
            Files.writeString(path(), GSON.toJson(blocks.toArray(new VentBlock[0])));
        } catch (Exception ignored) {
        }
    }
}
