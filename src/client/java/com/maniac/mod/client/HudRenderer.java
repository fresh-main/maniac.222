package com.maniac.mod.client;

import com.maniac.mod.client.UiKit.Rect;
import com.maniac.mod.net.Net;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.maniac.mod.client.UiKit.*;

/**
 * Match HUD on metal plates. Zones (nothing may overlap): top-center timer while a countdown runs, left-bottom column
 * (counters and dossier, or counters and the "you are out" plate), right-middle toasts, right-bottom coins, bottom-center
 * panel (health, stamina) above the tray, hold dial and its plate under the crosshair.
 */
public final class HudRenderer {
    static final String[] ROLE = {"", "ВЫЖИВШИЙ", "МАНЬЯК", "ПОЛИЦИЯ", "МЁРТВ", "СБЕЖАЛ"};
    static final int[] ROLE_COL = {0xFFFFFFFF, GREEN, RED, BLUE, 0xFF9CA3AF, GREEN};
    static final int[] ROLE_HEAD = {0xFF5A5860, 0xFF2E9E57, RUST, 0xFF2F66C0, 0xFF55545A, 0xFF2E9E57};
    static final Map<String, String> LOCATIONS = Map.of("camp", "Лагерь", "christmas_factory", "Рождественская фабрика");
    static final int MARGIN = 8;
    static final int PANEL_MIN = 192;

    record Count(String label, String value, int color) {}

    record Tag(String text, int color) {}

    record Ability(String label, String key, int state, int ticks, int total) {}

    record Dossier(int w, int h, List<List<Tag>> lines, int[] rowH) {}

    /** Sizes that depend on the window height: below 250 scaled pixels the compact variant is used. */
    record Metrics(boolean compact, int panelH, int gap, int bm, int plateH, int radius) {
        static Metrics of(int sh) {
            return sh < 250 ? new Metrics(true, 19, 2, 3, 14, 11) : new Metrics(false, 22, 3, 6, 14, 13);
        }
        int trayY(int sh) { return sh - bm - HotbarRenderer.HEIGHT; }
        int panelY(int sh) { return trayY(sh) - gap - panelH; }
        int plateY(int sh) { return panelY(sh) - gap - plateH; }
        int dialTop(int sh) { return plateY(sh) - gap - (2 * radius + 3); }
    }

    private HudRenderer() {}

    static int ty(int y, int h) { return y + (h - 7) / 2; }

    public static void render(DrawContext ctx, RenderTickCounter tc) {
        MinecraftClient mc = MinecraftClient.getInstance();
        HudState.centerTop = HudState.centerBottom = -1;
        HudState.centerHalf = 0;
        HudState.bannerTop = 0;
        HudState.rightInset = 0;
        // F1 hides everything of ours, toasts and banner included
        if (mc.options.hudHidden || mc.player == null || !MenuModes.allowed()
                || mc.currentScreen instanceof PlayerInventoryScreen) {
            HudState.roleTop = -1;
            return;
        }
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        HudState.roleTop = -1;
        if (mc.world != null && mc.world.getScoreboard().getObjectiveForSlot(ScoreboardDisplaySlot.SIDEBAR) != null) HudState.rightInset = 130;
        float dt = tc.getLastFrameDuration();
        Net.Hud h = HudState.hud;
        if (h != null && HudState.inMatch()) drawMatch(ctx, mc, h, sw, sh, dt, !mc.getDebugHud().shouldShowDebugHud());
        else if (HudState.lobby != null && !mc.getDebugHud().shouldShowDebugHud()) drawLobby(ctx, mc, sw, sh);
        Toasts.render(ctx, !mc.getDebugHud().shouldShowDebugHud() && !HudState.flag(4));
    }

    // ------------------------------------------------------------------ match

