package com.maniac.mod.client;

import com.maniac.mod.client.UiKit.Rect;
import com.maniac.mod.game.Crawl;
import com.maniac.mod.net.Net;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

import static com.maniac.mod.client.UiKit.*;

/**
 * Match HUD on metal plates. The screen is split into zones so that nothing can overlap:
 * top-center timer, top-left team and personal cards (their width is limited by the timer),
 * bottom-center health and stamina panel above the hotbar, center prompts stacked with one cursor,
 * top-right coins with the toast stack below them (and below the timer when they would meet).
 */
public final class HudRenderer {
    static final String[] ROLE = {"", "ВЫЖИВШИЙ", "МАНЬЯК", "ПОЛИЦИЯ", "МЁРТВ", "СБЕЖАЛ"};
    static final int[] ROLE_COL = {0xFFFFFFFF, GREEN, RED, BLUE, 0xFF9CA3AF, GREEN};
    static final int[] ROLE_HEAD = {0xFF5A5860, 0xFF2E9E57, RUST, 0xFF2F66C0, 0xFF55545A, 0xFF2E9E57};
    static final String[][] ROLE_ICON = {Icons.MAN, Icons.MAN, Icons.SKULL, Icons.SHIELD, Icons.SKULL_S, Icons.DOOR};
    static final String[] PHASE = {"", "МАТЧ", "ОХОТА", "ПОЛИЦИЯ", "ФИНАЛ"};
    static final int[] PHASE_HEAD = {0xFF5A5860, 0xFF5A5860, RUST, 0xFF2F66C0, 0xFFB8801E};
    static final String[][] PHASE_ICON = {null, Icons.CLOCK, Icons.SKULL, Icons.SHIELD, Icons.STAR};
    static final int MARGIN = 8;
    static final int TOAST_WIDTH = 200;
    static final int PANEL_W = 220;

    /** Bottom edge of the left column in the current frame; the center prompts may use the full width below it. */
    static int leftBottom;

    record Count(String label, String value, int color, String[] icon) {}

    record Tag(String text, int color, String[] icon) {}

