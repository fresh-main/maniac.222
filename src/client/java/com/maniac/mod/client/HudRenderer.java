package com.maniac.mod.client;

import com.maniac.mod.net.Net;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.MathHelper;

/** Minimal dark "glass" HUD: role chip + segmented health + stamina line bottom-left, timer top-center, objectives left. */
public final class HudRenderer {
    static final String[] ROLE = {"", "ВЫЖИВШИЙ", "МАНЬЯК", "ПОЛИЦИЯ", "МЁРТВ", "СБЕЖАЛ"};
    static final int[] ROLE_COL = {0xFFFFFF, 0x4ADE80, 0xEF4444, 0x60A5FA, 0x9CA3AF, 0x4ADE80};
    static final String[] PHASE = {"", "", "ОХОТА", "ПОЛИЦИЯ", "ФИНАЛ"};

    public static void render(DrawContext ctx, RenderTickCounter tc) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Net.Hud h = HudState.hud;
        if (h != null && HudState.inMatch() && !mc.options.hudHidden) draw(ctx, mc, h);
        if (HudState.coins >= 0 && !mc.options.hudHidden && !HudState.flag(4) && mc.currentScreen == null) coins(ctx, mc.textRenderer);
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
        if (HudState.flag(4)) { camera(ctx, tr, h, sw, sh, ms); return; }

        // top-center timer
        if (h.timeLeft() >= 0) {
            int secs = h.timeLeft() / 20;
            String t = String.format("%d:%02d", secs / 60, secs % 60);
            int col = h.phase() == 2 ? 0xEF4444 : h.phase() == 3 ? 0x60A5FA : secs < 60 ? 0xF5B83D : 0xECEEF2;
            String label = PHASE[Math.min(4, h.phase())];
            int w = Math.max(tr.getWidth(t) * 2, tr.getWidth(label)) + 24;
            int x = sw / 2 - w / 2;
            panel(ctx, x, 6, w, label.isEmpty() ? 24 : 32);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(sw / 2f, 10, 0);
            ctx.getMatrices().scale(2, 2, 1);
            ctx.drawCenteredTextWithShadow(tr, t, 0, 0, 0xFF000000 | col);
            ctx.getMatrices().pop();
            if (!label.isEmpty()) ctx.drawCenteredTextWithShadow(tr, label, sw / 2, 28, 0xFF000000 | col);
            if (h.phase() == 2 && h.huntLeft() > 0) {
                float f = MathHelper.clamp(h.timeLeft() / (float) h.huntLeft(), 0, 1);
                ctx.fill(x + 2, 36, x + 2 + (int) ((w - 4) * f), 37, 0xFFEF4444);
            }
        }

        // bottom-left status card
        int cx = 10, cw = 132, cy = sh - 52;
        panel(ctx, cx, cy, cw, 42);
        int rc = ROLE_COL[Math.min(5, role)];
        ctx.fill(cx, cy, cx + 2, cy + 42, 0xFF000000 | rc);
        ctx.drawTextWithShadow(tr, ROLE[Math.min(5, role)], cx + 8, cy + 5, 0xFF000000 | rc);
        HudState.shownHp = MathHelper.lerp(0.2f, HudState.shownHp, h.hp());
        int pips = Math.max(1, Math.round(h.maxHp() / 2f));
        int pw = Math.max(3, Math.min(14, (cw - 16 - (pips - 1) * 2) / pips));
        for (int i = 0; i < pips; i++) {
            int px = cx + 8 + i * (pw + 2), py = cy + 18;
            float fill = MathHelper.clamp((HudState.shownHp - i * 2) / 2f, 0, 1);
            ctx.fill(px, py, px + pw, py + 7, 0xFF2A2D35);
            int c = h.hp() <= 2 && (ms / 300) % 2 == 0 ? 0xFFFF6B6B : 0xFFE5484D;
            if (fill > 0) ctx.fill(px, py, px + (int) (pw * fill), py + 7, c);
            ctx.fill(px, py, px + pw, py + 1, 0x30FFFFFF);
        }
        if (role == 1 || role == 3) {
            HudState.shownStamina = MathHelper.lerp(0.25f, HudState.shownStamina, h.stamina());
            float f = HudState.shownStamina / Math.max(1, h.maxStamina());
            boolean ex = HudState.flag(1);
            ctx.fill(cx + 8, cy + 31, cx + cw - 8, cy + 34, 0xFF2A2D35);
            int sc = ex ? ((ms / 250) % 2 == 0 ? 0xFFEF4444 : 0xFF7F1D1D) : f < 0.2f ? 0xFFF5B83D : 0xFF7DD3FC;
            ctx.fill(cx + 8, cy + 31, cx + 8 + (int) ((cw - 16) * f), cy + 34, sc);
        } else if (role == 2) {
            String ab = h.abilityCd() > 0 ? "Рубильник: " + (h.abilityCd() / 20 + 1) + "с" : "Рубильник готов";
            ctx.drawTextWithShadow(tr, ab, cx + 8, cy + 30, h.abilityCd() > 0 ? 0xFF9CA3AF : 0xFFEF4444);
        }
        if (role == 1) {
            String g = h.abilityCd() > 0 ? "F: " + (h.abilityCd() / 20 + 1) + "с" : "F: подсветка";
            ctx.drawTextWithShadow(tr, g, cx + cw - 8 - tr.getWidth(g), cy + 5, h.abilityCd() > 0 ? 0xFF6B7280 : 0xFFF5D34D);
        }