    static void drawMatch(DrawContext ctx, MinecraftClient mc, Net.Hud h, int sw, int sh, float dt, boolean zones) {
        TextRenderer tr = mc.textRenderer;
        long ms = System.currentTimeMillis();
        int role = Math.min(5, Math.max(0, h.role()));

        if (HudState.flag(2) && role != 2) ctx.fill(0, 0, sw, sh, 0x8C000000);
        if (h.heartbeat() > 0 && role == 1) {
            double period = h.heartbeat() == 3 ? 160.0 : h.heartbeat() == 2 ? 220.0 : 300.0;
            float beat = (float) Math.pow(Math.abs(Math.sin(ms / period)), 3);
            int a = (int) (255 * (0.35f + 0.2f * h.heartbeat()) * (0.35f + 0.65f * beat));
            vignette(ctx, sw, sh, Math.min(255, a), 0xE01212);
            vignette(ctx, sw, sh, Math.min(255, a), 0xE01212);
        }
        if (HudState.flag(16)) vignette(ctx, sw, sh, 200, 0x101010);
        if (HudState.flag(4)) {
            camera(ctx, tr, h, sw, sh, ms);
            return;
        }

        Metrics m = Metrics.of(sh);
        boolean alive = role >= 1 && role <= 3;
        int timerBottom = 0;
        if (h.timeLeft() >= 0 && !mc.options.playerListKey.isPressed()) timerBottom = timer(ctx, tr, h, sw, ms);
        HudState.bannerTop = timerBottom > 0 ? timerBottom + 8 : 6 + 30 + 8;

        int panelW = alive ? panelWidth(tr, h) : 0;
        int panelLeft = alive ? sw / 2 - panelW / 2 : sw;
        ClientPlayerEntity pl = mc.player;
        int armor = alive ? pl.getArmor() : 0;
        if (zones) leftColumn(ctx, tr, h, role, sw, sh, m, panelLeft, panelW, armor > 0, alive);

        if (alive) {
            int trayW = panelW <= 204 ? panelW : PANEL_MIN;
            HotbarRenderer.draw(ctx, tr, mc, sw, sh, trayW, m.bm());
            panel(ctx, tr, h, sw, sh, m, panelW, dt, ms);
            extras(ctx, tr, pl, sw, sh, m, panelW, armor);
            center(ctx, tr, h, sw, sh, m);
            if (h.holdProgress() <= 0 && mc.currentScreen == null) itemName(ctx, tr, mc, sw, sh, m);
        }
        coins(ctx, tr, sw, sh, m, mc);
    }

    // ------------------------------------------------------------------ timer

    /** Digits and a segmented bar; only drawn while a countdown runs. Returns the bottom edge. */
    static int timer(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw, long ms) {
        String t = time(h.timeLeft());
        int secs = h.timeLeft() / 20;
        int base = h.phase() == 2 ? RED : h.phase() == 3 ? BLUE : TEXT;
        int col = secs < 10 ? AMBER : base;
        if (secs < 10) col = alpha(col, 0.78f + 0.22f * (float) Math.sin(ms / 130.0));
        int w = tr.getWidth(t) * 2 + 16, hgt = 30, x = sw / 2 - w / 2, y = 6;
        plate(ctx, x, y, w, hgt, 1f, true);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(x + 8, y + 4, 0);
        ctx.getMatrices().scale(2, 2, 1);
        ctx.drawText(tr, t, 0, 0, col, false);
        ctx.getMatrices().pop();
        float f = h.huntLeft() > 0 ? MathHelper.clamp(h.timeLeft() / (float) h.huntLeft(), 0, 1) : 0;
        int minutes = h.huntLeft() / 1200;
        cells(ctx, x + 6, y + 23, w - 12, 4, f, col, h.phase() == 1 && minutes >= 5 && minutes <= 30 ? minutes : 10);
        return y + hgt;
    }

    // ------------------------------------------------------------------ left column

    static List<Count> counts(Net.Hud h) {
        List<Count> rows = new ArrayList<>();
        rows.add(new Count("Живы", String.valueOf(h.alive()), GREEN));
        if (h.escaped() > 0) rows.add(new Count("Сбежали", String.valueOf(h.escaped()), GREEN));
        if (h.dead() > 0) rows.add(new Count("Выбыли", String.valueOf(h.dead()), DIM));
        if (h.police() > 0) rows.add(new Count("Полиция", String.valueOf(h.police()), BLUE));
        return rows;
    }

    static int parse(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }

    static List<Ability> abilities(Net.Hud h) {
        List<Ability> out = new ArrayList<>();
        if (h.chips().isEmpty()) return out;
        for (String line : h.chips().split("\n")) {
            String[] p = line.split("\\|");
            if (p.length < 4) continue;
            out.add(new Ability(p[0], p[1], parse(p[2]), parse(p[3]), p.length > 4 ? parse(p[4]) : 0));
        }
        return out;
    }

    static String stateText(Ability a) {
        return a.state() == 0 ? "готово" : a.state() == 2 ? (a.ticks() > 0 ? "активно " + secs(a.ticks()) : "активно") : secs(a.ticks());
    }

    static int cap(TextRenderer tr, String key) { return Math.max(11, tr.getWidth(key) + 6); }

