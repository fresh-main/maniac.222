package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.LinkedHashMap;
import java.util.Map;

/** F7: dark two-column settings panel. Values come from the server; edits require op. */
public class ConfigScreen extends Screen {
    static final Map<String, String> values = new LinkedHashMap<>();
    static boolean canEdit;

    static final String[][] NUMS = {
            {"playerMaxHp", "HP выживших"}, {"maniacMaxHp", "HP маньяка"}, {"maniacCount", "Маньяков"},
            {"minPlayers", "Мин. игроков"}, {"gameMinutes", "Длительность, мин"}, {"huntSeconds", "Охота, с"},
            {"policeHuntSeconds", "Полиция, с"}, {"medkitsPerPlayer", "Таблеток на игрока"}, {"maxMedkits", "Макс. таблеток"},
            {"maxPillsUse", "Безопасных таблеток"}, {"stunSeconds", "Оглушение, с"}};
    static final String[][] TOGGLES = {
            {"stamina", "Выносливость"}, {"gameTimer", "Таймер игры"}, {"cameras", "Камеры"}, {"blackout", "Рубильник"},
            {"traps", "Ловушки"}, {"infection", "Заражение"}, {"escapeTruck", "Грузовик"}, {"escapeBoat", "Лодка"},
            {"escapeRadio", "Рация"}, {"escapeCheckpoint", "КПП"}, {"newYear", "Новогодний режим"}};

    public ConfigScreen() { super(Text.literal("Маньяк — настройки")); }

    static void receive(String data, boolean edit) {
        values.clear();
        for (String kv : data.split(";")) { String[] p = kv.split("=", 2); if (p.length == 2) values.put(p[0], p[1]); }
        canEdit = edit;
        if (MinecraftClient.getInstance().currentScreen instanceof ConfigScreen s) s.clearAndInit();
    }

    int px() { return width / 2 - 170; }
    int py() { return height / 2 - 120; }

    @Override
    protected void init() {
        int x = px(), y = py() + 34;
        for (int i = 0; i < NUMS.length; i++) {
            String k = NUMS[i][0];
            int ry = y + i * 16;
            int v = parse(values.get(k));
            int step = step(k);
            addDrawableChild(btn("-", x + 110, ry, 14, () -> ManiacClient.send("set", k + "=" + (v - step))));
            addDrawableChild(btn("+", x + 150, ry, 14, () -> ManiacClient.send("set", k + "=" + (v + step))));
        }
        for (int i = 0; i < TOGGLES.length; i++) {
            String k = TOGGLES[i][0];
            boolean on = "true".equals(values.get(k));
            addDrawableChild(btn(on ? "ВКЛ" : "выкл", x + 290, y + i * 16, 40, () -> ManiacClient.send("set", k + "=toggle")));
        }
        int by = py() + 226;
        String[][] presets = {{"easy", "Лёгкий"}, {"normal", "Обычный"}, {"hard", "Сложный"}, {"extreme", "Экстрим"}};
        for (int i = 0; i < 4; i++) { String p = presets[i][0]; addDrawableChild(btn(presets[i][1], x + i * 62, by, 58, () -> ManiacClient.send("preset", p))); }
        boolean running = "true".equals(values.get("running"));
        addDrawableChild(btn(running ? "Стоп" : "Старт", x + 260, by, 80, () -> { ManiacClient.send(running ? "stop" : "start", ""); close(); }));
    }

    ButtonWidget btn(String label, int x, int y, int w, Runnable r) {
        ButtonWidget b = ButtonWidget.builder(Text.literal(label), bb -> r.run()).dimensions(x, y, w, 14).build();
        b.active = canEdit;
        return b;
    }

    static int step(String k) {
        return switch (k) { case "playerMaxHp" -> 2; case "huntSeconds", "policeHuntSeconds" -> 10; default -> 1; };
    }

    static int parse(String s) { try { return Integer.parseInt(s); } catch (Exception e) { return 0; } }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        int x = px() - 10, y = py();
        ctx.fill(x, y, x + 360, y + 250, 0xE00E1015);
        ctx.fill(x, y, x + 360, y + 2, 0xFFC8323C);
        ctx.drawTextWithShadow(textRenderer, "МАНЬЯК", x + 10, y + 10, 0xFFEF4444);
        ctx.drawTextWithShadow(textRenderer, "лагерь · настройки матча", x + 10 + textRenderer.getWidth("МАНЬЯК  "), y + 10, 0xFF6B7280);
        if (!canEdit) ctx.drawTextWithShadow(textRenderer, "только просмотр (нужен OP)", x + 350 - textRenderer.getWidth("только просмотр (нужен OP)"), y + 10, 0xFFF5B83D);
        int bx = px(), by = py() + 34;
        for (int i = 0; i < NUMS.length; i++) {
            ctx.drawTextWithShadow(textRenderer, NUMS[i][1], bx, by + i * 16 + 3, 0xFFB0B4BC);
            String v = values.getOrDefault(NUMS[i][0], "?");
            ctx.drawCenteredTextWithShadow(textRenderer, v, bx + 137, by + i * 16 + 3, 0xFFFFFFFF);
        }
        for (int i = 0; i < TOGGLES.length; i++)
            ctx.drawTextWithShadow(textRenderer, TOGGLES[i][1], bx + 190, by + i * 16 + 3, 0xFFB0B4BC);
        ctx.fill(x + 10, py() + 218, x + 350, py() + 219, 0x22FFFFFF);
        for (var d : children()) if (d instanceof ButtonWidget b) b.render(ctx, mx, my, delta);
    }

    @Override public boolean shouldPause() { return false; }
}