        // objectives
        if (!h.objectiveText().isEmpty()) {
            String[] lines = h.objectiveText().split("\n");
            int oy = sh / 2 - lines.length * 11;
            int ow = tr.getWidth("ПУТИ СПАСЕНИЯ");
            for (String l : lines) for (String part : l.split("\\|")) ow = Math.max(ow, tr.getWidth(part) + 8);
            panel(ctx, 6, oy - 16, ow + 14, lines.length * 22 + 18);
            ctx.drawTextWithShadow(tr, role == 2 ? "УГРОЗЫ" : "ПУТИ СПАСЕНИЯ", 12, oy - 11, 0xFF6B7280);
            for (String l : lines) {
                String[] parts = l.split("\\|", 2);
                boolean done = parts[0].startsWith("✔"), warn = parts[0].startsWith("!");
                int col = done ? 0xFF4ADE80 : warn ? 0xFFF5B83D : 0xFFECEEF2;
                ctx.drawTextWithShadow(tr, parts[0], 12, oy, col);
                if (parts.length > 1) ctx.drawText(tr, parts[1], 20, oy + 10, 0xFF9CA3AF, false);
                oy += 22;
            }
        }

        // hold progress
        if (h.holdProgress() > 0) {
            int bw = 90, bx = sw / 2 - bw / 2, by = sh / 2 + 18;
            panel(ctx, bx - 4, by - 4, bw + 8, 20);
            ctx.fill(bx, by + 9, bx + bw, by + 12, 0xFF2A2D35);
            ctx.fill(bx, by + 9, bx + bw * h.holdProgress() / 100, by + 12, 0xFF4ADE80);
            ctx.drawCenteredTextWithShadow(tr, h.holdLabel(), sw / 2, by - 1, 0xFFECEEF2);
        }
        if (HudState.flag(16)) ctx.drawCenteredTextWithShadow(tr, "ОГЛУШЁН", sw / 2, sh / 2 + 40, 0xFFEF4444);
        else if (HudState.flag(32)) ctx.drawCenteredTextWithShadow(tr, "Вы не можете двигаться", sw / 2, sh / 2 + 40, 0xFF7DD3FC);
    }

    static void camera(DrawContext ctx, TextRenderer tr, Net.Hud h, int sw, int sh, long ms) {
        for (int y = 0; y < sh; y += 3) ctx.fill(0, y, sw, y + 1, 0x18000000);
        vignette(ctx, sw, sh, 150, 0x000000);
        int c = 0xFFECEEF2, m = 14, L = 18;
        ctx.fill(m, m, m + L, m + 1, c); ctx.fill(m, m, m + 1, m + L, c);
        ctx.fill(sw - m - L, m, sw - m, m + 1, c); ctx.fill(sw - m - 1, m, sw - m, m + L, c);
        ctx.fill(m, sh - m - 1, m + L, sh - m, c); ctx.fill(m, sh - m - L, m + 1, sh - m, c);
        ctx.fill(sw - m - L, sh - m - 1, sw - m, sh - m, c); ctx.fill(sw - m - 1, sh - m - L, sw - m, sh - m, c);
        if ((ms / 600) % 2 == 0) ctx.fill(m + 8, m + 9, m + 13, m + 14, 0xFFEF4444);
        ctx.drawTextWithShadow(tr, "REC  CAM " + String.format("%02d", h.camIndex() + 1), m + 18, m + 8, c);
        int s = h.camTime() / 20;
        String t = String.format("%d:%02d", s / 60, s % 60);
        ctx.drawTextWithShadow(tr, t, sw - m - 8 - tr.getWidth(t), m + 8, s < 10 ? 0xFFF5B83D : c);
        ctx.drawCenteredTextWithShadow(tr, "[ и ] - переключить камеру  ·  Shift - выйти", sw / 2, sh - m - 14, 0xB0ECEEF2);
        if (HudState.flag(8)) {
            java.util.Random r = new java.util.Random(ms / 50);
            for (int i = 0; i < 260; i++) {
                int x = r.nextInt(sw), y = r.nextInt(sh), w = 2 + r.nextInt(30);
                ctx.fill(x, y, x + w, y + 1, (r.nextInt(120) << 24) | (r.nextBoolean() ? 0xFFFFFF : 0x000000));
            }
            ctx.drawCenteredTextWithShadow(tr, "ПОМЕХИ", sw / 2, sh / 2 - 30, 0xFFEF4444);
        }
    }

    /** Top-right coin counter with animated count-up and a fading "+N" popup. */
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
        ctx.fill(x, y + 15, x + w, y + 16, pulse ? (HudState.coinDelta > 0 ? 0xFF4ADE80 : 0xFFEF4444) : 0xFFF5B83D);
        ctx.drawTextWithShadow(tr, t, x + 7, y + 4, pulse ? 0xFFFFF3B0 : 0xFFF5D34D);
        if (HudState.coinDelta != 0 && age < 2000) {
            int a = (int) (255 * (1 - age / 2000f));
            if (a > 8) {
                String d = (HudState.coinDelta > 0 ? "+" : "") + HudState.coinDelta;
                int col = HudState.coinDelta > 0 ? 0x4ADE80 : 0xEF4444;
                ctx.drawTextWithShadow(tr, d, x + w - tr.getWidth(d) - 2, y + 20 + (int) (age / 120), (a << 24) | col);
            }
        }
    }

    static void panel(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, 0xB80E1015);
        ctx.fill(x, y, x + w, y + 1, 0x22FFFFFF);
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
