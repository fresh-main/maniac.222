package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.maniac.mod.client.UiKit.*;

/**
 * F7: match settings in tabs, drawn in the same metal style as the match HUD. The panel adapts to the window, text is
 * measured and cut with an ellipsis, and a tab scrolls with the mouse wheel when it does not fit.
 */
public class ConfigScreen extends Screen {
    static final Map<String, String> values = new LinkedHashMap<>();
    static boolean canEdit;

    static final int CARD = 0xFF2B2A2F, SLOT = 0xFF141417, CARD_H = 36, ROW_H = 39, CTRL_W = 78;

    /** kind 0 = number with - / +, kind 1 = on/off switch. */
    record Row(String key, String label, String desc, Item icon, int kind, int step, String unit, int min, int max) {
        static Row num(String key, String label, String desc, Item icon, int min, int max, int step, String unit) { return new Row(key, label, desc, icon, 0, step, unit, min, max); }
        static Row on(String key, String label, String desc, Item icon) { return new Row(key, label, desc, icon, 1, 0, "", 0, 0); }
    }

    record Btn(int x, int y, int w, int h, String label, int color, int led, int fill, String[] icon, boolean active, boolean enabled, Runnable run) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    static final String[] TABS = {"Матч", "Игроки", "Механики", "Выходы"};
    static final Row[][] PAGES = {
            {Row.num("maniacCount", "Маньяков", "Сколько игроков охотятся", Items.IRON_AXE, 1, 3, 1, ""),
                    Row.num("minPlayers", "Мин. игроков", "Минимум для старта матча", Items.PLAYER_HEAD, 2, 10, 1, ""),
                    Row.num("maxPolicemen", "Полицейских", "Максимум полиции в раунде", Items.SHIELD, 1, 3, 1, ""),
                    Row.num("gameMinutes", "Длительность матча", "Время до победы выживших", Items.CLOCK, 15, 30, 1, "мин"),
                    Row.on("gameTimer", "Таймер матча", "Таймер матча на экране", Items.REPEATER),
                    Row.num("huntSeconds", "Охота", "Длительность охоты маньяка", Items.SKELETON_SKULL, 10, 600, 10, "с"),
                    Row.num("policeHuntSeconds", "Охота полиции", "Длительность охоты полиции", Items.IRON_HELMET, 10, 600, 10, "с"),
                    Row.num("stunSeconds", "Оглушение", "Сколько маньяк оглушён", Items.BLAZE_ROD, 1, 30, 1, "с"),
                    Row.on("newYear", "Новогодний режим", "Праздничное оформление карты", Items.SPRUCE_SAPLING)},
            {Row.num("playerMaxHp", "HP выживших", "Здоровье выживших в хп", Items.GOLDEN_APPLE, 2, 12, 2, ""),
                    Row.num("maniacMaxHp", "HP маньяка", "Здоровье маньяка в хп", Items.WITHER_SKELETON_SKULL, 2, 12, 1, ""),
                    Row.num("medkitsPerPlayer", "Таблеток на игрока", "Таблеток каждому игроку", Items.HONEY_BOTTLE, 0, 4, 1, ""),
                    Row.num("maxMedkits", "Макс. таблеток", "Всего таблеток на карте", Items.CHEST, 0, 32, 1, ""),
                    Row.num("maxPillsUse", "Безопасных таблеток", "Сколько можно принять безопасно", Items.POTION, 0, 8, 1, ""),
                    Row.num("capacity", "Вместимость (вес)", "Сколько веса можно нести", Items.BARREL, 1, 20, 1, ""),
                    Row.on("stamina", "Выносливость выживших", "Усталость выживших при беге", Items.SUGAR),
                    Row.num("survivorStamina", "Запас выживших", "Максимальный запас сил", Items.SUGAR, 100, 2000, 25, ""),
                    Row.num("survivorStaminaJump", "Прыжок выживших", "Трата сил на прыжок", Items.RABBIT_FOOT, 0, 100, 5, ""),
                    Row.num("survivorStaminaSprint", "Бег выживших", "Трата сил на бег", Items.LEATHER_BOOTS, 0, 50, 1, ""),
                    Row.on("maniacStamina", "Выносливость маньяка", "Усталость маньяка при беге", Items.FERMENTED_SPIDER_EYE),
                    Row.num("maniacStaminaMax", "Запас маньяка", "Максимальный запас сил", Items.GLOWSTONE_DUST, 100, 2000, 25, ""),
                    Row.num("maniacStaminaJump", "Прыжок маньяка", "Трата сил на прыжок", Items.SLIME_BALL, 0, 100, 5, ""),
                    Row.num("maniacStaminaSprint", "Бег маньяка", "Трата сил на бег", Items.IRON_BOOTS, 0, 50, 1, "")},
            {Row.on("cameras", "Камеры", "Камеры наблюдения на карте", Items.ENDER_EYE),
                    Row.on("blackout", "Рубильник", "Рубильник отключает свет", Items.LEVER),
                    Row.on("traps", "Ловушки", "Ловушки на карте", Items.TRIPWIRE_HOOK),
                    Row.on("infection", "Заражение", "Режим заражения", Items.SPIDER_EYE),
                    Row.on("safeZones", "Безопасные зоны", "Безопасные зоны для выживших", Items.OAK_DOOR),
                    Row.on("darkMap", "Тёмная карта", "Карта погружена во тьму", Items.BLACK_CONCRETE),
                    Row.on("roles", "Роли", "Особые роли игроков", Items.NAME_TAG)},
            {Row.on("escapeTruck", "Грузовик", "Побег на грузовике", Items.MINECART),
                    Row.on("escapeBoat", "Лодка", "Побег на лодке", Items.OAK_BOAT),
                    Row.on("escapeRadio", "Рация", "Побег через рацию", Items.NOTE_BLOCK),
                    Row.on("escapeCheckpoint", "КПП", "Побег через КПП", Items.IRON_DOOR)}};