    static Dossier dossierGeom(TextRenderer tr, String roleName, List<Tag> tags, String weight, List<Ability> abil, int maxW) {
        int pad = 7;
        int inner = tr.getWidth(roleName);
        for (Tag t : tags) inner = Math.max(inner, tr.getWidth(t.text()) + 8);
        if (weight != null) inner = Math.max(inner, tr.getWidth(weight));
        int wide = inner;
        for (Ability a : abil) {
            wide = Math.max(wide, cap(tr, a.key()) + 4 + tr.getWidth(a.label()) + 8 + tr.getWidth(stateText(a)));
            inner = Math.max(inner, cap(tr, a.key()) + 4 + tr.getWidth(a.label()));
        }
        int minW = tr.getWidth("ДОСЬЕ") + 12;
        int w = Math.max(Math.max(wide + 2 * pad, minW), 70);
        if (w > maxW) w = Math.min(maxW, Math.max(Math.max(inner + 2 * pad, minW), 70));
        int in = w - 2 * pad;
        List<List<Tag>> lines = new ArrayList<>();
        List<Tag> cur = new ArrayList<>();
        int used = 0;
        for (Tag t : tags) {
            int cw = tr.getWidth(t.text()) + 8;
            if (!cur.isEmpty() && used + cw > in) { lines.add(cur); cur = new ArrayList<>(); used = 0; }
            cur.add(t);
            used += cw + 3;
        }
        if (!cur.isEmpty()) lines.add(cur);
        int[] rowH = new int[abil.size()];
        int h = 13 + 11 + lines.size() * 12 + (weight != null ? 10 : 0) + 4;
        for (int i = 0; i < rowH.length; i++) {
            Ability a = abil.get(i);
            boolean single = cap(tr, a.key()) + 4 + tr.getWidth(a.label()) + 8 + tr.getWidth(stateText(a)) <= in;
            rowH[i] = single ? 15 : 26;
            h += rowH[i];
        }
        return new Dossier(w, h, lines, rowH);
    }

    static void drawDossier(DrawContext ctx, TextRenderer tr, int x, int y, Dossier d, int role, String roleName, String weight, int weightColor, List<Ability> abil) {
        int pad = 7, w = d.w();
        framed(ctx, tr, x, y, w, d.h(), "ДОСЬЕ", ROLE_HEAD[role]);
        int ry = y + 13;
        ctx.drawTextWithShadow(tr, fit(tr, roleName, w - 14), x + pad, ty(ry, 11), ROLE_COL[role]);
        ry += 11;
        for (List<Tag> line : d.lines()) {
            int tx = x + pad;
            for (Tag t : line) {
                int cw = tr.getWidth(t.text()) + 8;
                ctx.fill(tx, ry, tx + cw, ry + 11, (t.color() & 0x00FFFFFF) | 0x33000000);
                ctx.fill(tx, ry, tx + 1, ry + 11, t.color());
                ctx.drawTextWithShadow(tr, t.text(), tx + 4, ty(ry, 11), t.color());
                tx += cw + 3;
            }
            ry += 12;
        }
        if (weight != null) {
            ctx.drawTextWithShadow(tr, fit(tr, weight, w - 14), x + pad, ty(ry, 10), weightColor);
            ry += 10;
        }
        for (int i = 0; i < abil.size(); i++) {
            Ability a = abil.get(i);
            int cw = cap(tr, a.key());
            ctx.fill(x + pad, ry, x + pad + cw, ry + 11, 0xFF3A383E);
            ctx.fill(x + pad, ry, x + pad + cw, ry + 1, 0xFF6C6A70);
            ctx.fill(x + pad, ry + 10, x + pad + cw, ry + 11, 0xFF151518);
            ctx.drawText(tr, a.key(), x + pad + (cw - tr.getWidth(a.key())) / 2, ty(ry, 11), TEXT, false);
            int col = a.state() == 0 ? GREEN : a.state() == 2 ? AMBER : DIM;
            String st = stateText(a);
            ctx.drawTextWithShadow(tr, fit(tr, a.label(), w - 2 * pad - cw - 4), x + pad + cw + 4, ty(ry, 11), a.state() == 1 ? DIM : TEXT);
            int by;
            if (d.rowH()[i] == 15) {
                ctx.drawTextWithShadow(tr, st, x + w - pad - tr.getWidth(st), ty(ry, 11), col);
                by = ry + 12;
            } else {
                ctx.drawTextWithShadow(tr, st, x + w - pad - tr.getWidth(st), ty(ry + 11, 10), col);
                by = ry + 22;
            }
            ctx.fill(x + pad, by, x + w - pad, by + 2, CELL);
            if (a.state() != 0 && a.total() > 0) {
                float f = MathHelper.clamp(a.ticks() / (float) a.total(), 0, 1);
                ctx.fill(x + pad, by, x + pad + (int) ((w - 2 * pad) * f), by + 2, a.state() == 2 ? AMBER : 0xFF7B8794);
            }
            ry += d.rowH()[i];
        }
    }

