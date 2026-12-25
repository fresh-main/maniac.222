package com.maniac.mod.lobby;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Settings boards of the datapack lobby. The boards are interaction and text_display entities that already
 * exist in the map; they are recognised by the same tags the datapack uses.
 * Right click changes a setting, left click explains it.
 */
public final class LobbyBoards {
    record IntSetting(String field, int min, int max, int step) {}

    static final Map<String, IntSetting> INTS = new HashMap<>();
    static final Map<String, String> BOOLS = new HashMap<>();
    static final Map<String, String> PRESETS = Map.of("easy_int", "easy", "normal_int", "normal", "hard_int", "hard", "extrime_int", "extreme");
    static final List<String> LOCATION = List.of("camp","christmas_factory");
    static final Map<String, String> LOCATION_NAMES = Map.of("camp", "Лагерь", "christmas_factory","Рождественская\nФабрика");
    static final Map<String, String> SOCIAL = Map.of("discord_button", "discord", "boosty_button", "boosty", "tg_button", "tg",
            "yt_button", "youtube", "mcinside_button", "mc_inside");
    static final Map<String, String> EXPLAIN = new HashMap<>();
    static {
        INTS.put("maniac", new IntSetting("maniacCount", 1, 3, 1));
        INTS.put("policeman_count", new IntSetting("maxPolicemen", 1, 3, 1));
        INTS.put("medkit_count", new IntSetting("medkitsPerPlayer", 0, 4, 1));
        INTS.put("hp", new IntSetting("playerMaxHp", 2, 12, 2));
        INTS.put("time_hunt", new IntSetting("huntSeconds", 10, 600, 10));
        INTS.put("time_police", new IntSetting("policeHuntSeconds", 10, 600, 10));
        INTS.put("time_game", new IntSetting("gameMinutes", 5, 30, 1));
        INTS.put("survivor_stamina", new IntSetting("survivorStamina", 100, 2000, 25));
        INTS.put("survivor_stamina_jump", new IntSetting("survivorStaminaJump", 0, 100, 5));
        INTS.put("survivor_stamina_sprint", new IntSetting("survivorStaminaSprint", 0, 50, 1));
        INTS.put("copacity", new IntSetting("capacity", 1, 20, 1));
        INTS.put("maniac_stamina", new IntSetting("maniacStaminaMax", 100, 2000, 25));
        INTS.put("maniac_stamina_jump", new IntSetting("maniacStaminaJump", 0, 100, 5));
        INTS.put("maniac_stamina_sprint", new IntSetting("maniacStaminaSprint", 0, 50, 1));

        BOOLS.put("game_time_interaction", "gameTimer");
        BOOLS.put("time_game_interaction", "gameTimer");
        BOOLS.put("infection_interaction", "infection");
        BOOLS.put("camera_interaction", "cameras");
        BOOLS.put("safe_interaction", "safeZones");
        BOOLS.put("survivor_stamina_interaction", "stamina");
        BOOLS.put("maniac_stamina_interaction", "maniacStamina");
        BOOLS.put("roles_interaction", "roles");
        BOOLS.put("light_interaction", "darkMap");
        BOOLS.put("main_exit_interaction", "escapeBoat");
        BOOLS.put("elevator_interaction", "escapeTruck");
        BOOLS.put("gate_interaction", "escapeRadio");
        BOOLS.put("helicopter_interaction", "escapeCheckpoint");

        EXPLAIN.put("maniac_count_interaction", "maniac_count");
        EXPLAIN.put("police_count_interaction", "policeman_count");
        EXPLAIN.put("medkit_count_interaction", "medkits_per_player");
        EXPLAIN.put("health_count_interaction", "hp_count");
        EXPLAIN.put("capacity_interaction", "capacity");
        EXPLAIN.put("game_time_interaction", "game_timer");
        EXPLAIN.put("hunt_time_interaction", "maniac_timer");
        EXPLAIN.put("police_time_interaction", "police_timer");
        EXPLAIN.put("roles_interaction", "roles_switch");
        EXPLAIN.put("light_interaction", "light_switch");
        EXPLAIN.put("infection_interaction", "infection_switch");
        EXPLAIN.put("camera_interaction", "camera_switch");
        EXPLAIN.put("safe_interaction", "safe_zone_switch");
        EXPLAIN.put("main_exit_interaction", "escape_switch");
        EXPLAIN.put("helicopter_interaction", "escape_switch");
        EXPLAIN.put("gate_interaction", "escape_switch");
        EXPLAIN.put("elevator_interaction", "escape_switch");
        EXPLAIN.put("survivor_stamina_interaction", "stamina");
        EXPLAIN.put("maniac_stamina_interaction", "stamina");
    }

