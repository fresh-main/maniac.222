package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.maniac.mod.client.UiKit.*;

/**
 * F7: match settings in tabs. The panel adapts to the window, rows are laid out from measured text widths
 * (long labels are cut with an ellipsis) and a tab scrolls with the mouse wheel when it does not fit.
 */
public class ConfigScreen extends Screen {
    static final Map<String, String> values = new LinkedHashMap<>();
    static boolean canEdit;

    /** kind 0 = number with - / +, kind 1 = on/off switch. */
    record Row(String key, String label, int kind, int step, String unit) {
        static Row num(String key, String label, int step, String unit) { return new Row(key, label, 0, step, unit); }
        static Row num(String key, String label) { return new Row(key, label, 0, 1, ""); }
        static Row on(String key, String label) { return new Row(key, label, 1, 0, ""); }
    }

    static final String[] TABS = {"Матч", "Игроки", "Механики", "Выходы"};
    static final Row[][] PAGES = {
            {Row.num("maniacCount", "Маньяков"), Row.num("minPlayers", "Мин. игроков"), Row.num("maxPolicemen", "Полицейских"),
                    Row.num("gameMinutes", "Длительность матча", 1, "мин"), Row.on("gameTimer", "Таймер матча"),
                    Row.num("huntSeconds", "Охота", 10, "с"), Row.num("policeHuntSeconds", "Охота полиции", 10, "с"),
                    Row.num("stunSeconds", "Оглушение", 1, "с"), Row.on("newYear", "Новогодний режим")},
            {Row.num("playerMaxHp", "HP выживших", 2, ""), Row.num("maniacMaxHp", "HP маньяка"),
                    Row.num("medkitsPerPlayer", "Таблеток на игрока"), Row.num("maxMedkits", "Макс. таблеток"),
                    Row.num("maxPillsUse", "Безопасных таблеток"), Row.num("capacity", "Вместимость (вес)"),
                    Row.on("stamina", "Выносливость выживших"), Row.num("survivorStamina", "Запас выживших", 25, ""),
                    Row.num("survivorStaminaJump", "Прыжок выживших", 5, ""), Row.num("survivorStaminaSprint", "Бег выживших"),
                    Row.on("maniacStamina", "Выносливость маньяка"), Row.num("maniacStaminaMax", "Запас маньяка", 25, ""),
                    Row.num("maniacStaminaJump", "Прыжок маньяка", 5, ""), Row.num("maniacStaminaSprint", "Бег маньяка")},
            {Row.on("cameras", "Камеры"), Row.on("blackout", "Рубильник"), Row.on("traps", "Ловушки"),
                    Row.on("infection", "Заражение"), Row.on("safeZones", "Безопасные зоны"),
                    Row.on("darkMap", "Тёмная карта"), Row.on("roles", "Роли")},
            {Row.on("escapeTruck", "Грузовик"), Row.on("escapeBoat", "Лодка"), Row.on("escapeRadio", "Рация"),
                    Row.on("escapeCheckpoint", "КПП")}};

    static final String[][] PRESETS = {{"easy", "Лёгкий"}, {"normal", "Обычный"}, {"hard", "Сложный"}, {"extreme", "Экстрим"}};
    static final Map<String, String> LOCATION = Map.of("camp", "Лагерь", "christmas_factory", "Рождественская фабрика");

    static int tab;
    int scroll;

    // layout, recomputed in init()
    int px, py, pw, ph, cols, colW, rowsVisible, contentTop, contentBottom, footerY;

    public ConfigScreen() { super(Text.literal("Маньяк — настройки")); }

    static void receive(String data, boolean edit) {
        values.clear();
        for (String kv : data.split(";")) { String[] p = kv.split("=", 2); if (p.length == 2) values.put(p[0], p[1]); }
        canEdit = edit;
        if (MinecraftClient.getInstance().currentScreen instanceof ConfigScreen s) s.clearAndInit();
    }

    @Override
    protected void init() {
        pw = Math.min(width - 16, 400);
        ph = Math.min(height - 16, 270);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        footerY = py + ph - 22;
        contentTop = py + 56;
        contentBottom = footerY - 6;
        cols = pw >= 330 ? 2 : 1;
        colW = (pw - 24 - (cols - 1) * 12) / cols;
        rowsVisible = Math.max(1, (contentBottom - contentTop) / 18);

        // tabs
        int tabW = (pw - 24 - (TABS.length - 1) * 4) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int idx = i;
            ButtonWidget b = ButtonWidget.builder(Text.literal(fit(textRenderer, TABS[i], tabW - 8)), bb -> { tab = idx; scroll = 0; clearAndInit(); })
                    .dimensions(px + 12 + i * (tabW + 4), py + 34, tabW, 16).build();
            b.active = i != tab;
            addDrawableChild(b);
        }

