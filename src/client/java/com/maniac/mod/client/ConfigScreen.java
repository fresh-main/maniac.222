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
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.maniac.mod.client.UiKit.*;

/**
 * F7: match settings in tabs, drawn like the match HUD. The panel fills the window (8 px margin), text is measured and cut
 * with an ellipsis, a tab scrolls with the wheel. Sliders can be dragged, - and + repeat while held, arrow keys work too.
 */
public class ConfigScreen extends Screen {
    static final Map<String, String> values = new LinkedHashMap<>();
    /** Values the player has just changed here; they win over the server snapshot until the next one arrives. */
    static final Map<String, Integer> pending = new HashMap<>();
    static boolean canEdit;

    static final int CARD = 0xFF2B2A2F, SLOT = 0xFF141417, CARD_H = 52, ROW_H = 58;

    /** kind 0 = number with a slider and - / +, kind 1 = on/off switch. */
    record Row(String key, String label, String desc, Item icon, int kind, int step, String unit, int min, int max) {
        static Row num(String key, String label, String desc, Item icon, int min, int max, int step, String unit) { return new Row(key, label, desc, icon, 0, step, unit, min, max); }
        static Row on(String key, String label, String desc, Item icon) { return new Row(key, label, desc, icon, 1, 0, "", 0, 0); }
    }