    static final String[][] TAB_ICON = {Icons.CLOCK, Icons.MAN, Icons.BOLT, Icons.DOOR};
    static final String[][] PRESETS = {{"easy", "Лёгкий"}, {"normal", "Обычный"}, {"hard", "Сложный"}, {"extreme", "Экстрим"}};
    static final int[] PRESET_COLORS = {GREEN, BLUE, AMBER, RED};
    static final Map<String, String> LOCATION = Map.of("camp", "Лагерь", "christmas_factory", "Рождественская фабрика");

    static int tab;
    int scroll;
    final List<Btn> btns = new ArrayList<>();

    int px, py, pw, ph, cols, colW, rowsVisible, contentTop, contentBottom, footerY, insetY;

    public ConfigScreen() { super(Text.literal("Маньяк — настройки")); }

    static void receive(String data, boolean edit) {
        values.clear();
        for (String kv : data.split(";")) { String[] p = kv.split("=", 2); if (p.length == 2) values.put(p[0], p[1]); }
        canEdit = edit;
        if (MinecraftClient.getInstance().currentScreen instanceof ConfigScreen s && s.textRenderer != null) s.rebuild();
    }

    @Override
    protected void init() {
        pw = Math.min(width - 16, 440);
        ph = Math.min(height - 16, 270);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        footerY = py + ph - 26;
        insetY = py + 38;
        contentTop = py + 42;
        contentBottom = footerY - 8;
        cols = pw >= 330 ? 2 : 1;
        colW = (pw - 32 - (cols - 1) * 6) / cols;
        rowsVisible = Math.max(1, (contentBottom - contentTop) / ROW_H);
        rebuild();
    }

    void rebuild() {
        btns.clear();
        int tabW = (pw - 16 - (TABS.length - 1) * 4) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int idx = i;
            boolean active = i == tab;
            btns.add(new Btn(px + 8 + i * (tabW + 4), py + 16, tabW, 18, fit(textRenderer, TABS[i], tabW - 24), active ? TEXT : DIM, 0, 0, TAB_ICON[i], active, true, () -> { tab = idx; scroll = 0; rebuild(); }));
        }