    static void leftColumn(DrawContext ctx, TextRenderer tr, Net.Hud h, int role, int sw, int sh, Metrics m, int panelLeft, int panelW, boolean armor, boolean alive) {
        int colMax = m.compact() ? sw / 2 - 70 : 150;
        List<Count> rows = counts(h);
        int cw, ch;
        String line = null;
        if (m.compact()) {
            StringBuilder sb = new StringBuilder();
            for (Count c : rows) sb.append(sb.length() == 0 ? "" : " · ").append(c.label()).append(' ').append(c.value());
            line = fit(tr, sb.toString(), colMax - 12);
            cw = tr.getWidth(line) + 12;
            ch = 14;
        } else {
            cw = Math.max(tr.getWidth("ВЫЖИВШИЕ") + 12, 76);
            for (Count c : rows) cw = Math.max(cw, tr.getWidth(c.label()) + tr.getWidth(c.value()) + 18);
            cw = Math.min(cw, colMax);
            ch = 13 + rows.size() * 11 + 4;
        }

        Dossier d = null;
        String roleName = ROLE[role], weight = null;
        int weightColor = TEXT;
        List<Ability> abil = new ArrayList<>();
        int bw = 0, bh = 0;
        String banner = role == 4 ? "ВЫ ВЫБЫЛИ" : "ВЫ СБЕЖАЛИ";
        if (alive) {
            List<Tag> tags = new ArrayList<>();
            if (HudState.flag(16)) tags.add(new Tag("ОГЛУШЁН", RED));
            if (HudState.flag(32)) tags.add(new Tag("НЕ ДВИГАЕТСЯ", BLUE));
            if (HudState.flag(128)) tags.add(new Tag("В ВЕНТИЛЯЦИИ", TEAL));
            if (h.capacity() > 0 && h.carry() > 0) {
                weight = "ВЕС " + h.carry() + "/" + h.capacity();
                weightColor = h.carry() > h.capacity() ? AMBER : TEXT;
            }
            abil = abilities(h);
            d = dossierGeom(tr, roleName, tags, weight, abil, colMax);
            bw = d.w();
            bh = d.h();
        } else {
            bw = tr.getWidth(banner) * 2 + 20;
            bh = 28;
        }
        int colW = Math.max(cw, bw);
        int total = ch + 4 + bh;
        int bottom = sh - MARGIN;
        if (alive && (armor || MARGIN + colW > panelLeft - 4)) bottom = Math.min(bottom, m.panelY(sh) - 4);
        int top = bottom - total;
        HudState.roleTop = Math.max(0, top);
        int x = MARGIN;
        if (m.compact()) {
            plate(ctx, x, top, cw, ch, 1f, false);
            ctx.drawTextWithShadow(tr, line, x + 6, ty(top, ch), TEXT);
        } else {
            framed(ctx, tr, x, top, cw, ch, "ВЫЖИВШИЕ", RUST);
            int ry = top + 13;
            for (Count c : rows) {
                inset(ctx, x + 3, ry, cw - 6, 10);
                ctx.drawTextWithShadow(tr, fit(tr, c.label(), cw - 18 - tr.getWidth(c.value())), x + 6, ty(ry, 10), TEXT);
                ctx.drawTextWithShadow(tr, c.value(), x + cw - 6 - tr.getWidth(c.value()), ty(ry, 10), c.color());
                ry += 11;
            }
        }
        int by = top + ch + 4;
        if (alive) {
            drawDossier(ctx, tr, x, by, d, role, roleName, weight, weightColor, abil);
        } else {
            plate(ctx, x, by, bw, bh, 1f, true);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(x + 10, by + 7, 0);
            ctx.getMatrices().scale(2, 2, 1);
            ctx.drawText(tr, banner, 0, 0, role == 4 ? RED : GREEN, false);
            ctx.getMatrices().pop();
        }
    }

    // ------------------------------------------------------------------ bottom center

    static String fmt(float v) { return v == Math.floor(v) ? String.valueOf((int) v) : String.format(Locale.ROOT, "%.1f", v); }

    static int ghostHearts(Net.Hud h) {
        float lost = HudState.shownHp - h.hp();
        return lost > 0.5f ? Math.max(1, (int) Math.ceil(lost / 2f)) : 0;
    }