    record Btn(int x, int y, int w, int h, String label, int color, int led, int fill, String[] icon, boolean active, boolean enabled, Runnable run) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    record Slider(int x, int y, int w, int h, Row row) {
        boolean contains(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    static final String[] TABS = {"Раунд", "Игроки", "Механики", "Побеги"};
    static final Row[][] PAGES = {
            {Row.num("maniacCount", "Маньяков", "Настройка количества маньяков в раунде", Items.IRON_AXE, 1, 3, 1, ""),
                    Row.num("maxPolicemen", "Полицейских", "Полицейских может быть от 1 до 3.", Items.SHIELD, 1, 3, 1, ""),
                    Row.on("gameTimer", "Таймер игры", "Завершает раунд по истечении времени", Items.REPEATER),
                    Row.num("gameMinutes", "Время раунда", "Лимит времени раунда", Items.CLOCK, 15, 30, 1, "мин"),
                    Row.num("huntSeconds", "Таймер охоты", "Продолжительность охоты маньяка", Items.SKELETON_SKULL, 10, 600, 10, "с"),
                    Row.num("policeHuntSeconds", "Таймер полиции", "Продолжительность фазы полиции", Items.IRON_HELMET, 10, 600, 10, "с"),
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
                    Row.num("bearTrapCooldown", "Перезарядка капкана", "Задержка повторного использования", Items.IRON_INGOT, 30, 180, 5, "с"),
                    Row.num("wireTrapCooldown", "Перезарядка проволоки", "Задержка повторного использования", Items.STRING, 30, 180, 5, "с")},
            {Row.on("escapeTruck", "Грузовик", "Побег на грузовике", Items.MINECART),
                    Row.on("escapeBoat", "Лодка", "Побег на лодке", Items.OAK_BOAT),
                    Row.on("escapeRadio", "Рация", "Вызов полиции по рации в лагере", Items.NOTE_BLOCK),
                    Row.on("escapeCheckpoint", "Контрольный выход", "КПП в лагере или лифт на фабрике", Items.IRON_DOOR),
                    Row.on("escapeHelicopter", "Вертолёт", "Вызов полиции по телефону", Items.COMPASS)}};

    static final String[][] TAB_ICON = {Icons.CLOCK, Icons.MAN, Icons.BOLT, Icons.DOOR};
    static final String[] PRESET_KEYS = {"easy", "normal", "hard", "extreme"};
    static final String[] PRESET_NAMES = {"Лёгкий", "Обычный", "Сложный", "Экстрим"};
    static final int[] PRESET_COLORS = {GREEN, BLUE, AMBER, RED};
    static final Map<String, String> LOCATION = Map.of("camp", "Лагерь", "christmas_factory", "Рождественская фабрика");

    /** The factory has its own exit routes. Truck, boat and radio belong to the camp. */
    static Row[] pageRows() {
        if (tab != 3 || !"christmas_factory".equals(values.get("location"))) return PAGES[tab];
        return java.util.Arrays.stream(PAGES[tab])
                .filter(r -> r.key().equals("escapeCheckpoint") || r.key().equals("escapeHelicopter"))
                .toArray(Row[]::new);
    }

    static int tab;
    int scroll, focus;
    final List<Btn> btns = new ArrayList<>();
    final List<Slider> sliders = new ArrayList<>();
    Slider dragging;
    Integer dragValue;
    Row heldRow;
    int heldDir;
    long heldSince, lastRepeat;

    int px, py, pw, ph, cols, colW, rowsVisible, contentTop, contentBottom, footerY, insetY;

    public ConfigScreen() { super(Text.literal("Маньяк — настройки")); }

    static void receive(String data, boolean edit) {
        values.clear();
        pending.clear();
        for (String kv : data.split(";")) { String[] p = kv.split("=", 2); if (p.length == 2) values.put(p[0], p[1]); }
        canEdit = edit;
        if (MinecraftClient.getInstance().currentScreen instanceof ConfigScreen s && s.textRenderer != null) s.rebuild();
    }

    @Override
    protected void init() {
        pw = Math.min(740, width - 16);
        ph = Math.min(450, height - 16);
        px = (width - pw) / 2;
        py = (height - ph) / 2;
        footerY = py + ph - 8 - 26;
        insetY = py + 50;
        contentTop = py + 54;
        contentBottom = footerY - 14;
        cols = pw >= 480 ? 2 : 1;
        colW = (pw - 36 - (cols - 1) * 8) / cols;
        rowsVisible = Math.max(1, (contentBottom - contentTop) / ROW_H);
        rebuild();
    }

    static int parse(String s) { try { return Integer.parseInt(s); } catch (Exception e) { return 0; } }

    static int value(Row r) {
        Integer p = pending.get(r.key());
        return p != null ? p : parse(values.get(r.key()));
    }

    static boolean isOn(Row r) {
        return pending.containsKey(r.key()) ? pending.get(r.key()) != 0 : "true".equals(values.get(r.key()));
    }

    void toggle(Row r) {
        if (!canEdit) return;
        boolean next = !isOn(r);
        pending.put(r.key(), next ? 1 : 0);
        send(r.key(), Boolean.toString(next));
        rebuild();
    }

    static void send(String key, String val) { ManiacClient.send("set", key + "=" + val); }

    /** Moves a number by {@code dir} steps, clamped to the range of the row. */
    static void step(Row r, int dir, int mult) {
        if (!canEdit || r.kind() != 0) return;
        int v = MathHelper.clamp(value(r) + dir * r.step() * mult, r.min(), r.max());
        if (v == value(r)) return;
        pending.put(r.key(), v);
        send(r.key(), String.valueOf(v));
    }

    static void setTo(Row r, int v) {
        v = MathHelper.clamp(v, r.min(), r.max());
        if (!canEdit || v == value(r)) return;
        pending.put(r.key(), v);
        send(r.key(), String.valueOf(v));
    }

    /** Convert a position on the track to a value on the setting's step grid. */
    static int sliderValue(Slider s, double mouseX) {
        Row r = s.row();
        double fraction = MathHelper.clamp((mouseX - s.x()) / Math.max(1, s.w() - 1), 0.0, 1.0);
        if (fraction >= 1.0) return r.max();
        int v = r.min() + (int) Math.round(fraction * (r.max() - r.min()) / r.step()) * r.step();
        return MathHelper.clamp(v, r.min(), r.max());
    }

    int displayedValue(Row r) {
        return dragging != null && dragging.row().key().equals(r.key()) && dragValue != null
                ? dragValue : value(r);
    }

    void focusCard(double mouseX, double mouseY) {
        Row[] rows = pageRows();
        for (int i = 0; i < rows.length; i++) {
            int line = i / cols - scroll;
            if (line < 0 || line >= rowsVisible) continue;
            int x = px + 12 + (i % cols) * (colW + 8);
            int y = contentTop + line * ROW_H;
            if (mouseX >= x && mouseX < x + colW && mouseY >= y && mouseY < y + CARD_H) {
                focus = i;
                return;
            }
        }
    }

    int maxScroll() {
        int lines = (pageRows().length + cols - 1) / cols;
        return Math.max(0, lines - rowsVisible);
    }

    void rebuild() {
        btns.clear();
        sliders.clear();
        int tabW = (pw - 16 - (TABS.length - 1) * 4) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int idx = i;
            boolean active = i == tab;
            btns.add(new Btn(px + 8 + i * (tabW + 4), py + 16, tabW, 18, fit(textRenderer, TABS[i], tabW - 24), active ? TEXT : DIM, 0, 0, TAB_ICON[i], active, true, () -> { tab = idx; scroll = 0; focus = 0; rebuild(); }));
        }

        Row[] rows = pageRows();
        scroll = MathHelper.clamp(scroll, 0, maxScroll());
        focus = MathHelper.clamp(focus, 0, rows.length - 1);
        for (int i = 0; i < rows.length; i++) {
            int line = i / cols - scroll;
            if (line < 0 || line >= rowsVisible) continue;
            int rx = px + 12 + (i % cols) * (colW + 8);
            int by = contentTop + line * ROW_H + 36;
            Row r = rows[i];
            if (r.kind() == 1) {
                boolean on = isOn(r);
                btns.add(new Btn(rx + 8, by, 62, 12, on ? "Включено" : "Выключено", on ? GREEN : DIM, 0, 0, null, false, canEdit, () -> toggle(r)));
            } else {
                int cx = rx + colW - 4 - 76;
                btns.add(new Btn(cx, by, 14, 12, "-", TEXT, 0, 0, null, false, canEdit, () -> { step(r, -1, 1); startHold(r, -1); }));
                btns.add(new Btn(cx + 62, by, 14, 12, "+", TEXT, 0, 0, null, false, canEdit, () -> { step(r, 1, 1); startHold(r, 1); }));
                sliders.add(new Slider(rx + 8, by - 2, colW - 8 - 76 - 14, 16, r));
            }
        }

        boolean running = "true".equals(values.get("running"));
        int startW = 64;
        for (int i = 0; i < PRESET_KEYS.length; i++) {
            String p = PRESET_KEYS[i];
            int presetW = presetWidth(startW);
            btns.add(new Btn(px + 8 + i * (presetW + 4), footerY, presetW, 26, fit(textRenderer, PRESET_NAMES[i], presetW - 10), TEXT, PRESET_COLORS[i], 0, null, false, canEdit, () -> ManiacClient.send("preset", p)));
        }
        btns.add(new Btn(px + pw - 8 - startW, footerY, startW, 26, running ? "СТОП" : "СТАРТ", 0xFFFFFFFF, 0, running ? RUST : 0xFF2E9E57, null, false, canEdit, () -> { ManiacClient.send(running ? "stop" : "start", ""); close(); }));
    }

