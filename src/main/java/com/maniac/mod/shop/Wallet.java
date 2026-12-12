package com.maniac.mod.shop;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Coins, permanent upgrades and bought items of every player. Persisted to config/maniac_shop.json. */
public final class Wallet {
    public static final class Profile {
        public int coins;
        public int stamina, hp, dodge;          // upgrade levels
        public int grenades, shears, crowbars;  // items waiting for the next round as a survivor
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Map<String, Profile> profiles;

    private Wallet(Map<String, Profile> profiles) { this.profiles = profiles; }

    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("maniac_shop.json"); }

    public static Wallet load() {
        try {
            if (Files.exists(path())) {
                Map<String, Profile> m = GSON.fromJson(Files.readString(path()), new TypeToken<HashMap<String, Profile>>() {}.getType());
                if (m != null) return new Wallet(m);
            }
        } catch (Exception ignored) {}
        return new Wallet(new HashMap<>());
    }

    public void save() {
        try { Files.writeString(path(), GSON.toJson(profiles)); } catch (Exception ignored) {}
    }

    public Profile get(UUID id) { return profiles.computeIfAbsent(id.toString(), k -> new Profile()); }
}
