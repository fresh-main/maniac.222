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
    public int bearTrapCooldown = 45, wireTrapCooldown = 45;
    public int policeHuntSeconds = 120;
    public int stunSeconds = 3;
    public boolean stamina = true;
    public boolean gameTimer = false;
    public boolean cameras = true;
    public java.util.Map<String, String> cameraSpawns = new java.util.LinkedHashMap<>();
    public boolean blackout = true;
    public boolean traps = true;
    public boolean infection = false;
    public boolean escapeTruck = true;
    public boolean escapeBoat = true;
    public boolean escapeRadio = true;
    public boolean escapeHelicopter = true;
    public boolean escapeCheckpoint = true;
    public boolean newYear = true;
    public String rubilnik = "";
    public java.util.Map<String, String> rubilniki = new java.util.LinkedHashMap<>();
    public String coalPile = "";
    public String shopItems = "";
    public String shopUpgrades = "";
    public String leverVents = "";
    public String leverCold = "";
    public String factoryBlower = "";
    public java.util.Map<String, String> factoryBlowers = new java.util.LinkedHashMap<>();
    public java.util.Map<String, String> factoryElevatorButtons = new java.util.LinkedHashMap<>();
    public String factoryElevatorPanel = "";
    public String factoryLift = "";
    // Position of the existing phone_display entity, including its yaw.
    public String phoneAnchor = "-166.5,11.5,13.5,0";
    public java.util.Map<String, java.util.Map<String, String>> phoneSpawns = defaultPhoneSpawns();
    private static java.util.Map<String, java.util.Map<String, String>> defaultPhoneSpawns() {
        var locations = new java.util.LinkedHashMap<String, java.util.Map<String, String>>();
        var factory = new java.util.LinkedHashMap<String, String>();
        factory.put("factory_1", "-130,11.5,22,180");
        factory.put("factory_2", "-132,11.5,25,90");
        factory.put("factory_3", "-167,11.5,13,0");
        locations.put("christmas_factory", factory);
        return locations;
    }
    public String location = "camp";
    public int maxPolicemen = 3;
    public boolean safeZones = true;
    public int survivorStamina = 500, survivorStaminaJump = 50, survivorStaminaSprint = 3;
    public boolean adminSet = false;
    public int capacity = 10;
    public boolean roles = false;
    public boolean darkMap = false;
    public boolean maniacStamina = false;
    public int maniacStaminaMax = 500, maniacStaminaJump = 50, maniacStaminaSprint = 3;

    private static final java.util.Map<String, int[]> RANGES = java.util.Map.ofEntries(
            java.util.Map.entry("playerMaxHp", new int[]{2, 12}), java.util.Map.entry("maniacCount", new int[]{1, 3}),
            java.util.Map.entry("medkitsPerPlayer", new int[]{0, 4}), java.util.Map.entry("huntSeconds", new int[]{10, 600}),
            java.util.Map.entry("policeHuntSeconds", new int[]{10, 600}), java.util.Map.entry("maxPolicemen", new int[]{1, 3}),
            java.util.Map.entry("gameMinutes", new int[]{15, 30}), java.util.Map.entry("bearTrapCooldown", new int[]{30, 180}), java.util.Map.entry("wireTrapCooldown", new int[]{30, 180}), java.util.Map.entry("capacity", new int[]{1, 20}),
            java.util.Map.entry("survivorStamina", new int[]{100, 2000}), java.util.Map.entry("survivorStaminaJump", new int[]{0, 100}),
            java.util.Map.entry("survivorStaminaSprint", new int[]{0, 50}), java.util.Map.entry("maniacStaminaMax", new int[]{100, 2000}),
            java.util.Map.entry("maniacStaminaJump", new int[]{0, 100}), java.util.Map.entry("maniacStaminaSprint", new int[]{0, 50}),
            java.util.Map.entry("minPlayers", new int[]{2, 10}), java.util.Map.entry("stunSeconds", new int[]{1, 30}),
            java.util.Map.entry("maniacMaxHp", new int[]{2, 12}), java.util.Map.entry("maxMedkits", new int[]{0, 32}),
            java.util.Map.entry("maxPillsUse", new int[]{0, 8}));

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private transient Path worldFile;
    private static Path legacyPath() { return FabricLoader.getInstance().getConfigDir().resolve("maniac.json"); }

    public static GameConfig load(Path worldRoot) {
        Path path = worldRoot.resolve("data").resolve("maniac.json");
        try {
            Path source = Files.exists(path) ? path : legacyPath();
            if (Files.exists(source)) {
                GameConfig c = GSON.fromJson(Files.readString(source), GameConfig.class);
                if (c == null) c = new GameConfig();
                c.worldFile = path;
                c.gameMinutes = Math.max(15, Math.min(30, c.gameMinutes));
                if (!Files.exists(path)) c.save();
                return c;
            }
        } catch (Exception e) { throw new IllegalStateException("Cannot load world config " + path, e); }
        GameConfig c = new GameConfig();
        c.worldFile = path;
        c.save();
        return c;
    }

    public void save() {
        if (worldFile == null) return;
        try {
            Files.createDirectories(worldFile.getParent());
            Files.writeString(worldFile, GSON.toJson(this));
        } catch (Exception e) { throw new IllegalStateException("Cannot save world config " + worldFile, e); }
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
    public void location(String name){
        switch (name){

        }
    }

    /** "preset.easy=hp,medkits;..." so the settings screen shows the real values of every preset. */
    public static String presetTable() {
        StringJoiner j = new StringJoiner(";");
        for (String n : new String[]{"easy", "normal", "hard", "extreme"}) {
            GameConfig c = new GameConfig();
            c.preset(n);
            j.add("preset." + n + "=" + c.playerMaxHp + "," + c.medkitsPerPlayer);
        }
        return j.toString();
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