    final Game g;
    private final java.util.Set<DisplayEntity.TextDisplayEntity> boards = new java.util.HashSet<>();

    public LobbyBoards(Game g) {
        this.g = g;
    }

    public ActionResult onUse(ServerPlayerEntity p, Entity e) {
        if (g.running() || !(e instanceof InteractionEntity)) return null;
        for (String t : e.getCommandTags()) if (use(p, e, t)) return ActionResult.SUCCESS;
        return null;
    }

    public boolean onAttack(ServerPlayerEntity p, Entity e) {
        if (g.running() || !(e instanceof InteractionEntity)) return false;
        for (String t : e.getCommandTags()) {
            String msg = EXPLAIN.get(t);
            if (msg != null) {
                if (!g.throttled(p, "msg:" + msg)) LobbyMessages.send(p, msg);
                return true;
            }
        }
        return false;
    }

    boolean use(ServerPlayerEntity p, Entity e, String t) {
        String social = SOCIAL.get(t);
        if (social != null) {
            if (!g.throttled(p, "msg:" + social)) LobbyMessages.send(p, social);
            Ents.play(p, "minecraft:ui.button.click", 1, 1);
            return true;
        }
        if (t.equals("start_button")) {
            String err = g.start();
            if (err != null) bar(p, err, Formatting.RED);
            return true;
        }
        if (t.equals("admin_setter")) {
            setAdmin(p);
            return true;
        }
        if (t.equals("maniac1_int") || t.equals("maniac2_int") || t.equals("maniac3_int")) {
            pickManiac(p, t.charAt(6) - '1');
            return true;
        }
        String preset = PRESETS.get(t);
        if (preset != null) {
            if (!admin(p)) return true;
            g.cfg.preset(preset);
            g.cfg.save();
            changed(e);
            return true;
        }
        boolean more_l = t.equals("location_more_int");
        String newLocation = g.cfg.location;
        int max_loc = LOCATION.size();
        if (more_l || t.equals("location_less_int")) {
            if (!admin(p)) return true;
            int loc = LOCATION.indexOf(g.cfg.location);
            if (loc<0) return true;
            if (more_l == false){
                loc--;
                if (loc < 0) return true;
            } else if (more_l == true) {
                loc++;
                if (loc >= max_loc) return true;
            }
            newLocation = LOCATION.get(loc);
            g.cfg.location = newLocation;
            g.cfg.save();
            changed(e);
            return true;
        }

        String field = BOOLS.get(t);
        if (field != null) {
            if (!admin(p)) return true;
            g.cfg.set(field, String.valueOf(!getBool(field)));
            changed(e);
            return true;
        }
        boolean more = t.endsWith("_more_int");
        if (more || t.endsWith("_less_int")) {
            IntSetting d = INTS.get(t.substring(0, t.length() - 9));
            if (d == null) return false;
            if (!admin(p)) return true;
            int cur = getInt(d.field());
            if (more ? cur >= d.max() : cur <= d.min()) return true;
            g.cfg.set(d.field(), String.valueOf(Math.max(d.min(), Math.min(d.max(), cur + (more ? d.step() : -d.step())))));
            changed(e);
            return true;
        }
        return false;
    }

