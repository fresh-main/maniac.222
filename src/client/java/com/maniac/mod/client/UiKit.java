package com.maniac.mod.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

/** Small drawing helpers shared by the HUD, toasts and settings screen. Everything measures text before drawing. */
final class UiKit {
    static final int BG = 0xB80E1015;
    static final int EDGE = 0x22FFFFFF;
    static final int TRACK = 0xFF2A2D35;
    static final int TEXT = 0xFFECEEF2;
    static final int DIM = 0xFF8A93A3;
    static final int GREEN = 0xFF4ADE80;
    static final int RED = 0xFFEF4444;
    static final int BLUE = 0xFF60A5FA;
    static final int AMBER = 0xFFF5B83D;
    static final int TEAL = 0xFF2DD4BF;

    record Rect(int x, int y, int w, int h) {
        int right() { return x + w; }
        int bottom() { return y + h; }
    }

    private UiKit() {}

    /** Cuts the text with an ellipsis so that it never gets wider than maxW. */
    static String fit(TextRenderer tr, String s, int maxW) {
        if (maxW <= 0 || s.isEmpty()) return "";
        if (tr.getWidth(s) <= maxW) return s;
        int ell = tr.getWidth("…");
        if (maxW <= ell) return "";
        int n = s.length();
        while (n > 0 && tr.getWidth(s.substring(0, n)) + ell > maxW) n--;
        return s.substring(0, n).stripTrailing() + "…";
    }

    static void panel(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, BG);
        ctx.fill(x, y, x + w, y + 1, EDGE);
    }

    static void bar(DrawContext ctx, int x, int y, int w, int h, float f, int color) {
        ctx.fill(x, y, x + w, y + h, TRACK);
        int fw = (int) (w * MathHelper.clamp(f, 0, 1));
        if (fw > 0) ctx.fill(x, y, x + fw, y + h, color);
    }

    static void text(DrawContext ctx, TextRenderer tr, String s, int x, int y, int color) {
        ctx.drawTextWithShadow(tr, s, x, y, color);
    }

    static void textRight(DrawContext ctx, TextRenderer tr, String s, int right, int y, int color) {
        ctx.drawTextWithShadow(tr, s, right - tr.getWidth(s), y, color);
    }

    /** Text of the given maximum width: shortened when needed. */
    static void textFit(DrawContext ctx, TextRenderer tr, String s, int x, int y, int maxW, int color) {
        ctx.drawTextWithShadow(tr, fit(tr, s, maxW), x, y, color);
    }

    static void centeredFit(DrawContext ctx, TextRenderer tr, String s, int cx, int y, int maxW, int color) {
        ctx.drawCenteredTextWithShadow(tr, fit(tr, s, maxW), cx, y, color);
    }

    static String time(int ticks) {
        int secs = Math.max(0, ticks) / 20;
        return String.format("%d:%02d", secs / 60, secs % 60);
    }

    static String secs(int ticks) {
        return (Math.max(0, ticks) + 19) / 20 + "с";
    }
}