        Row[] rows = PAGES[tab];
        scroll = MathHelper.clamp(scroll, 0, maxScroll());
        for (int i = 0; i < rows.length; i++) {
            int line = i / cols - scroll;
            if (line < 0 || line >= rowsVisible) continue;
            int rx = px + 14 + (i % cols) * (colW + 6);
            int by = contentTop + line * ROW_H + 22;
            Row r = rows[i];
            if (r.kind() == 1) {
                boolean on = "true".equals(values.get(r.key()));
                btns.add(new Btn(rx + colW - 4 - 50, by, 50, 12, on ? "ВКЛ" : "выкл", on ? GREEN : DIM, on ? GREEN : 0xFF5A2A2A, 0, null, false, canEdit, () -> ManiacClient.send("set", r.key() + "=toggle")));
            } else {
                int v = parse(values.get(r.key()));
                int cx = rx + colW - 4 - CTRL_W;
                btns.add(new Btn(cx, by, 14, 12, "-", TEXT, 0, 0, null, false, canEdit, () -> ManiacClient.send("set", r.key() + "=" + (v - r.step()))));
                btns.add(new Btn(cx + CTRL_W - 14, by, 14, 12, "+", TEXT, 0, 0, null, false, canEdit, () -> ManiacClient.send("set", r.key() + "=" + (v + r.step()))));
            }
        }

