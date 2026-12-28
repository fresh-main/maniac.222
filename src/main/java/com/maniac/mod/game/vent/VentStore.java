package com.maniac.mod.game.vent;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

final class VentStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private VentStore() {}

    private static Path file;

    static void open(Path path) {
        file = path;
    }

    static List<VentBlock> load() {
        try {
            if (file != null && Files.exists(file)) {
                VentBlock[] blocks = GSON.fromJson(Files.readString(file), VentBlock[].class);
                if (blocks != null) return new ArrayList<>(List.of(blocks));
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>();
    }

    static void save(Collection<VentBlock> blocks) {
        try {
            Files.writeString(file, GSON.toJson(blocks.toArray(new VentBlock[0])));
        } catch (Exception ignored) {
        }
    }
}
