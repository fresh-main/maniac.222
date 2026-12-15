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
import java.util.function.IntConsumer;

import static com.maniac.mod.client.UiKit.*;

/**
 * Match HUD. The screen is split into zones so that nothing can overlap:
 * top-center timer, top-left team and personal cards (their width is limited by the timer),
 * bottom-center health and stamina above the hotbar, center prompts stacked with one cursor,
 * top-right coins with the toast stack below them (and below the timer when they would meet).
 */
public final class HudRenderer {
    static final String[] ROLE = {"", "ВЫЖИВШИЙ", "МАНЬЯК", "ПОЛИЦИЯ", "МЁРТВ", "СБЕЖАЛ"};
    static final int[] ROLE_COL = {0xFFFFFFFF, GREEN, RED, BLUE, 0xFF9CA3AF, GREEN};
    static final String[] PHASE = {"", "МАТЧ", "ОХОТА", "ПОЛИЦИЯ", "ФИНАЛ"};
    static final int MARGIN = 8;
    static final int TOAST_WIDTH = 200;

    public static void render(DrawContext ctx, RenderTickCounter tc) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Net.Hud h = HudState.hud;
        HudState.toastTop = MARGIN;
        HudState.bannerTop = 0;
        HudState.leftRight = MARGIN;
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
        // the left column must stay above the item name tooltip (and the bars) when it reaches their screen columns
        int plannedRight = MARGIN + Math.min(leftMax, 168);
        int limit = plannedRight > sw / 2 - 104 ? sh - 62 : sh - MARGIN;
        personalCard(ctx, tr, h, MARGIN, y, leftMax, compact, mc, limit);

        if (role >= 1 && role <= 3) bars(ctx, tr, h, sw, sh, ms);
        center(ctx, tr, h, sw, sh);