    static int heartsWidth(Net.Hud h) {
        int n = Math.max(1, Math.round(h.maxHp() / 2f));
        return n > 6 ? 76 : (n - 1) * 13 + 11;
    }

    static int leftNeed(TextRenderer tr, Net.Hud h) {
        String val = fmt(h.hp() / 2f) + "/" + fmt(h.maxHp() / 2f);
        int g = ghostHearts(h);
        return 7 + heartsWidth(h) + 3 + tr.getWidth(val) + (g > 0 ? 3 + tr.getWidth("−" + g) : 0) + 7;
    }

    static int panelWidth(TextRenderer tr, Net.Hud h) {
        return HudState.flag(64) ? Math.max(PANEL_MIN, 2 * leftNeed(tr, h)) : PANEL_MIN;
    }

    static void panel(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw, int sh, Metrics m, int W, float dt, long ms) {
        HudState.shownHp += (h.hp() - HudState.shownHp) * (1 - (float) Math.pow(0.8, dt));
        HudState.shownStamina += (h.stamina() - HudState.shownStamina) * (1 - (float) Math.pow(0.75, dt));
        boolean stamina = HudState.flag(64);
        int x = sw / 2 - W / 2, y = m.panelY(sh), ph = m.panelH(), half = W / 2;
        plate(ctx, x, y, W, ph, 1f, true);
        int n = Math.max(1, Math.round(h.maxHp() / 2f));
        String val = fmt(h.hp() / 2f) + "/" + fmt(h.maxHp() / 2f);
        int g = ghostHearts(h);
        String gh = g > 0 ? "−" + g : "";
        int hw = heartsWidth(h);
        int left = hw + 3 + tr.getWidth(val) + (g > 0 ? 3 + tr.getWidth(gh) : 0);
        int hx = stamina ? x + 7 : x + (W - left) / 2;
        int hy = y + (ph - 10) / 2;
        boolean low = h.hp() <= 2;
        int col = low && (ms / 300) % 2 == 0 ? 0xFFFF6B6B : 0xFFE5484D;
        if (n <= 6) {
            for (int i = 0; i < n; i++) {
                float fill = (h.hp() - i * 2) / 2f, ghost = (HudState.shownHp - i * 2) / 2f;
                heart(ctx, hx + i * 13, hy, fill, Math.max(fill, ghost), col);
            }
        } else {
            float f = MathHelper.clamp(h.hp() / (float) Math.max(1, h.maxHp()), 0, 1);
            float gf = MathHelper.clamp(HudState.shownHp / (float) Math.max(1, h.maxHp()), 0, 1);
            ctx.fill(hx, hy + 1, hx + hw, hy + 9, CELL);
            ctx.fill(hx, hy + 1, hx + (int) (hw * gf), hy + 9, 0x80FFFFFF);
            ctx.fill(hx, hy + 1, hx + (int) (hw * f), hy + 9, col);
        }
        int vx = hx + hw + 3;
        ctx.drawTextWithShadow(tr, val, vx, ty(y, ph), TEXT);
        if (g > 0) ctx.drawTextWithShadow(tr, gh, vx + tr.getWidth(val) + 3, ty(y, ph), RED);
        if (!stamina) return;
        ctx.fill(x + half, y + 5, x + half + 1, y + ph - 5, EDGE_IN);
        float f = HudState.shownStamina / Math.max(1, h.maxStamina());
        boolean ex = HudState.flag(1);
        String pct = Math.round(MathHelper.clamp(f, 0, 1) * 100) + "%";
        int sc = ex ? ((ms / 250) % 2 == 0 ? RED : 0xFF7F1D1D) : f < 0.2f ? AMBER : 0xFF7DD3FC;
        int bx = x + half + 8, bw = x + W - 7 - tr.getWidth(pct) - 4 - bx, by = y + (ph - 8) / 2;
        cells(ctx, bx, by, bw, 8, f, sc, 10);
        int tx = bx + 2 * bw / 10 - 1;
        ctx.fill(tx, by - 2, tx + 1, by + 10, AMBER);
        ctx.drawTextWithShadow(tr, pct, x + W - 7 - tr.getWidth(pct), ty(y, ph), ex ? RED : TEXT);
    }