    int presetWidth(int startW) { return (pw - 16 - startW - 8 - 12) / 4; }

    void startHold(Row r, int dir) {
        heldRow = r;
        heldDir = dir;
        heldSince = lastRepeat = System.currentTimeMillis();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            focusCard(mouseX, mouseY);
            for (Slider s : sliders) {
                if (canEdit && s.contains(mouseX, mouseY)) { dragging = s; drag(mouseX); return true; }
            }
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

    void drag(double mouseX) {
        if (dragging == null) return;
        dragValue = sliderValue(dragging, mouseX);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging != null) { drag(mouseX); return true; }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && dragging != null) {
            drag(mouseX);
            if (dragValue != null) setTo(dragging.row(), dragValue);
            dragging = null;
            dragValue = null;
            heldRow = null;
            return true;
        }
        heldRow = null;
        return super.mouseReleased(mouseX, mouseY, button);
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
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        Row[] rows = pageRows();
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        switch (keyCode) {
            case GLFW.GLFW_KEY_TAB -> { tab = (tab + (shift ? TABS.length - 1 : 1)) % TABS.length; scroll = 0; focus = 0; rebuild(); return true; }
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_UP -> {
                int dir = keyCode == GLFW.GLFW_KEY_DOWN ? cols : -cols;
                focus = MathHelper.clamp(focus + dir, 0, rows.length - 1);
                int line = focus / cols;
                if (line < scroll) scroll = line;
                if (line >= scroll + rowsVisible) scroll = line - rowsVisible + 1;
                rebuild();
                return true;
            }
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_RIGHT -> {
                int dir = keyCode == GLFW.GLFW_KEY_RIGHT ? 1 : -1;
                if (cols > 1 && !shift && rows[focus].kind() == 1) { focus = MathHelper.clamp(focus + dir, 0, rows.length - 1); rebuild(); return true; }
                step(rows[focus], dir, shift ? 10 : 1);
                return true;
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (canEdit && rows[focus].kind() == 1) { toggle(rows[focus]); return true; }
            }
            case GLFW.GLFW_KEY_PAGE_DOWN, GLFW.GLFW_KEY_PAGE_UP -> {
                scroll = MathHelper.clamp(scroll + (keyCode == GLFW.GLFW_KEY_PAGE_DOWN ? 1 : -1), 0, maxScroll());
                rebuild();
                return true;
            }
            default -> {}
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        long now = System.currentTimeMillis();
        if (heldRow != null && now - heldSince > 400 && now - lastRepeat > 70) {
            step(heldRow, heldDir, now - heldSince > 1500 ? 5 : 1);
            lastRepeat = now;
        }
        String locId = values.getOrDefault("location", "camp");
        String loc = LOCATION.getOrDefault(locId, locId).toUpperCase(Locale.ROOT);
        String note = canEdit ? "" : "только просмотр (нужен OP)";
        int noteW = note.isEmpty() ? 0 : textRenderer.getWidth(note) + 10;
        framed(ctx, textRenderer, px, py, pw, ph, fit(textRenderer, "НАСТРОЙКИ МАТЧА · " + loc, pw - 12 - noteW), RUST);
        if (!note.isEmpty()) ctx.drawText(textRenderer, note, px + pw - 6 - (noteW - 10), py + 3, 0xFFFFE9B0, false);

        textFit(ctx, textRenderer, "Параметры · " + TABS[tab], px + 10, py + 39, pw / 2, TEXT);
        textRight(ctx, textRenderer, canEdit ? "Изменения сохраняются автоматически" : "Редактирование недоступно", px + pw - 10, py + 39, DIM);
        inset(ctx, px + 8, insetY, pw - 16, contentBottom + 4 - insetY);
        Row[] rows = pageRows();
        for (int i = 0; i < rows.length; i++) {
            int line = i / cols - scroll;
            if (line < 0 || line >= rowsVisible) continue;
            card(ctx, rows[i], px + 12 + (i % cols) * (colW + 8), contentTop + line * ROW_H, i == focus, mx, my);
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
        ctx.drawTextWithShadow(textRenderer, "Пресеты сложности", px + 8, footerY - 11, DIM);
        for (int i = 0; i < rows.length; i++) {
            int line = i / cols - scroll;
            if (line < 0 || line >= rowsVisible) continue;
            int x = px + 12 + (i % cols) * (colW + 8);
            int y = contentTop + line * ROW_H;
            if (mx >= x && mx < x + colW && my >= y && my < y + 32) {
                Row r = rows[i];
                String help = r.kind() == 0 ? r.desc() + " · " + r.min() + "–" + r.max()
                        + (r.unit().isEmpty() ? "" : " " + r.unit()) + " · Шаг " + r.step() : r.desc();
                List<String> lines = Toasts.wrap(textRenderer, help, Math.min(220, width - 24));
                int tw = 0;
                for (String lineText : lines) tw = Math.max(tw, textRenderer.getWidth(lineText));
                int tx = MathHelper.clamp(mx + 10, 4, Math.max(4, width - tw - 14));
                int ty = MathHelper.clamp(my + 12, 4, Math.max(4, height - lines.size() * 10 - 12));
                plate(ctx, tx, ty, tw + 10, lines.size() * 10 + 8, 1, false);
                for (int j = 0; j < lines.size(); j++) ctx.drawTextWithShadow(textRenderer, lines.get(j), tx + 5, ty + 4 + j * 10, TEXT);
                break;
            }
        }
    }

    void card(DrawContext ctx, Row r, int rx, int ry, boolean focused, int mx, int my) {
        ctx.fill(rx, ry, rx + colW, ry + CARD_H, CARD);
        ctx.fill(rx, ry, rx + colW, ry + 1, 0x18FFFFFF);
        frame(ctx, rx, ry, colW, CARD_H, focused ? 0xFF8A93A3 : 0xFF0A0A0C);
        ctx.fill(rx + 4, ry + 4, rx + 24, ry + 24, SLOT);
        frame(ctx, rx + 4, ry + 4, 20, 20, 0xFF000000);
        ctx.drawItem(new ItemStack(r.icon()), rx + 6, ry + 6);
        textFit(ctx, textRenderer, r.label(), rx + 30, ry + 4, colW - 34, TEXT);
        textFit(ctx, textRenderer, r.desc(), rx + 30, ry + 16, colW - 34, DIM);
        if (r.kind() != 0) return;
        int v = displayedValue(r), by = ry + 36, cx = rx + colW - 4 - 76;
        int barW = colW - 8 - 76 - 14;
        float f = r.max() > r.min() ? MathHelper.clamp((v - r.min()) / (float) (r.max() - r.min()), 0, 1) : 0;
        boolean active = dragging != null && dragging.row().key().equals(r.key());
        boolean hover = canEdit && mx >= rx + 8 && mx < rx + 8 + barW && my >= by - 2 && my < by + 14;
        int steps = (r.max() - r.min()) / Math.max(1, r.step());
        cells(ctx, rx + 8, by + 3, barW, 6, f, canEdit ? (active || hover ? AMBER : RED) : DIM, steps > 20 ? 10 : steps);
        int hx = rx + 8 + (int) ((barW - 3) * f);
        ctx.fill(hx - 2, by, hx + 5, by + 12, EDGE_OUT);
        ctx.fill(hx - 1, by + 1, hx + 4, by + 11, active || hover ? AMBER : TEXT);
        ctx.fill(hx, by + 2, hx + 3, by + 3, 0xFFFFFFFF);
        String s = v + (r.unit().isEmpty() ? "" : " " + r.unit());
        inset(ctx, cx + 16, by, 44, 12);
        ctx.drawCenteredTextWithShadow(textRenderer, fit(textRenderer, s, 40), cx + 38, ty(by, 12), 0xFFFFFFFF);
    }

    static int ty(int y, int h) { return y + (h - 7) / 2; }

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
        int shift = b.active() ? 1 : 0;
        if (b.label().isEmpty()) {
            if (b.led() != 0) {
                ctx.fill(b.x() + 5, b.y() + 4, b.x() + 9, b.y() + 8, b.enabled() ? b.led() : 0xFF3A3A40);
                frame(ctx, b.x() + 5, b.y() + 4, 4, 4, 0xFF000000);
            }
            return;
        }
        int textW = textRenderer.getWidth(b.label());
        int iconW = b.icon() == null ? 0 : Icons.w(b.icon()) + 4;
        int ledW = b.led() == 0 ? 0 : 7;
        int x0 = b.x() + (b.w() - textW - iconW - ledW) / 2;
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
        ctx.drawTextWithShadow(textRenderer, b.label(), x0, ty(b.y(), b.h()) + shift, tc);
    }

    @Override public boolean shouldPause() { return false; }
}
