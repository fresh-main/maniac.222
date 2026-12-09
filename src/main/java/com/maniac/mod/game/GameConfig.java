package com.maniac.mod.game;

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
    public int huntSeconds = 60;
    public int policeHuntSeconds = 120;
    public int stunSeconds = 3;
    public boolean stamina = true;
    public boolean gameTimer = true;
    public boolean cameras = true;
    public boolean blackout = true;
    public boolean traps = true;
    public boolean infection = false;
    public boolean escapeTruck = true;
    public boolean escapeBoat = true;
    public boolean escapeRadio = true;
    public boolean escapeCheckpoint = true;
    public boolean newYear = true;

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
            case "easy" -> { playerMaxHp = 8; maniacMaxHp = 4; medkitsPerPlayer = 3; huntSeconds = 45; stunSeconds = 4; gameMinutes = 20; }
            case "normal" -> { playerMaxHp = 6; maniacMaxHp = 6; medkitsPerPlayer = 2; huntSeconds = 60; stunSeconds = 3; gameMinutes = 15; }
            case "hard" -> { playerMaxHp = 4; maniacMaxHp = 8; medkitsPerPlayer = 1; huntSeconds = 90; stunSeconds = 2; gameMinutes = 12; }
            case "extreme" -> { playerMaxHp = 2; maniacMaxHp = 10; medkitsPerPlayer = 1; huntSeconds = 120; stunSeconds = 1; gameMinutes = 10; }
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
            else if (f.getType() == int.class) f.setInt(this, Math.max(0, Math.min(999, Integer.parseInt(value))));
            else return false;
            save();
            return true;
        } catch (Exception e) { return false; }
    }
}