    public static void render(DrawContext ctx, RenderTickCounter tc) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Net.Hud h = HudState.hud;
        HudState.toastTop = MARGIN;
        HudState.bannerTop = 0;
        HudState.leftRight = MARGIN;
        leftBottom = 0;
        boolean hidden = mc.options.hudHidden;
        if (h != null && HudState.inMatch() && !hidden) draw(ctx, mc, h);
        if (HudState.coins >= 0 && !hidden && !HudState.flag(4) && mc.currentScreen == null) coins(ctx, mc.textRenderer);
        Toasts.render(ctx);
    }

    static void draw(DrawContext ctx, MinecraftClient mc, Net.Hud h) {
        TextRenderer tr = mc.textRenderer;
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        long ms = System.currentTimeMillis();
        int role = h.role();

        if (HudState.flag(2) && role != 2) ctx.fill(0, 0, sw, sh, 0x8C000000);
        if (h.heartbeat() > 0 && role == 1) {
            double period = h.heartbeat() == 3 ? 160.0 : h.heartbeat() == 2 ? 220.0 : 300.0;
            float beat = (float) Math.pow(Math.max(0, Math.sin(ms / period)), 6);
            int a = (int) ((0.15f + 0.2f * h.heartbeat()) * (0.5f + 0.5f * beat) * 255);
            vignette(ctx, sw, sh, Math.min(255, a), 0x9B0A0A);
        }
        if (HudState.flag(16)) vignette(ctx, sw, sh, 200, 0x101010);
        if (HudState.flag(4)) {
            camera(ctx, tr, h, sw, sh, ms);
            return;
        }

        boolean compact = sh < 230;
        Rect timer = timerCard(ctx, tr, h, sw);
        if (timer != null) HudState.bannerTop = timer.bottom() + MARGIN;

        int leftMax = timer == null ? 170 : MathHelper.clamp(timer.x() - 6 - MARGIN, 84, 170);
        int y = matchCard(ctx, tr, h, MARGIN, MARGIN, leftMax, compact) + 6;
        // the left column must stay above the item name tooltip (and the panel) when it reaches their screen columns
        int plannedRight = MARGIN + Math.min(leftMax, 168);
        int limit = plannedRight > sw / 2 - PANEL_W / 2 - 8 ? sh - 62 : sh - MARGIN;
        leftBottom = personalCard(ctx, tr, h, MARGIN, y, leftMax, compact, mc, limit);

        if (role >= 1 && role <= 3) bars(ctx, tr, h, sw, sh, ms);
        center(ctx, tr, h, sw, sh);

        // the toast stack starts below the timer whenever both would share the same screen columns
        if (timer != null && timer.right() + 6 > sw - MARGIN - TOAST_WIDTH) HudState.toastTop = Math.max(HudState.toastTop, timer.bottom() + 6);
    }

    // ------------------------------------------------------------------ top center

    static Rect timerCard(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw) {
        boolean hasTime = h.timeLeft() >= 0;
        int phase = Math.min(4, Math.max(0, h.phase()));
        if (!hasTime && h.phase() < 2) return null;
        int secs = Math.max(0, h.timeLeft()) / 20;
        int col = phase == 2 ? RED : phase == 3 ? BLUE : secs < 60 && hasTime ? AMBER : TEXT;
        String title = PHASE[phase].isEmpty() ? "ФАЗА" : "ФАЗА · " + PHASE[phase];
        String t = time(h.timeLeft());
        boolean huntBar = phase == 2 && h.huntLeft() > 0 && hasTime;
        String[] ic = PHASE_ICON[phase];
        int iconW = ic == null ? 0 : Icons.w(ic) + 4;
        int timeW = hasTime ? tr.getWidth(t) * 2 : 0;
        int bodyW = timeW + iconW;
        int w = Math.max(Math.max(bodyW + 24, tr.getWidth(title) + 14), 80);
        int hgt = 13 + (hasTime ? 18 : 12) + (huntBar ? 7 : 0) + 4;
        int x = sw / 2 - w / 2, y = 6;
        framed(ctx, tr, x, y, w, hgt, title, PHASE_HEAD[phase]);
        int cy = y + 13;
        int x0 = hasTime ? x + (w - bodyW) / 2 : x + (w - (ic == null ? 0 : Icons.w(ic))) / 2;
        if (ic != null) icon(ctx, ic, x0, cy + ((hasTime ? 16 : 10) - Icons.h(ic)) / 2, col);
        if (hasTime) {
            ctx.getMatrices().push();
            ctx.getMatrices().translate(x0 + iconW + timeW / 2f, cy, 0);
            ctx.getMatrices().scale(2, 2, 1);
            ctx.drawCenteredTextWithShadow(tr, t, 0, 0, col);
            ctx.getMatrices().pop();
        }
        if (huntBar) segBar(ctx, x + 5, cy + 18, w - 10, 4, MathHelper.clamp(h.timeLeft() / (float) h.huntLeft(), 0, 1), RED);
        return new Rect(x, y, w, hgt);
    }

    // ------------------------------------------------------------------ left column

    /** Survivor counters. Returns the bottom edge of the card. */
    static int matchCard(DrawContext ctx, TextRenderer tr, Net.Hud h, int x, int y, int maxW, boolean compact) {
        List<Count> rows = new ArrayList<>();
        rows.add(new Count("Живы", String.valueOf(h.alive()), GREEN, Icons.MAN));
        if (h.escaped() > 0) rows.add(new Count("Сбежали", String.valueOf(h.escaped()), GREEN, Icons.DOOR));
        if (h.dead() > 0) rows.add(new Count("Выбыли", String.valueOf(h.dead()), DIM, Icons.SKULL_S));
        if (h.police() > 0) rows.add(new Count("Полиция", String.valueOf(h.police()), BLUE, Icons.SHIELD));
        if (compact) {
            StringBuilder sb = new StringBuilder();
            for (Count r : rows) sb.append(sb.length() == 0 ? "" : " · ").append(r.label()).append(' ').append(r.value());
            int w = Math.min(maxW, tr.getWidth(sb.toString()) + 14);
            plate(ctx, x, y, w, 16, 1f, false);
            textFit(ctx, tr, sb.toString(), x + 7, y + 4, w - 14, TEXT);
            HudState.leftRight = Math.max(HudState.leftRight, x + w);
            return y + 16;
        }
        int w = tr.getWidth("ВЫЖИВШИЕ") + 14;
        for (Count r : rows) w = Math.max(w, 17 + tr.getWidth(r.label()) + 8 + tr.getWidth(r.value()) + 6);
        w = MathHelper.clamp(w, 84, maxW);
        int total = h.alive() + h.escaped() + h.dead() + h.police();
        boolean tokens = total > 0 && total * 9 - 2 <= w - 12;
        int hgt = 13 + rows.size() * 11 + (tokens ? 11 : 0) + 5;
        framed(ctx, tr, x, y, w, hgt, "ВЫЖИВШИЕ", RUST);
        HudState.leftRight = Math.max(HudState.leftRight, x + w);
        int ry = y + 13;
        for (Count r : rows) {
            inset(ctx, x + 3, ry, w - 6, 10);
            icon(ctx, r.icon(), x + 6, ry + (10 - Icons.h(r.icon())) / 2, r.color());
            textFit(ctx, tr, r.label(), x + 17, ry + 1, w - 17 - 6 - tr.getWidth(r.value()) - 6, TEXT);
            textRight(ctx, tr, r.value(), x + w - 6, ry + 1, r.color());
            ry += 11;
        }
        if (tokens) {
            int tx = x + 6;
            tx = tokens(ctx, tx, ry + 1, h.alive(), Icons.MAN, GREEN);
            tx = tokens(ctx, tx, ry + 1, h.escaped(), Icons.DOOR, GREEN);
            tx = tokens(ctx, tx, ry + 1, h.dead(), Icons.SKULL_S, DIM);
            tokens(ctx, tx, ry + 1, h.police(), Icons.SHIELD, BLUE);
        }
        return y + hgt;
    }

    static int tokens(DrawContext ctx, int x, int y, int n, String[] ic, int color) {
        for (int i = 0; i < n; i++) icon(ctx, ic, x + i * 9, y, color);
        return x + n * 9;
    }

    /** Role, status tags, carried weight and abilities. Heights are measured first, so the panel always fits. */
    static int personalCard(DrawContext ctx, TextRenderer tr, Net.Hud h, int x, int y, int maxW, boolean compact, MinecraftClient mc, int limitBottom) {
        int role = Math.min(5, Math.max(0, h.role()));
        int w = Math.min(maxW, 168);
        int inner = w - 14;
        List<Integer> heights = new ArrayList<>();
        List<IntConsumer> draws = new ArrayList<>();
        List<Integer> prio = new ArrayList<>();

        heights.add(compact ? 12 : 19);
        prio.add(0);
        draws.add(ry -> roleBlock(ctx, tr, role, x, ry, w, compact));

        List<Tag> tags = new ArrayList<>();
        if (HudState.flag(16)) tags.add(new Tag("ОГЛУШЁН", RED, Icons.STAR));
        if (HudState.flag(32)) tags.add(new Tag("НЕ ДВИГАЕТСЯ", BLUE, Icons.SNOW));
        boolean inVent = HudState.flag(128);
        if (inVent) tags.add(new Tag("В ВЕНТИЛЯЦИИ", TEAL, Icons.VENT));
        if (!inVent && mc.player != null && Crawl.CLIENT.contains(mc.player.getUuid())) tags.add(new Tag("ПОЛЗЁТ", DIM, Icons.BOOT));
        if (HudState.flag(1)) tags.add(new Tag("УСТАЛ", AMBER, Icons.BOLT));
        if (h.capacity() > 0 && h.carry() > h.capacity()) tags.add(new Tag("ПЕРЕГРУЗ", AMBER, Icons.PACK));
        if (HudState.flag(2) && role != 2) tags.add(new Tag("ТЕМНО", DIM, Icons.BULB));
        if (!tags.isEmpty()) {
            List<List<Tag>> lines = new ArrayList<>();
            List<Tag> cur = new ArrayList<>();
            int used = 0;
            for (Tag tg : tags) {
                int tw = tagWidth(tr, tg);
                if (!cur.isEmpty() && used + tw > inner) { lines.add(cur); cur = new ArrayList<>(); used = 0; }
                cur.add(tg);
                used += tw + 3;
            }
            lines.add(cur);
            heights.add(lines.size() * 13 + 1);
            prio.add(5);
            draws.add(ry -> {
                int ly = ry;
                for (List<Tag> line : lines) {
                    int tx = x + 7;
                    for (Tag tg : line) {
                        int full = tagWidth(tr, tg);
                        int tw = Math.min(inner, full);
                        int col = tg.color();
                        ctx.fill(tx, ly, tx + tw, ly + 11, (col & 0x00FFFFFF) | 0x33000000);
                        ctx.fill(tx, ly, tx + 1, ly + 11, col);
                        int textX = tx + 4;
                        if (tw >= full) {
                            icon(ctx, tg.icon(), tx + 4, ly + (11 - Icons.h(tg.icon())) / 2, col);
                            textX += Icons.w(tg.icon()) + 3;
                        }
                        ctx.drawText(tr, fit(tr, tg.text(), tx + tw - 2 - textX), textX, ly + 2, col, false);
                        tx += tw + 3;
                    }
                    ly += 13;
                }
            });
        }

        if (h.capacity() > 0 && h.carry() > 0) {
            heights.add(17);
            prio.add(6);
            draws.add(ry -> weightRow(ctx, tr, h, x, ry, w, inner));
        }

        if (!h.chips().isEmpty()) {
            for (String line : h.chips().split("\n")) {
                String[] p = line.split("\\|");
                if (p.length < 4) continue;
                heights.add(13);
                prio.add(1 + heights.size());
                draws.add(ry -> ability(ctx, tr, p, x + 7, ry, inner));
            }
        }

        // too tall for the free space: drop the least important rows first (weight, tags, then the last abilities)
        while (heights.size() > 1 && y + 18 + sum(heights) > limitBottom) {
            int worst = 1;
            for (int i = 1; i < prio.size(); i++) if (prio.get(i) > prio.get(worst)) worst = i;
            heights.remove(worst);
            prio.remove(worst);
            draws.remove(worst);
        }
        int total = 18 + sum(heights);
        framed(ctx, tr, x, y, w, total, "ДОСЬЕ", ROLE_HEAD[role]);
        HudState.leftRight = Math.max(HudState.leftRight, x + w);
        int ry = y + 13;
        for (int i = 0; i < draws.size(); i++) {
            draws.get(i).accept(ry);
            ry += heights.get(i);
        }
        return y + total;
    }

    static int sum(List<Integer> l) {
        int t = 0;
        for (int v : l) t += v;
        return t;
    }

    static int tagWidth(TextRenderer tr, Tag tg) {
        return tr.getWidth(tg.text()) + 8 + Icons.w(tg.icon()) + 3;
    }

    static void roleBlock(DrawContext ctx, TextRenderer tr, int role, int x, int y, int w, boolean compact) {
        String[] ic = ROLE_ICON[role];
        int col = ROLE_COL[role];
        if (compact) {
            icon(ctx, ic, x + 7, y + 1, col);
            textFit(ctx, tr, ROLE[role], x + 11 + Icons.w(ic), y + 2, w - 18 - Icons.w(ic), col);
            return;
        }
        ctx.fill(x + 5, y, x + 21, y + 16, 0xFF141417);
        frame(ctx, x + 5, y, 16, 16, mul(col, 0.7f));
        icon(ctx, ic, x + 5 + (16 - Icons.w(ic)) / 2, y + (16 - Icons.h(ic)) / 2, col);
        textFit(ctx, tr, ROLE[role], x + 26, y + 1, w - 33, col);
        textFit(ctx, tr, "роль в раунде", x + 26, y + 10, w - 33, DIM);
    }

    static void weightRow(DrawContext ctx, TextRenderer tr, Net.Hud h, int x, int y, int w, int inner) {
        boolean over = h.carry() > h.capacity();
        String v = h.carry() + "/" + h.capacity();
        icon(ctx, Icons.PACK, x + 7, y, over ? AMBER : TEXT);
        textFit(ctx, tr, "Вес", x + 19, y + 1, inner - 12 - tr.getWidth(v) - 6, DIM);
        textRight(ctx, tr, v, x + w - 7, y + 1, over ? AMBER : TEXT);
        int max = Math.max(h.carry(), h.capacity());
        segBar(ctx, x + 7, y + 11, inner, 3, h.carry() / (float) max, over ? AMBER : TEAL);
        if (over) {
            int mx = x + 7 + inner * h.capacity() / max;
            ctx.fill(mx, y + 9, mx + 1, y + 16, RED);
        }
    }

    static String[] abilityIcon(String label) {
        String l = label.toLowerCase(Locale.ROOT);
        if (l.contains("подсвет")) return Icons.BULB;
        if (l.contains("рубильник")) return Icons.LEVER;
        if (l.contains("вентил")) return Icons.VENT;
        if (l.contains("заморозк")) return Icons.SNOW;
        if (l.contains("костёр") || l.contains("костер")) return Icons.FIRE;
        return Icons.STAR;
    }

    /** One ability row: [key] [icon] name ........ state. */
    static void ability(DrawContext ctx, TextRenderer tr, String[] p, int x, int y, int inner) {
        String label = p[0], key = p[1];
        int state = parse(p[2]), ticks = parse(p[3]);
        String value = state == 0 ? "готово" : state == 2 ? (ticks > 0 ? "активно " + secs(ticks) : "активно") : secs(ticks);
        int col = state == 0 ? GREEN : state == 2 ? AMBER : DIM;
        int kw = Math.max(11, tr.getWidth(key) + 6);
        ctx.fill(x, y, x + kw, y + 11, 0xFF3A383E);
        ctx.fill(x, y, x + kw, y + 1, 0xFF6C6A70);
        ctx.fill(x, y + 10, x + kw, y + 11, 0xFF151518);
        ctx.drawText(tr, key, x + (kw - tr.getWidth(key)) / 2, y + 2, TEXT, false);
        int vw = tr.getWidth(value);
        int lx = x + kw + 3;
        if (inner - kw - 3 - 16 - vw - 6 >= 24) {
            String[] ic = abilityIcon(label);
            ctx.fill(lx, y, lx + 13, y + 11, 0xFF141417);
            icon(ctx, ic, lx + (13 - Icons.w(ic)) / 2, y + (11 - Icons.h(ic)) / 2, state == 1 ? 0xFF6B7280 : state == 2 ? AMBER : 0xFFD8DAE0);
            lx += 16;
        }
        textFit(ctx, tr, label, lx, y + 2, x + inner - vw - 6 - lx, state == 1 ? DIM : TEXT);
        textRight(ctx, tr, value, x + inner, y + 2, col);
    }

    static int parse(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }

    // ------------------------------------------------------------------ bottom center

    /** Health (hearts) on the left and stamina on the right of one plate that sits right above the hotbar. */
    static void bars(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw, int sh, long ms) {
        boolean stamina = HudState.flag(64);
        int full = Math.min(PANEL_W, sw - 8);
        int half = full / 2;
        int pw = stamina ? full : Math.min(full, 120);
        int px = sw / 2 - full / 2, py = sh - 49;
        plate(ctx, px, py, pw, 25, 1f, true);
        health(ctx, tr, h, px + 8, py, (stamina ? half : pw) - 14, ms);
        if (!stamina) return;
        ctx.fill(px + half, py + 5, px + half + 1, py + 20, EDGE_IN);
        stamina(ctx, tr, h, px + half + 6, py, half - 14, ms);
    }

    static void health(DrawContext ctx, TextRenderer tr, Net.Hud h, int x, int py, int cw, long ms) {
        HudState.shownHp = MathHelper.lerp(0.2f, HudState.shownHp, h.hp());
        String val = fmt(h.hp() / 2f) + "/" + fmt(h.maxHp() / 2f);
        int valW = tr.getWidth(val);
        boolean low = h.hp() <= 2;
        int col = low && (ms / 300) % 2 == 0 ? 0xFFFF6B6B : 0xFFE5484D;
        int labelW = Math.max(0, Math.min(tr.getWidth("ЗДОРОВЬЕ"), cw - valW - 6));
        textFit(ctx, tr, "ЗДОРОВЬЕ", x, py + 3, cw - valW - 6, DIM);
        textRight(ctx, tr, val, x + cw, py + 3, TEXT);
        int ex0 = x + labelW + 4, ex1 = x + cw - valW - 4;
        if (ex1 - ex0 >= 14) ecg(ctx, ex0, py + 7, ex1 - ex0, col, ms, low);
        int n = Math.max(1, Math.round(h.maxHp() / 2f));
        int pitch = n == 1 ? 0 : Math.min(15, (cw - 11) / (n - 1));
        if (n == 1 || pitch >= 12) {
            for (int i = 0; i < n; i++) {
                float fill = (h.hp() - i * 2) / 2f;
                float ghost = (HudState.shownHp - i * 2) / 2f;
                heart(ctx, x + i * pitch, py + 12, fill, ghost, col);
            }
            return;
        }
        int gap = n > 8 ? 1 : 2;
        int pw = MathHelper.clamp((cw - (n - 1) * gap) / n, 1, 12);
        for (int i = 0; i < n; i++) {
            int bx = x + i * (pw + gap);
            float fill = MathHelper.clamp((HudState.shownHp - i * 2) / 2f, 0, 1);
            ctx.fill(bx, py + 13, bx + pw, py + 21, CELL);
            if (fill > 0) ctx.fill(bx, py + 13, bx + (int) Math.ceil(pw * fill), py + 21, col);
            ctx.fill(bx, py + 13, bx + pw, py + 14, 0x30FFFFFF);
        }
    }

    static void ecg(DrawContext ctx, int x, int y, int w, int color, long ms, boolean fast) {
        int c = (color & 0xFFFFFF) | 0xB0000000;
        int spike = w * 3 / 5;
        long shift = ms / (fast ? 25 : 55);
        for (int i = 0; i < w; i++) {
            int d = (int) ((i + shift) % w) - spike;
            int dy = d == 0 ? -3 : d == 1 ? 3 : d == 2 ? -1 : 0;
            ctx.fill(x + i, y + Math.min(0, dy), x + i + 1, y + Math.max(0, dy) + 1, c);
        }
    }

    static void stamina(DrawContext ctx, TextRenderer tr, Net.Hud h, int x, int py, int cw, long ms) {
        HudState.shownStamina = MathHelper.lerp(0.25f, HudState.shownStamina, h.stamina());
        float f = HudState.shownStamina / Math.max(1, h.maxStamina());
        boolean ex = HudState.flag(1);
        String pct = Math.round(MathHelper.clamp(f, 0, 1) * 100) + "%";
        textFit(ctx, tr, "ВЫНОСЛИВОСТЬ", x, py + 3, cw - tr.getWidth(pct) - 6, DIM);
        textRight(ctx, tr, pct, x + cw, py + 3, ex ? RED : TEXT);
        int sc = ex ? ((ms / 250) % 2 == 0 ? RED : 0xFF7F1D1D) : f < 0.2f ? AMBER : 0xFF7DD3FC;
        segBar(ctx, x, py + 12, cw, 9, f, sc);
        for (int k = 0; k <= 4; k++) {
            int tx = x + (cw - 1) * k / 4;
            ctx.fill(tx, py + 22, tx + 1, py + 23, 0xFF6A686E);
        }
        int lx = x + cw / 5;
        ctx.fill(lx, py + 11, lx + 1, py + 22, AMBER);
    }

    static String fmt(float v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.format("%.1f", v);
    }

    // ------------------------------------------------------------------ center

    /**
     * Prompts under the crosshair share one cursor inside the free band between the crosshair and the panel. They use the
     * full width when the left cards end above the band, otherwise the span between the cards and their mirror image.
     * An item that does not fit is left out.
     */
    static void center(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw, int sh) {
        int top = sh / 2 + 12, bottom = sh - 62;
        int span = leftBottom + 4 <= top ? sw - 2 * MARGIN : Math.max(80, sw - 2 * (HudState.leftRight + 6));
        int maxW = Math.min(160, span);
        int cy = top;
        boolean tight = bottom - top < 36;
        int holdH = tight ? 14 : 25;
        if (h.holdProgress() > 0 && cy + holdH <= bottom) {
            float p = MathHelper.clamp(h.holdProgress() / 100f, 0, 1);
            if (tight) {
                int bw = MathHelper.clamp(tr.getWidth(h.holdLabel()) + 8, 70, maxW - 8);
                centeredFit(ctx, tr, h.holdLabel(), sw / 2, cy, bw, TEXT);
                segBar(ctx, sw / 2 - bw / 2, cy + 10, bw, 3, p, GREEN);
            } else {
                String pct = h.holdProgress() + "%";
                int pw = Math.min(maxW, Math.max(96, tr.getWidth(h.holdLabel()) + 34));
                int bx = sw / 2 - pw / 2;
                plate(ctx, bx, cy, pw, holdH, 1f, false);
                ctx.fill(bx + 4, cy + 4, bx + 20, cy + 20, 0xFF141417);
                frame(ctx, bx + 4, cy + 4, 16, 16, 0xFF000000);
                icon(ctx, Icons.BOLT, bx + 8, cy + 7, GREEN);
                textFit(ctx, tr, h.holdLabel(), bx + 25, cy + 4, pw - 31, TEXT);
                int pctW = tr.getWidth(pct);
                segBar(ctx, bx + 25, cy + 15, pw - 31 - pctW - 4, 5, p, GREEN);
                textRight(ctx, tr, pct, bx + pw - 6, cy + 13, DIM);
            }
            cy += holdH + 3;
        }
        String status = HudState.flag(16) ? "ОГЛУШЁН" : HudState.flag(32) ? "Вы не можете двигаться" : null;
        if (status != null && cy + 9 <= bottom) {
            centeredFit(ctx, tr, status, sw / 2, cy, maxW, HudState.flag(16) ? RED : 0xFF7DD3FC);
            cy += 11;
        }
        if (HudState.flag(128) && cy + 9 <= bottom) centeredFit(ctx, tr, "ПКМ по решётке — выйти", sw / 2, cy, maxW, DIM);
    }

    // ------------------------------------------------------------------ camera

    static void camera(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw, int sh, long ms) {
        for (int y = 0; y < sh; y += 3) ctx.fill(0, y, sw, y + 1, 0x18000000);
        vignette(ctx, sw, sh, 150, 0x000000);
        int c = 0xFFECEEF2, m = 14, L = 18;
        ctx.fill(m, m, m + L, m + 1, c); ctx.fill(m, m, m + 1, m + L, c);
        ctx.fill(sw - m - L, m, sw - m, m + 1, c); ctx.fill(sw - m - 1, m, sw - m, m + L, c);
        ctx.fill(m, sh - m - 1, m + L, sh - m, c); ctx.fill(m, sh - m - L, m + 1, sh - m, c);
        ctx.fill(sw - m - L, sh - m - 1, sw - m, sh - m, c); ctx.fill(sw - m - 1, sh - m - L, sw - m, sh - m, c);
        if ((ms / 600) % 2 == 0) ctx.fill(m + 8, m + 9, m + 13, m + 14, 0xFFEF4444);

        int s = h.camTime() / 20;
        String t = time(h.camTime());
        int tw = tr.getWidth(t);
        String cam = "REC  CAM " + String.format("%02d", h.camIndex() + 1) + (h.camCount() > 0 ? "/" + String.format("%02d", h.camCount()) : "");
        ctx.drawTextWithShadow(tr, fit(tr, cam, sw - 2 * (m + 18) - tw - 12), m + 18, m + 8, c);
        ctx.drawTextWithShadow(tr, t, sw - m - 8 - tw, m + 8, s < 10 ? AMBER : c);
        centeredFit(ctx, tr, "[ и ] - переключить камеру  ·  Shift - выйти", sw / 2, sh - m - 14, sw - 2 * (m + L + 4), 0xB0ECEEF2);
        if (HudState.flag(8)) {
            java.util.Random r = new java.util.Random(ms / 50);
            for (int i = 0; i < 260; i++) {
                int x = r.nextInt(sw), y = r.nextInt(sh), w = 2 + r.nextInt(30);
                ctx.fill(x, y, x + w, y + 1, (r.nextInt(120) << 24) | (r.nextBoolean() ? 0xFFFFFF : 0x000000));
            }
            ctx.drawCenteredTextWithShadow(tr, "ПОМЕХИ", sw / 2, sh / 2 - 30, RED);
        }
    }

    // ------------------------------------------------------------------ coins

    /** Top-right coin counter with animated count-up; the "+N" popup floats to the left so it never touches the toasts below. */
    static void coins(DrawContext ctx, TextRenderer tr) {
        int sw = ctx.getScaledWindowWidth();
        long ms = System.currentTimeMillis();
        HudState.shownCoins = MathHelper.lerp(0.12f, HudState.shownCoins, HudState.coins);
        if (Math.abs(HudState.shownCoins - HudState.coins) < 0.5f) HudState.shownCoins = HudState.coins;
        String t = String.valueOf(Math.round(HudState.shownCoins));
        long age = ms - HudState.coinDeltaAt;
        boolean pulse = HudState.coinDelta != 0 && age < 600;
        int w = tr.getWidth(t) + 27, x = sw - w - 6, y = 6;
        plate(ctx, x, y, w, 17, 1f, false);
        icon(ctx, Icons.COIN, x + 6, y + 4, 0xFFE8B832);
        ctx.fill(x + 3, y + 14, x + w - 3, y + 15, pulse ? (HudState.coinDelta > 0 ? GREEN : RED) : AMBER);
        ctx.drawTextWithShadow(tr, t, x + 19, y + 4, pulse ? 0xFFFFF3B0 : 0xFFF5D34D);
        if (HudState.coinDelta != 0 && age < 2000) {
            int a = (int) (255 * (1 - age / 2000f));
            if (a > 8) {
                String d = (HudState.coinDelta > 0 ? "+" : "") + HudState.coinDelta;
                int col = HudState.coinDelta > 0 ? 0x4ADE80 : 0xEF4444;
                ctx.drawTextWithShadow(tr, d, x - tr.getWidth(d) - 6, y + 4 - (int) (age / 250), (a << 24) | col);
            }
        }
        HudState.toastTop = Math.max(HudState.toastTop, y + 17 + 6);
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