    void pickManiac(ServerPlayerEntity p, int slot) {
        String name = p.getGameProfile().getName();
        String[] list = g.lobby.maniacs;
        boolean same = list[slot].equals(name);
        g.lobby.forget(name);
        if (!same) list[slot] = name;
        Ents.play(p, "minecraft:ui.button.click", 1, 1);
        refresh();
    }

    void bar(ServerPlayerEntity p, String text, Formatting color) {
        if (!g.throttled(p, text)) p.sendMessage(Text.literal(text).formatted(color), true);
    }

    boolean admin(ServerPlayerEntity p) {
        if (p.hasPermissionLevel(2) || p.getCommandTags().contains("admin")) return true;
        bar(p, "Настройки может менять только админ", Formatting.YELLOW);
        return false;
    }

    void setAdmin(ServerPlayerEntity p) {
        if (g.cfg.adminSet) {
            bar(p, "Админ уже назначен", Formatting.YELLOW);
            return;
        }
        g.cfg.adminSet = true;
        g.cfg.save();
        p.addCommandTag("admin");
        bar(p, "Вы назначены админом", Formatting.YELLOW);
    }

    void changed(Entity e) {
        Ents.playAt((ServerWorld) e.getWorld(), e.getPos(), "minecraft:entity.experience_orb.pickup", 1, 1);
        refresh();
    }

    int getInt(String field) {
        try {
            return GameConfig.class.getField(field).getInt(g.cfg);
        } catch (ReflectiveOperationException ex) {
            return 0;
        }
    }

    boolean getBool(String field) {
        try {
            return GameConfig.class.getField(field).getBoolean(g.cfg);
        } catch (ReflectiveOperationException ex) {
            return false;
        }
    }

    Text displayText(String t) {
        if (t.equals("maniac1") || t.equals("maniac2") || t.equals("maniac3")) {
            int slot = t.charAt(6) - '1';
            return Text.literal(slot < g.cfg.maniacCount ? g.lobby.maniacs[slot] : "");
        }
        if (t.equals("location_display")) return Text.literal(LOCATION_NAMES.get(g.cfg.location));
        if (t.equals("location_less") || t.equals("location_more")){
            int loc = LOCATION.indexOf(g.cfg.location);
            if ((loc != 0) && (t.equals("location_less"))){
                return Text.literal(" < ");
            }
            else if ((loc != LOCATION.size()-1) && (t.equals("location_more"))){
                return Text.literal(" > ");
            }
            else return Text.literal(" ");
        }
        if (t.endsWith("_display")) {
            String base = t.substring(0, t.length() - 8);
            IntSetting d = INTS.get(base);
            if (d != null) return Text.literal(String.valueOf(getInt(d.field())));
            String b = BOOLS.get(base);
            if (b != null) return getBool(b) ? Text.literal("✔").formatted(Formatting.BOLD, Formatting.GREEN) : Text.literal("❌").formatted(Formatting.BOLD, Formatting.RED);
        } else if (t.endsWith("_less")) {
            IntSetting d = INTS.get(t.substring(0, t.length() - 5));
            if (d != null) return Text.literal(getInt(d.field()) > d.min() ? "<" : "");
        } else if (t.endsWith("_more")) {
            IntSetting d = INTS.get(t.substring(0, t.length() - 5));
            if (d != null) return Text.literal(getInt(d.field()) < d.max() ? ">" : "");
        }
        return null;
    }

    public void onEntityLoad(Entity e) {
        if (!(e instanceof DisplayEntity.TextDisplayEntity d)) return;
        for (String tag : d.getCommandTags()) {
            Text text = displayText(tag);
            if (text != null) {
                boards.add(d);
                d.setText(text);
                return;
            }
        }
    }

    public void onEntityUnload(Entity e) { boards.remove(e); }

    /** Update only loaded setting boards, even on maps with thousands of displays. */
    public void refresh() {
        for (var d : boards) {
            for (String tag : d.getCommandTags()) {
                Text text = displayText(tag);
                if (text != null) { d.setText(text); break; }
            }
        }
    }
}