    /** Armor (left of the panel) and air bubbles (right of it): the vanilla bars are cancelled during a match. */
    static void extras(DrawContext ctx, TextRenderer tr, ClientPlayerEntity pl, int sw, int sh, Metrics m, int W, int armor) {
        int y = m.panelY(sh) + (m.panelH() - 9) / 2;
        if (armor > 0) {
            int n = Math.min(10, (armor + 1) / 2);
            int x = sw / 2 - W / 2 - 4 - n * 8;
            for (int i = 0; i < n; i++) icon(ctx, Icons.SHIELD, x + i * 8, y, i * 2 + 1 < armor ? 0xFFB9BCC6 : 0xFF565A63);
        }
        int air = pl.getAir(), max = pl.getMaxAir();
        if (air < max) {
            int n = Math.max(0, Math.min(10, (int) Math.ceil(air * 10.0 / max)));
            int x = sw / 2 + W / 2 + 4;
            for (int i = 0; i < 10; i++) {
                int col = i < n ? 0xFF7DD3FC : 0xFF2A2A30;
                ctx.fill(x + i * 8 + 1, y, x + i * 8 + 6, y + 1, col);
                ctx.fill(x + i * 8, y + 1, x + i * 8 + 7, y + 7, col);
                ctx.fill(x + i * 8 + 1, y + 7, x + i * 8 + 6, y + 8, col);
            }
        }
    }

    // ------------------------------------------------------------------ center

    static String[] holdIcon(String label) {
        String l = label.toLowerCase(Locale.ROOT);
        if (l.contains("двер") || l.contains("открыв")) return Icons.DOOR;
        if (l.contains("вентил")) return Icons.VENT;
        if (l.contains("обыск") || l.contains("тел")) return Icons.PACK;
        return Icons.BOLT;
    }

    static void center(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw, int sh, Metrics m) {
        if (h.holdProgress() > 0) {
            int R = m.radius(), cy = m.dialTop(sh) + R + 1;
            float p = MathHelper.clamp(h.holdProgress() / 100f, 0, 1);
            dial(ctx, tr, sw / 2, cy, R, 3, p, GREEN, holdIcon(h.holdLabel()), m.compact() ? null : h.holdProgress() + "%");
            String label = h.holdLabel();
            int w = tr.getWidth(label) + 14, y = m.plateY(sh);
            plate(ctx, sw / 2 - w / 2, y, w, m.plateH(), 1f, false);
            ctx.drawTextWithShadow(tr, label, sw / 2 - w / 2 + 7, ty(y, m.plateH()), TEXT);
            HudState.centerTop = m.dialTop(sh);
            HudState.centerBottom = y + m.plateH();
            HudState.centerHalf = Math.max(R + 1, w / 2);
            return;
        }
        String hint = HudState.flag(512) ? "Выход закрыт" : HudState.flag(128) ? "ПКМ по решётке — выйти" : null;
        if (hint != null) hintPlate(ctx, tr, sw, sh, hint, sh / 2 + 14, m.plateH());
    }

    /** Name of the lying item under the crosshair. */
    static void itemName(DrawContext ctx, TextRenderer tr, MinecraftClient mc, int sw, int sh, Metrics m) {
        if (mc.world == null || !(mc.crosshairTarget instanceof net.minecraft.util.hit.EntityHitResult hit)
                || !(hit.getEntity() instanceof net.minecraft.entity.decoration.InteractionEntity target)) return;
        for (var display : mc.world.getEntitiesByClass(net.minecraft.entity.decoration.DisplayEntity.ItemDisplayEntity.class,
                target.getBoundingBox().expand(0.1, 0.5, 0.1),
                d -> Math.abs(d.getX() - target.getX()) < 0.05 && Math.abs(d.getZ() - target.getZ()) < 0.05)) {
            var stack = display.getStackReference(0).get();
            if (com.maniac.mod.game.Items.mid(stack).isEmpty()) continue;
            int percent = com.maniac.mod.game.Items.percent(stack);
            String name = stack.getName().getString() + (percent >= 0 ? " · " + percent + "%" : "");
            hintPlate(ctx, tr, sw, sh, name, sh / 2 + 14, m.plateH());
            return;
        }
    }

    static void hintPlate(DrawContext ctx, TextRenderer tr, int sw, int sh, String text, int y, int ph) {
        int w = tr.getWidth(text) + 14, x = sw / 2 - w / 2;
        plate(ctx, x, y, w, ph, 1f, false);
        ctx.drawTextWithShadow(tr, text, x + 7, ty(y, ph), TEXT);
        HudState.centerTop = y;
        HudState.centerBottom = y + ph;
        HudState.centerHalf = w / 2;
    }

    // ------------------------------------------------------------------ coins and lobby