        // rows
        Row[] rows = PAGES[tab];
        scroll = MathHelper.clamp(scroll, 0, maxScroll());
        for (int i = 0; i < rows.length; i++) {
            int line = i / cols - scroll;
            if (line < 0 || line >= rowsVisible) continue;
            int rx = px + 12 + (i % cols) * (colW + 12);
            int ry = contentTop + line * 18;
            Row r = rows[i];
            if (r.kind() == 1) {
                boolean on = "true".equals(values.get(r.key()));
                addDrawableChild(btn(on ? "ВКЛ" : "выкл", rx + colW - 46, ry, 46, () -> ManiacClient.send("set", r.key() + "=toggle")));
            } else {
                int v = parse(values.get(r.key()));
                addDrawableChild(btn("-", rx + colW - 70, ry, 14, () -> ManiacClient.send("set", r.key() + "=" + (v - r.step()))));
                addDrawableChild(btn("+", rx + colW - 14, ry, 14, () -> ManiacClient.send("set", r.key() + "=" + (v + r.step()))));
            }
        }

        // footer: presets and start / stop
        boolean running = "true".equals(values.get("running"));
        int startW = 80;
        int presetW = (pw - 24 - startW - 8 - 3 * 4) / 4;
        for (int i = 0; i < PRESETS.length; i++) {
            String p = PRESETS[i][0];
            addDrawableChild(btn(fit(textRenderer, PRESETS[i][1], presetW - 8), px + 12 + i * (presetW + 4), footerY, presetW, () -> ManiacClient.send("preset", p)));
        }
        addDrawableChild(btn(running ? "Стоп" : "Старт", px + pw - 12 - startW, footerY, startW, () -> { ManiacClient.send(running ? "stop" : "start", ""); close(); }));
    }

    int maxScroll() {
        int lines = (PAGES[tab].length + cols - 1) / cols;
        return Math.max(0, lines - rowsVisible);
    }

    ButtonWidget btn(String label, int x, int y, int w, Runnable r) {
        ButtonWidget b = ButtonWidget.builder(Text.literal(label), bb -> r.run()).dimensions(x, y, w, 16).build();
        b.active = canEdit;
        return b;
    }

    static int parse(String s) { try { return Integer.parseInt(s); } catch (Exception e) { return 0; } }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int max = maxScroll();
        if (max > 0) {
            int next = MathHelper.clamp(scroll - (int) Math.signum(verticalAmount), 0, max);
            if (next != scroll) { scroll = next; clearAndInit(); }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    /** Panel, texts and values are drawn as the background, so the widgets are always rendered on top. */
    @Override
    public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        super.renderBackground(ctx, mx, my, delta);
        ctx.fill(px, py, px + pw, py + ph, 0xE00E1015);
        ctx.fill(px, py, px + pw, py + 2, 0xFFC8323C);

        // header: title, location, and the read-only note without sharing pixels
        String title = "МАНЬЯК";
        int titleW = textRenderer.getWidth(title) + 10;
        String note = canEdit ? "" : "только просмотр (нужен OP)";
        int noteW = note.isEmpty() ? 0 : textRenderer.getWidth(note);
        String loc = LOCATION.getOrDefault(values.getOrDefault("location", "camp"), values.getOrDefault("location", "лагерь"));
        text(ctx, textRenderer, title, px + 12, py + 11, RED);
        textFit(ctx, textRenderer, loc + " · настройки матча", px + 12 + titleW, py + 11, pw - 24 - titleW - noteW - 10, DIM);
        if (!note.isEmpty()) textRight(ctx, textRenderer, note, px + pw - 12, py + 11, AMBER);
        ctx.fill(px + 12, py + 28, px + pw - 12, py + 29, 0x22FFFFFF);

        // rows
        Row[] rows = PAGES[tab];
        for (int i = 0; i < rows.length; i++) {
            int line = i / cols - scroll;
            if (line < 0 || line >= rowsVisible) continue;
            int rx = px + 12 + (i % cols) * (colW + 12);
            int ry = contentTop + line * 18;
            Row r = rows[i];
            if (r.kind() == 1) {
                textFit(ctx, textRenderer, r.label(), rx, ry + 4, colW - 46 - 8, TEXT);
            } else {
                String v = values.getOrDefault(r.key(), "?") + (r.unit().isEmpty() ? "" : " " + r.unit());
                int controls = 70;
                textFit(ctx, textRenderer, r.label(), rx, ry + 4, colW - controls - 8, TEXT);
                int vx = rx + colW - controls + 14 + 21;
                ctx.drawCenteredTextWithShadow(textRenderer, fit(textRenderer, v, 40), vx, ry + 4, 0xFFFFFFFF);
            }
        }
        if (maxScroll() > 0) {
            int trackH = contentBottom - contentTop;
            int lines = (rows.length + cols - 1) / cols;
            int thumbH = Math.max(12, trackH * rowsVisible / lines);
            int thumbY = contentTop + (trackH - thumbH) * scroll / maxScroll();
            ctx.fill(px + pw - 7, contentTop, px + pw - 5, contentBottom, 0x22FFFFFF);
            ctx.fill(px + pw - 7, thumbY, px + pw - 5, thumbY + thumbH, 0x99FFFFFF);
        }
        ctx.fill(px + 12, footerY - 4, px + pw - 12, footerY - 3, 0x22FFFFFF);
    }

    @Override public boolean shouldPause() { return false; }
}
