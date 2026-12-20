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

/** Versioned shared economy for both roles. The v2 file intentionally starts empty. */
public final class Wallet {
    public static final class Profile {
        public int coins;
        public int stamina, sprint, instinct;
        public int crowbars, grenades, shears;
        public int adrenaline, tenacity, trapmaster;
        public int wires, bearTraps;
        public int version = 2;
    }
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private final Map<String, Profile> profiles;
    private Wallet(Map<String, Profile> profiles) { this.profiles = profiles; }
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("maniac_wallet_v2.json"); }
    public static Wallet load() {
        try {
            if (Files.exists(path())) {
                Map<String, Profile> m = GSON.fromJson(Files.readString(path()), new TypeToken<HashMap<String, Profile>>() {}.getType());
                if (m != null) { m.values().forEach(p -> { if (p.version != 2) { p.coins=0; p.stamina=p.sprint=p.instinct=p.crowbars=p.grenades=p.shears=p.adrenaline=p.tenacity=p.trapmaster=p.wires=p.bearTraps=0; p.version=2; } }); return new Wallet(m); }
            }
        } catch (Exception ignored) {}
        return new Wallet(new HashMap<>());
    }
    public void save() { try { Files.writeString(path(), GSON.toJson(profiles)); } catch (Exception ignored) {} }
    public Profile get(UUID id) { return profiles.computeIfAbsent(id.toString(), k -> new Profile()); }
}