        boolean running = "true".equals(values.get("running"));
        int startW = pw < 340 ? 56 : 80;
        int presetW = (pw - 16 - startW - 8 - 3 * 4) / 4;
        for (int i = 0; i < PRESETS.length; i++) {
            String p = PRESETS[i][0];
            btns.add(new Btn(px + 8 + i * (presetW + 4), footerY, presetW, 18, fit(textRenderer, PRESETS[i][1], presetW - 18), TEXT, PRESET_COLORS[i], 0, null, false, canEdit, () -> ManiacClient.send("preset", p)));
        }
        btns.add(new Btn(px + pw - 8 - startW, footerY, startW, 18, running ? "Стоп" : "Старт", 0xFFFFFFFF, 0, running ? RUST : 0xFF2E9E57, null, false, canEdit, () -> { ManiacClient.send(running ? "stop" : "start", ""); close(); }));
    }

    int maxScroll() {
        int lines = (PAGES[tab].length + cols - 1) / cols;
        return Math.max(0, lines - rowsVisible);
    }

    static int parse(String s) { try { return Integer.parseInt(s); } catch (Exception e) { return 0; } }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            for (Btn b : btns) {
                if (b.enabled() && b.contains(mouseX, mouseY)) {
                    MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                    b.run().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int max = maxScroll();
        if (max > 0) {
            int next = MathHelper.clamp(scroll - (int) Math.signum(verticalAmount), 0, max);
            if (next != scroll) { scroll = next; rebuild(); }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        String loc = LOCATION.getOrDefault(values.getOrDefault("location", "camp"), values.getOrDefault("location", "лагерь"));
        String note = canEdit ? "" : "только просмотр (нужен OP)";
        int noteW = note.isEmpty() ? 0 : textRenderer.getWidth(note) + 10;
        framed(ctx, textRenderer, px, py, pw, ph, fit(textRenderer, "НАСТРОЙКИ МАТЧА · " + loc, pw - 12 - noteW), RUST);
        if (!note.isEmpty()) ctx.drawText(textRenderer, note, px + pw - 6 - (noteW - 10), py + 3, 0xFFFFE9B0, false);

        inset(ctx, px + 8, insetY, pw - 16, contentBottom + 4 - insetY);
        Row[] rows = PAGES[tab];
        for (int i = 0; i < rows.length; i++) {
            int line = i / cols - scroll;
            if (line < 0 || line >= rowsVisible) continue;
            card(ctx, rows[i], px + 14 + (i % cols) * (colW + 6), contentTop + line * ROW_H);
        }
        if (maxScroll() > 0) {
            int trackH = contentBottom - contentTop;
            int lines = (rows.length + cols - 1) / cols;
            int thumbH = Math.max(12, trackH * rowsVisible / lines);
            int thumbY = contentTop + (trackH - thumbH) * scroll / maxScroll();
            ctx.fill(px + pw - 15, contentTop, px + pw - 12, contentBottom, CELL);
            ctx.fill(px + pw - 15, thumbY, px + pw - 12, thumbY + thumbH, 0xFF8A888C);
        }
        for (Btn b : btns) button(ctx, b, mx, my);
    }

    void card(DrawContext ctx, Row r, int rx, int ry) {
        ctx.fill(rx, ry, rx + colW, ry + CARD_H, CARD);
        ctx.fill(rx, ry, rx + colW, ry + 1, 0x18FFFFFF);
        frame(ctx, rx, ry, colW, CARD_H, 0xFF0A0A0C);
        ctx.fill(rx + 4, ry + 4, rx + 24, ry + 24, SLOT);
        frame(ctx, rx + 4, ry + 4, 20, 20, 0xFF000000);
        ctx.drawItem(new ItemStack(r.icon()), rx + 6, ry + 6);
        textFit(ctx, textRenderer, r.label(), rx + 30, ry + 4, colW - 34, 0xFFFFFFFF);
        textFit(ctx, textRenderer, r.desc(), rx + 30, ry + 13, colW - 34, DIM);
        if (r.kind() != 0) return;
        int v = parse(values.get(r.key()));
        int barW = colW - 30 - CTRL_W - 10;
        float f = r.max() > r.min() ? (v - r.min()) / (float) (r.max() - r.min()) : 0;
        segBar(ctx, rx + 30, ry + 25, barW, 4, f, RED);
        String s = values.getOrDefault(r.key(), "?") + (r.unit().isEmpty() ? "" : " " + r.unit());
        int cx = rx + colW - 4 - CTRL_W;
        inset(ctx, cx + 16, ry + 22, CTRL_W - 32, 12);
        ctx.drawCenteredTextWithShadow(textRenderer, fit(textRenderer, s, CTRL_W - 34), cx + CTRL_W / 2, ry + 24, 0xFFFFFFFF);
    }

    void button(DrawContext ctx, Btn b, int mx, int my) {
        boolean hover = b.enabled() && b.contains(mx, my);
        int base = b.fill() != 0 ? b.fill() : b.active() ? 0xFF3C3A41 : 0xFF2E2D33;
        if (hover) base = mix(base, 0xFFFFFFFF, 0.14f);
        ctx.fill(b.x(), b.y(), b.x() + b.w(), b.y() + b.h(), base);
        ctx.fill(b.x(), b.y(), b.x() + b.w(), b.y() + 1, 0x30FFFFFF);
        ctx.fill(b.x(), b.y() + b.h() - 1, b.x() + b.w(), b.y() + b.h(), 0x66000000);
        frame(ctx, b.x(), b.y(), b.w(), b.h(), 0xFF0A0A0C);
        if (b.active()) ctx.fill(b.x() + 1, b.y() + 1, b.x() + b.w() - 1, b.y() + 3, RED);
        int tc = b.enabled() ? b.color() : 0xFF6B6B72;
        int textW = textRenderer.getWidth(b.label());
        int iconW = b.icon() == null ? 0 : Icons.w(b.icon()) + 4;
        int ledW = b.led() == 0 ? 0 : 7;
        int x0 = b.x() + (b.w() - textW - iconW - ledW) / 2;
        int shift = b.active() ? 1 : 0;
        if (b.led() != 0) {
            int ly = b.y() + (b.h() - 4) / 2;
            ctx.fill(x0, ly, x0 + 4, ly + 4, b.enabled() ? b.led() : 0xFF3A3A40);
            frame(ctx, x0, ly, 4, 4, 0xFF000000);
            x0 += ledW;
        }
        if (b.icon() != null) {
            icon(ctx, b.icon(), x0, b.y() + (b.h() - Icons.h(b.icon())) / 2 + shift, tc);
            x0 += iconW;
        }
        ctx.drawTextWithShadow(textRenderer, b.label(), x0, b.y() + (b.h() - 7) / 2 + shift, tc);
    }

    @Override public boolean shouldPause() { return false; }
}