        // the toast stack starts below the timer whenever both would share the same screen columns
        if (timer != null && timer.right() + 6 > sw - MARGIN - TOAST_WIDTH) HudState.toastTop = Math.max(HudState.toastTop, timer.bottom() + 6);
    }

    // ------------------------------------------------------------------ top center

    static Rect timerCard(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw) {
        boolean hasTime = h.timeLeft() >= 0;
        String label = PHASE[Math.min(4, Math.max(0, h.phase()))];
        if (!hasTime && h.phase() < 2) return null;
        int secs = Math.max(0, h.timeLeft()) / 20;
        int col = h.phase() == 2 ? RED : h.phase() == 3 ? BLUE : secs < 60 && hasTime ? AMBER : TEXT;
        String t = time(h.timeLeft());
        boolean huntBar = h.phase() == 2 && h.huntLeft() > 0 && hasTime;
        int pad = 6;
        int contentW = Math.max(hasTime ? tr.getWidth(t) * 2 : 0, tr.getWidth(label));
        int w = Math.max(contentW + pad * 2 + 8, 76);
        int hgt = pad + (label.isEmpty() ? 0 : 11) + (hasTime ? 17 : 0) + (huntBar ? 6 : 0) + pad - 2;
        int x = sw / 2 - w / 2, y = 6;
        panel(ctx, x, y, w, hgt);
        int cy = y + pad - 1;
        if (!label.isEmpty()) {
            ctx.drawCenteredTextWithShadow(tr, label, sw / 2, cy, h.phase() == 1 ? DIM : col);
            cy += 11;
        }
        if (hasTime) {
            ctx.getMatrices().push();
            ctx.getMatrices().translate(sw / 2f, cy, 0);
            ctx.getMatrices().scale(2, 2, 1);
            ctx.drawCenteredTextWithShadow(tr, t, 0, 0, col);
            ctx.getMatrices().pop();
            cy += 17;
        }
        if (huntBar) {
            float f = MathHelper.clamp(h.timeLeft() / (float) h.huntLeft(), 0, 1);
            bar(ctx, x + 4, cy + 1, w - 8, 2, f, RED);
        }
        return new Rect(x, y, w, hgt);
    }

    // ------------------------------------------------------------------ left column

    /** Survivor counters. Returns the bottom edge of the card. */
    static int matchCard(DrawContext ctx, TextRenderer tr, Net.Hud h, int x, int y, int maxW, boolean compact) {
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"Живы", String.valueOf(h.alive()), "g"});
        if (h.escaped() > 0) rows.add(new String[]{"Сбежали", String.valueOf(h.escaped()), "g"});
        if (h.dead() > 0) rows.add(new String[]{"Выбыли", String.valueOf(h.dead()), "d"});
        if (h.police() > 0) rows.add(new String[]{"Полиция", String.valueOf(h.police()), "b"});
        if (compact) {
            StringBuilder sb = new StringBuilder();
            for (String[] r : rows) sb.append(sb.length() == 0 ? "" : " · ").append(r[0]).append(' ').append(r[1]);
            int w = Math.min(maxW, tr.getWidth(sb.toString()) + 14);
            panel(ctx, x, y, w, 16);
            textFit(ctx, tr, sb.toString(), x + 7, y + 4, w - 14, TEXT);
            HudState.leftRight = Math.max(HudState.leftRight, x + w);
            return y + 16;
        }
        int w = 0;
        for (String[] r : rows) w = Math.max(w, tr.getWidth(r[0]) + tr.getWidth(r[1]) + 24);
        w = MathHelper.clamp(Math.max(w, tr.getWidth("ВЫЖИВШИЕ") + 14), 84, maxW);
        int hgt = 16 + rows.size() * 10 + 3;
        panel(ctx, x, y, w, hgt);
        HudState.leftRight = Math.max(HudState.leftRight, x + w);
        text(ctx, tr, "ВЫЖИВШИЕ", x + 7, y + 5, DIM);
        int ry = y + 16;
        for (String[] r : rows) {
            int col = r[2].equals("g") ? GREEN : r[2].equals("b") ? BLUE : DIM;
            textFit(ctx, tr, r[0], x + 7, ry, w - 14 - tr.getWidth(r[1]) - 6, TEXT);
            textRight(ctx, tr, r[1], x + w - 7, ry, col);
            ry += 10;
        }
        return y + hgt;
    }

    /** Role, status tags, carried weight and abilities. Heights are measured first, so the panel always fits. */
    static void personalCard(DrawContext ctx, TextRenderer tr, Net.Hud h, int x, int y, int maxW, boolean compact, MinecraftClient mc, int limitBottom) {
        int role = Math.min(5, Math.max(0, h.role()));
        int w = Math.min(maxW, 168);
        int inner = w - 14;
        int rowGap = compact ? 10 : 11;
        List<Integer> heights = new ArrayList<>();
        List<IntConsumer> draws = new ArrayList<>();
        List<Integer> prio = new ArrayList<>();

        heights.add(12);
        prio.add(0);
        draws.add(ry -> text(ctx, tr, ROLE[role], x + 7, ry, ROLE_COL[role]));

        List<String[]> tags = new ArrayList<>();
        if (HudState.flag(16)) tags.add(new String[]{"ОГЛУШЁН", String.valueOf(RED)});
        if (HudState.flag(32)) tags.add(new String[]{"НЕ ДВИГАЕТСЯ", String.valueOf(BLUE)});
        boolean inVent = HudState.flag(128);
        if (inVent) tags.add(new String[]{"В ВЕНТИЛЯЦИИ", String.valueOf(TEAL)});
        if (!inVent && mc.player != null && Crawl.CLIENT.contains(mc.player.getUuid())) tags.add(new String[]{"ПОЛЗЁТ", String.valueOf(DIM)});
        if (HudState.flag(1)) tags.add(new String[]{"УСТАЛ", String.valueOf(AMBER)});
        if (h.capacity() > 0 && h.carry() > h.capacity()) tags.add(new String[]{"ПЕРЕГРУЗ", String.valueOf(AMBER)});
        if (HudState.flag(2) && role != 2) tags.add(new String[]{"ТЕМНО", String.valueOf(DIM)});
        if (!tags.isEmpty()) {
            List<List<String[]>> lines = new ArrayList<>();
            List<String[]> cur = new ArrayList<>();
            int used = 0;
            for (String[] tg : tags) {
                int tw = tr.getWidth(tg[0]) + 8;
                if (!cur.isEmpty() && used + tw > inner) { lines.add(cur); cur = new ArrayList<>(); used = 0; }
                cur.add(tg);
                used += tw + 3;
            }
            lines.add(cur);
            heights.add(lines.size() * 12 + 1);
            prio.add(5);
            draws.add(ry -> {
                int ly = ry;
                for (List<String[]> line : lines) {
                    int tx = x + 7;
                    for (String[] tg : line) {
                        int tw = Math.min(inner, tr.getWidth(tg[0]) + 8);
                        int col = Integer.parseInt(tg[1]);
                        ctx.fill(tx, ly, tx + tw, ly + 10, (col & 0x00FFFFFF) | 0x33000000);
                        ctx.fill(tx, ly, tx + 1, ly + 10, col);
                        ctx.drawText(tr, fit(tr, tg[0], tw - 6), tx + 4, ly + 1, col, false);
                        tx += tw + 3;
                    }
                    ly += 12;
                }
            });
        }

        if (h.capacity() > 0 && h.carry() > 0) {
            heights.add(15);
            prio.add(6);
            draws.add(ry -> {
                boolean over = h.carry() > h.capacity();
                String v = h.carry() + "/" + h.capacity();
                textFit(ctx, tr, "Вес", x + 7, ry, inner - tr.getWidth(v) - 6, DIM);
                textRight(ctx, tr, v, x + w - 7, ry, over ? AMBER : TEXT);
                bar(ctx, x + 7, ry + 10, inner, 2, h.carry() / (float) h.capacity(), over ? AMBER : TEAL);
            });
        }

        if (!h.chips().isEmpty()) {
            for (String line : h.chips().split("\n")) {
                String[] p = line.split("\\|");
                if (p.length < 4) continue;
                heights.add(rowGap);
                prio.add(1 + heights.size());
                draws.add(ry -> ability(ctx, tr, p, x + 7, ry, inner));
            }
        }

        // too tall for the free space: drop the least important rows first (weight, tags, then the last abilities)
        while (heights.size() > 1 && y + 9 + sum(heights) > limitBottom) {
            int worst = 1;
            for (int i = 1; i < prio.size(); i++) if (prio.get(i) > prio.get(worst)) worst = i;
            heights.remove(worst);
            prio.remove(worst);
            draws.remove(worst);
        }
        int total = 9 + sum(heights);
        panel(ctx, x, y, w, total);
        HudState.leftRight = Math.max(HudState.leftRight, x + w);
        ctx.fill(x, y, x + 2, y + total, ROLE_COL[role]);
        int ry = y + 5;
        for (int i = 0; i < draws.size(); i++) {
            draws.get(i).accept(ry);
            ry += heights.get(i);
        }
    }

    static int sum(List<Integer> l) {
        int t = 0;
        for (int v : l) t += v;
        return t;
    }

    /** One ability row: [key] name ........ state. */
    static void ability(DrawContext ctx, TextRenderer tr, String[] p, int x, int y, int inner) {
        String label = p[0], key = p[1];
        int state = parse(p[2]), ticks = parse(p[3]);
        String value = state == 0 ? "готово" : state == 2 ? (ticks > 0 ? "активно " + secs(ticks) : "активно") : secs(ticks);
        int col = state == 0 ? GREEN : state == 2 ? AMBER : DIM;
        int kw = tr.getWidth(key) + 6;
        ctx.fill(x, y - 1, x + kw, y + 9, 0x44FFFFFF);
        ctx.drawText(tr, key, x + 3, y, TEXT, false);
        int vw = tr.getWidth(value);
        int avail = inner - kw - 4 - vw - 6;
        textFit(ctx, tr, label, x + kw + 4, y, avail, state == 1 ? DIM : TEXT);
        textRight(ctx, tr, value, x + inner, y, col);
    }

    static int parse(String s) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }

    // ------------------------------------------------------------------ bottom center

    /** Health on the left of the hotbar, stamina on the right: the places where vanilla draws hearts and food. */
    static void bars(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw, int sh, long ms) {
        int cx = sw / 2;
        int blockW = 85;
        int labelY = sh - 45, barY = sh - 35;
        boolean stamina = HudState.flag(64);

        int hx = cx - 91;
        HudState.shownHp = MathHelper.lerp(0.2f, HudState.shownHp, h.hp());
        String hv = fmt(h.hp() / 2f) + "/" + fmt(h.maxHp() / 2f);
        text(ctx, tr, "HP", hx, labelY, DIM);
        textRight(ctx, tr, hv, hx + blockW, labelY, TEXT);
        int pips = Math.max(1, Math.round(h.maxHp() / 2f));
        int gap = pips > 8 ? 1 : 2;
        int pw = MathHelper.clamp((blockW - (pips - 1) * gap) / pips, 3, 12);
        for (int i = 0; i < pips; i++) {
            int px = hx + i * (pw + gap);
            float fill = MathHelper.clamp((HudState.shownHp - i * 2) / 2f, 0, 1);
            ctx.fill(px, barY, px + pw, barY + 8, TRACK);
            int c = h.hp() <= 2 && (ms / 300) % 2 == 0 ? 0xFFFF6B6B : 0xFFE5484D;
            if (fill > 0) ctx.fill(px, barY, px + (int) Math.ceil(pw * fill), barY + 8, c);
            ctx.fill(px, barY, px + pw, barY + 1, 0x30FFFFFF);
        }

        if (!stamina) return;
        int sx = cx + 6;
        HudState.shownStamina = MathHelper.lerp(0.25f, HudState.shownStamina, h.stamina());
        float f = HudState.shownStamina / Math.max(1, h.maxStamina());
        boolean ex = HudState.flag(1);
        String pct = Math.round(MathHelper.clamp(f, 0, 1) * 100) + "%";
        textFit(ctx, tr, "ВЫНОСЛИВОСТЬ", sx, labelY, blockW - tr.getWidth(pct) - 6, DIM);
        textRight(ctx, tr, pct, sx + blockW, labelY, ex ? RED : TEXT);
        int sc = ex ? ((ms / 250) % 2 == 0 ? RED : 0xFF7F1D1D) : f < 0.2f ? AMBER : 0xFF7DD3FC;
        bar(ctx, sx, barY, blockW, 8, f, sc);
    }

    static String fmt(float v) {
        return v == Math.floor(v) ? String.valueOf((int) v) : String.format("%.1f", v);
    }

    // ------------------------------------------------------------------ center

    /**
     * Prompts under the crosshair share one cursor inside the free band between the crosshair and the bars, and are
     * limited to the span between the left cards and their mirror image. An item that does not fit is left out.
     */
    static void center(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw, int sh) {
        int top = sh / 2 + 12, bottom = sh - 60;
        int span = Math.max(80, sw - 2 * (HudState.leftRight + 6));
        int maxW = Math.min(160, span);
        int cy = top;
        boolean tight = bottom - top < 40;
        int holdH = tight ? 14 : 22;
        if (h.holdProgress() > 0 && cy + holdH <= bottom) {
            int bw = MathHelper.clamp(tr.getWidth(h.holdLabel()) + 8, 70, maxW - 8);
            int bx = sw / 2 - bw / 2;
            if (!tight) panel(ctx, bx - 4, cy, bw + 8, holdH);
            centeredFit(ctx, tr, h.holdLabel(), sw / 2, cy + (tight ? 0 : 3), bw, TEXT);
            bar(ctx, bx, cy + (tight ? 10 : 14), bw, 3, h.holdProgress() / 100f, GREEN);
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
        String t = "⛃ " + Math.round(HudState.shownCoins);
        long age = ms - HudState.coinDeltaAt;
        boolean pulse = HudState.coinDelta != 0 && age < 600;
        int w = tr.getWidth(t) + 14, x = sw - w - 6, y = 6;
        panel(ctx, x, y, w, 16);
        ctx.fill(x, y + 15, x + w, y + 16, pulse ? (HudState.coinDelta > 0 ? GREEN : RED) : AMBER);
        ctx.drawTextWithShadow(tr, t, x + 7, y + 4, pulse ? 0xFFFFF3B0 : 0xFFF5D34D);
        if (HudState.coinDelta != 0 && age < 2000) {
            int a = (int) (255 * (1 - age / 2000f));
            if (a > 8) {
                String d = (HudState.coinDelta > 0 ? "+" : "") + HudState.coinDelta;
                int col = HudState.coinDelta > 0 ? 0x4ADE80 : 0xEF4444;
                ctx.drawTextWithShadow(tr, d, x - tr.getWidth(d) - 6, y + 4 - (int) (age / 250), (a << 24) | col);
            }
        }
        HudState.toastTop = Math.max(HudState.toastTop, y + 16 + 6);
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