    static void coins(DrawContext ctx, TextRenderer tr, int sw, int sh, Metrics m, MinecraftClient mc) {
        if (HudState.coins < 0 || (mc.currentScreen != null && !(mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen))) return;
        long ms = System.currentTimeMillis();
        HudState.shownCoins += (HudState.coins - HudState.shownCoins) * 0.12f;
        if (Math.abs(HudState.shownCoins - HudState.coins) < 0.5f) HudState.shownCoins = HudState.coins;
        String s = String.valueOf(Math.round(HudState.shownCoins));
        int w = tr.getWidth(s) + 12, h = 14, x = sw - 8 - w, y = sh - m.bm() - h;
        plate(ctx, x, y, w, h, 1f, false);
        ctx.drawTextWithShadow(tr, s, x + 6, ty(y, h), AMBER);
        long age = ms - HudState.coinDeltaAt;
        if (HudState.coinDelta != 0 && age < 2000) {
            int a = (int) (255 * (1 - age / 2000f));
            if (a > 8) {
                String d = (HudState.coinDelta > 0 ? "+" : "") + HudState.coinDelta;
                int c = HudState.coinDelta > 0 ? 0x4ADE80 : 0xEF4444;
                ctx.drawTextWithShadow(tr, d, x - 3 - tr.getWidth(d), ty(y, h) - (int) (age / 250), (a << 24) | c);
            }
        }
    }

