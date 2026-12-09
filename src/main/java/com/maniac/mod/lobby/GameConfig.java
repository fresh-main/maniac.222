package com.maniac.mod.lobby;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.StringJoiner;

/** All tunables. Persisted to config/maniac.json, editable from the in-game settings screen. */
public class GameConfig {
    public int playerMaxHp = 6;
    public int maniacMaxHp = 6;
    public int medkitsPerPlayer = 2;
    public int maxMedkits = 16;
    public int maxPillsUse = 2;
    public int maniacCount = 1;
    public int minPlayers = 2;
    public int gameMinutes = 15;
    public int huntSeconds = 120;
    public int policeHuntSeconds = 120;
    public int stunSeconds = 3;
    public boolean stamina = true;
    public boolean gameTimer = false;
    public boolean cameras = true;
    public boolean blackout = true;
    public boolean traps = true;
    public boolean infection = false;
    public boolean escapeTruck = true;
    public boolean escapeBoat = true;
    public boolean escapeRadio = true;
    public boolean escapeCheckpoint = true;
    public boolean newYear = true;
    public String rubilnik = "";
    public int maxPolicemen = 3;
    public boolean safeZones = true;
    public int survivorStamina = 500, survivorStaminaJump = 50, survivorStaminaSprint = 3;
    public boolean adminSet = false;

    private static final java.util.Map<String, int[]> RANGES = java.util.Map.of(
            "playerMaxHp", new int[]{2, 12}, "maniacCount", new int[]{1, 3}, "medkitsPerPlayer", new int[]{0, 4},
            "huntSeconds", new int[]{10, 600}, "policeHuntSeconds", new int[]{10, 600},
            "maxPolicemen", new int[]{1, 3}, "gameMinutes", new int[]{5, 30},
            "survivorStamina", new int[]{100, 2000}, "survivorStaminaJump", new int[]{0, 100}, "survivorStaminaSprint", new int[]{0, 50});

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path path() { return FabricLoader.getInstance().getConfigDir().resolve("maniac.json"); }

    public static GameConfig load() {
        try {
            if (Files.exists(path())) return GSON.fromJson(Files.readString(path()), GameConfig.class);
        } catch (Exception ignored) {}
        GameConfig c = new GameConfig();
        c.save();
        return c;
    }

    public void save() {
        try { Files.writeString(path(), GSON.toJson(this)); } catch (Exception ignored) {}
    }

    public void preset(String name) {
        switch (name) {
            case "easy" -> { maniacCount = 1; maxPolicemen = 2; medkitsPerPlayer = 3; playerMaxHp = 8; huntSeconds = 60; policeHuntSeconds = 90; gameTimer = false; }
            case "normal" -> { maniacCount = 1; maxPolicemen = 2; medkitsPerPlayer = 2; playerMaxHp = 6; huntSeconds = 120; policeHuntSeconds = 120; gameTimer = false; }
            case "hard" -> { maniacCount = 1; maxPolicemen = 2; medkitsPerPlayer = 1; playerMaxHp = 4; huntSeconds = 180; policeHuntSeconds = 120; gameTimer = false; }
            case "extreme" -> { maniacCount = 1; maxPolicemen = 2; medkitsPerPlayer = 0; playerMaxHp = 2; huntSeconds = 180; policeHuntSeconds = 120; gameTimer = false; }
            default -> {}
        }
    }

    public String serialize() {
        StringJoiner j = new StringJoiner(";");
        for (Field f : GameConfig.class.getFields()) {
            try { j.add(f.getName() + "=" + f.get(this)); } catch (Exception ignored) {}
        }
        return j.toString();
    }

    /** key=value, value for booleans may be "toggle". */
    public boolean set(String key, String value) {
        try {
            Field f = GameConfig.class.getField(key);
            if (f.getType() == boolean.class) f.setBoolean(this, value.equals("toggle") ? !f.getBoolean(this) : Boolean.parseBoolean(value));
            else if (f.getType() == int.class) {
                int[] r = RANGES.getOrDefault(key, new int[]{0, 999});
                f.setInt(this, Math.max(r[0], Math.min(r[1], Integer.parseInt(value))));
            }
            else return false;
            save();
            return true;
        } catch (Exception e) { return false; }
    }
}