    static void drawLobby(DrawContext ctx, MinecraftClient mc, int sw, int sh) {
        TextRenderer tr = mc.textRenderer;
        Metrics m = Metrics.of(sh);
        Net.LobbyInfo li = HudState.lobby;
        String map = LOCATIONS.getOrDefault(li.location(), li.location());
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"Карта", map});
        rows.add(new String[]{"Игроки", li.players() + "/" + li.capacity()});
        if (li.countdown() >= 0) rows.add(new String[]{"Старт через", time(li.countdown())});
        String start = "Начало: у START";
        String[][] hints = {
                {ManiacClient.settings.getBoundKeyLocalizedText().getString(), net.minecraft.text.Text.translatable("key.maniac.settings").getString()},
                {ManiacClient.crawl.getBoundKeyLocalizedText().getString(), net.minecraft.text.Text.translatable("key.maniac.crawl").getString()}};
        int w = tr.getWidth("ЛОББИ") + 12;
        for (String[] r : rows) w = Math.max(w, tr.getWidth(r[0]) + tr.getWidth(r[1]) + 24);
        w = Math.max(w, tr.getWidth(start) + 12);
        for (String[] hn : hints) w = Math.max(w, cap(tr, hn[0]) + 4 + tr.getWidth(hn[1]) + 14);
        int h = 13 + rows.size() * 11 + 11 + 4 + hints.length * 13 + 4;
        int x = MARGIN, y = sh - MARGIN - h;
        if (x + w + 4 > sw / 2 - PANEL_MIN / 2) y = m.panelY(sh) - 4 - h;
        HudState.roleTop = y;
        framed(ctx, tr, x, y, w, h, "ЛОББИ", 0xFF2E9E57);
        int ry = y + 13;
        for (String[] r : rows) {
            inset(ctx, x + 3, ry, w - 6, 10);
            ctx.drawTextWithShadow(tr, r[0], x + 6, ty(ry, 10), DIM);
            ctx.drawTextWithShadow(tr, r[1], x + w - 6 - tr.getWidth(r[1]), ty(ry, 10), r[0].startsWith("Старт") ? AMBER : TEXT);
            ry += 11;
        }
        ctx.drawTextWithShadow(tr, start, x + 6, ty(ry, 10), DIM);
        ry += 11 + 4;
        for (String[] hn : hints) {
            int cw = cap(tr, hn[0]);
            ctx.fill(x + 7, ry, x + 7 + cw, ry + 11, 0xFF3A383E);
            ctx.fill(x + 7, ry, x + 7 + cw, ry + 1, 0xFF6C6A70);
            ctx.fill(x + 7, ry + 10, x + 7 + cw, ry + 11, 0xFF151518);
            ctx.drawText(tr, hn[0], x + 7 + (cw - tr.getWidth(hn[0])) / 2, ty(ry, 11), TEXT, false);
            ctx.drawTextWithShadow(tr, hn[1], x + 7 + cw + 4, ty(ry, 11), TEXT);
            ry += 13;
        }
        HotbarRenderer.draw(ctx, tr, mc, sw, sh, PANEL_MIN, m.bm());
        // The lobby has no server match statistics yet. Use the local player's health here.
        int px = sw / 2 - PANEL_MIN / 2, py = m.panelY(sh);
        plate(ctx, px, py, PANEL_MIN, m.panelH(), 1f, true);
        float hp = mc.player.getHealth(), maxHp = Math.max(1f, mc.player.getMaxHealth());
        icon(ctx, Icons.HEART, px + 8, py + (m.panelH() - 9) / 2, RED);
        String hpText = fmt(hp / 2) + "/" + fmt(maxHp / 2);
        ctx.drawTextWithShadow(tr, hpText, px + 21, ty(py, m.panelH()), TEXT);
        int barX = px + 25 + tr.getWidth(hpText);
        cells(ctx, barX, py + (m.panelH() - 6) / 2, px + PANEL_MIN - 8 - barX, 6, hp / maxHp, RED, Math.round(maxHp / 2));
        coins(ctx, tr, sw, sh, m, mc);
    }

    // ------------------------------------------------------------------ camera

    /** Camera view: corner marks, "REC" label, session time and the key hint on plates; the countdown goes amber under 10 s. */
    static void camera(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw, int sh, long ms) {
        for (int y = 0; y < sh; y += 3) ctx.fill(0, y, sw, y + 1, 0x18000000);
        vignette(ctx, sw, sh, 150, 0x000000);
        int c = 0xFFECEEF2, m = 14, L = 18;
        ctx.fill(m, m, m + L, m + 1, c); ctx.fill(m, m, m + 1, m + L, c);
        ctx.fill(sw - m - L, m, sw - m, m + 1, c); ctx.fill(sw - m - 1, m, sw - m, m + L, c);
        ctx.fill(m, sh - m - 1, m + L, sh - m, c); ctx.fill(m, sh - m - L, m + 1, sh - m, c);
        ctx.fill(sw - m - L, sh - m - 1, sw - m, sh - m, c); ctx.fill(sw - m - 1, sh - m - L, sw - m, sh - m, c);

        int s = h.camTime() / 20;
        String t = time(h.camTime());
        String cam = "REC  CAM " + String.format("%02d", h.camIndex() + 1) + (h.camCount() > 0 ? "/" + String.format("%02d", h.camCount()) : "");
        int tw = tr.getWidth(t) + 14;
        int cw = Math.min(tr.getWidth(cam) + 24, sw - 2 * (m + 8) - tw - 6);
        int x = m + 8, y = m + 8;
        plate(ctx, x, y, cw, 16, 1f, false);
        if ((ms / 600) % 2 == 0) ctx.fill(x + 6, y + 6, x + 11, y + 11, 0xFFEF4444);
        ctx.drawTextWithShadow(tr, fit(tr, cam, cw - 23), x + 17, ty(y, 16), TEXT);
        int x2 = sw - m - 8 - tw;
        plate(ctx, x2, y, tw, 16, 1f, false);
        ctx.drawTextWithShadow(tr, t, x2 + 7, ty(y, 16), s < 10 ? AMBER : TEXT);
        String hint = fit(tr, "[ и ] - переключить камеру  ·  Shift - выйти", sw - 2 * (m + L + 4) - 14);
        int hw = tr.getWidth(hint) + 14, hx = sw / 2 - hw / 2, hy = sh - m - 8 - 16;
        plate(ctx, hx, hy, hw, 16, 1f, false);
        ctx.drawTextWithShadow(tr, hint, hx + 7, ty(hy, 16), TEXT);
        if (HudState.flag(8)) {
            java.util.Random r = new java.util.Random(ms / 50);
            for (int i = 0; i < 260; i++) {
                int px = r.nextInt(sw), py = r.nextInt(sh), w = 2 + r.nextInt(30);
                ctx.fill(px, py, px + w, py + 1, (r.nextInt(120) << 24) | (r.nextBoolean() ? 0xFFFFFF : 0x000000));
            }
            ctx.drawCenteredTextWithShadow(tr, "ПОМЕХИ", sw / 2, sh / 2 - 30, RED);
        }
    }

    static void vignette(DrawContext ctx, int sw, int sh, int alpha, int rgb) {
        int steps = 12, t = Math.max(1, Math.max(sw, sh) / 60);
        for (int i = 0; i < steps; i++) {
            int col = ((alpha * (steps - i) / steps / 3) << 24) | rgb;
            int d = i * t;
            ctx.fill(0, d, sw, d + t, col); ctx.fill(0, sh - d - t, sw, sh - d, col);
            ctx.fill(d, 0, d + t, sh, col); ctx.fill(sw - d - t, 0, sw - d, sh, col);
        }
    }
}
