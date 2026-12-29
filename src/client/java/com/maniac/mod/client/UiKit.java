package com.maniac.mod.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

/** Drawing helpers shared by the HUD, toasts and settings screen: metal plates, pixel icons, segmented bars. */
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

    static final int PLATE = 0xE6232327;
    static final int EDGE_OUT = 0xFF0A0A0C;
    static final int EDGE_IN = 0xFF4E4C50;
    static final int STRIPE = 0x08FFFFFF;
    static final int RUST = 0xFFB02C2C;
    static final int INSET = 0x66000000;
    static final int CELL = 0xFF18181C;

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

    static int mul(int c, float f) {
        int r = Math.min(255, (int) (((c >> 16) & 0xFF) * f));
        int g = Math.min(255, (int) (((c >> 8) & 0xFF) * f));
        int b = Math.min(255, (int) ((c & 0xFF) * f));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
        int g = (int) (((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
        int bl = (int) ((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    static int alpha(int c, float a) {
        int al = (int) (((c >>> 24) & 0xFF) * MathHelper.clamp(a, 0, 1));
        return (al << 24) | (c & 0xFFFFFF);
    }

    static int onColor(int c) {
        double lum = 0.299 * ((c >> 16) & 0xFF) + 0.587 * ((c >> 8) & 0xFF) + 0.114 * (c & 0xFF);
        return lum > 150 ? 0xFF0B140E : 0xFFFFFFFF;
    }

    static void panel(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x, y, x + w, y + h, BG);
        ctx.fill(x, y, x + w, y + 1, EDGE);
    }

    static void frame(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x, y, x + w, y + 1, color);
        ctx.fill(x, y + h - 1, x + w, y + h, color);
        ctx.fill(x, y + 1, x + 1, y + h - 1, color);
        ctx.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    static void rivet(DrawContext ctx, int x, int y, float a) {
        ctx.fill(x, y, x + 2, y + 2, alpha(0xFF111113, a));
        ctx.fill(x, y, x + 1, y + 1, alpha(0xFF9A989C, a));
    }

    /** Forged iron like the hotbar tray: gradient, grain, scratches, black outline and four bevels. */
    static void iron(DrawContext ctx, int x, int y, int w, int h, int top, int bottom, float a) {
        for (int r = 0; r < h; r++)
            ctx.fill(x, y + r, x + w, y + r + 1, alpha(mix(top, bottom, r / (float) Math.max(1, h - 1)), a));
        if (w > 8 && h > 8) {
            var grain = new java.util.Random(w * 31L + h);
            for (int i = w * h / 55; i > 0; i--) {
                int sx = x + 2 + grain.nextInt(w - 4), sy = y + 2 + grain.nextInt(h - 4);
                ctx.fill(sx, sy, sx + 1, sy + 1, alpha(grain.nextBoolean() ? 0x16FFFFFF : 0x1C000000, a));
            }
            for (int i = w * h / 1800; i > 0; i--) {
                int sx = x + 2 + grain.nextInt(w - 6), sy = y + 2 + grain.nextInt(h - 5);
                int tone = alpha(grain.nextBoolean() ? 0x30FFFFFF : 0x38000000, a);
                for (int k = 0; k < 3; k++) ctx.fill(sx + k, sy + k / 2, sx + k + 1, sy + k / 2 + 1, tone);
            }
        }
        frame(ctx, x, y, w, h, alpha(EDGE_OUT, a));
        ctx.fill(x + 1, y + 1, x + w - 1, y + 2, alpha(0x33FFFFFF, a));
        ctx.fill(x + 1, y + 1, x + 2, y + h - 1, alpha(0x22FFFFFF, a));
        ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, alpha(0x44000000, a));
        ctx.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, alpha(0x33000000, a));
    }

    /** Octagonal recess like a hotbar socket: bezel, sunken floor and inner bevel. */
    static void recess(DrawContext ctx, int x, int y, int w, int h, int bezel, int floor) {
        int cut = Math.min(3, Math.min(w, h) / 4);
        for (int r = 0; r < h; r++) {
            int in = Math.max(0, Math.max(cut - r, cut - (h - 1 - r)));
            boolean cap = r == 0 || r == h - 1;
            if (cap) { ctx.fill(x + in, y + r, x + w - in, y + r + 1, bezel); continue; }
            ctx.fill(x + in, y + r, x + in + 1, y + r + 1, bezel);
            ctx.fill(x + w - in - 1, y + r, x + w - in, y + r + 1, bezel);
            ctx.fill(x + in + 1, y + r, x + w - in - 1, y + r + 1, floor);
        }
        ctx.fill(x + cut, y + 1, x + w - cut, y + 3, 0x70000000);
        ctx.fill(x + 1, y + cut, x + 3, y + h - cut, 0x70000000);
        ctx.fill(x + cut, y + h - 2, x + w - cut, y + h - 1, 0x26FFFFFF);
        ctx.fill(x + w - 2, y + cut, x + w - 1, y + h - cut, 0x1AFFFFFF);
    }

    /** A menu window: an iron plate with a bolted, slotted strip down each side. */
    static void window(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x + 3, y + h, x + w + 2, y + h + 3, 0x55000000);
        iron(ctx, x, y, w, h, 0xFF36373D, 0xFF202125, 1);
        for (int ox : new int[]{x, x + w - 7}) {
            iron(ctx, ox, y, 7, h, 0xFF55585F, 0xFF35363B, 1);
            for (int by : new int[]{y + 3, y + h / 2 - 16, y + h / 2 + 13, y + h - 6}) bolt(ctx, ox + 2, by, 0xFF8E9098);
            for (int k = -4; k <= 4; k++) ctx.fill(ox + 2, y + h / 2 + k * 2, ox + 5, y + h / 2 + k * 2 + 1,
                    k % 2 == 0 ? 0xFF17181B : 0x22FFFFFF);
        }
    }

    /** Iron plate with a bolt in each corner. */
    static void plate(DrawContext ctx, int x, int y, int w, int h, float a, boolean rivets) {
        ctx.fill(x + 2, y + h, x + w + 1, y + h + 2, alpha(0x55000000, a));
        iron(ctx, x, y, w, h, 0xFF34353B, 0xFF222327, a);
        if (rivets && a > 0.5f && w >= 20 && h >= 16) {
            for (int bx : new int[]{x + 2, x + w - 5})
                for (int by : new int[]{y + 2, y + h - 5}) bolt(ctx, bx, by, 0xFF8E9098);
        }
    }

    /** Plate with a coloured title strip; the content starts 13 pixels below the top edge. */
    static void framed(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, String title, int color) {
        plate(ctx, x, y, w, h, 1f, true);
        for (int r = 2; r < 12; r++)
            ctx.fill(x + 2, y + r, x + w - 2, y + r + 1, mix(mix(color, 0xFFFFFFFF, 0.12f), mul(color, 0.7f), (r - 2) / 9f));
        ctx.fill(x + 2, y + 2, x + w - 2, y + 3, 0x40FFFFFF);
        ctx.fill(x + 2, y + 12, x + w - 2, y + 13, 0xFF0A0A0C);
        ctx.fill(x + 2, y + 13, x + w - 2, y + 14, 0x22FFFFFF);
        bolt(ctx, x + w - 7, y + 5, 0xFFB4B6BE);
        ctx.drawText(tr, fit(tr, title, w - 12), x + 6, y + 3, onColor(color), false);
    }

    static void inset(DrawContext ctx, int x, int y, int w, int h) {
        recess(ctx, x, y, w, h, 0xFF4A4C53, 0xD01A1B1F);
    }

    static void bar(DrawContext ctx, int x, int y, int w, int h, float f, int color) {
        ctx.fill(x, y, x + w, y + h, TRACK);
        int fw = (int) (w * MathHelper.clamp(f, 0, 1));
        if (fw > 0) ctx.fill(x, y, x + fw, y + h, color);
    }

    /** Segments 3 pixels wide with a 1 pixel gap, centred in the given width. */
    /** Bar of exactly n cells, one per meaningful unit. */
    static void cells(DrawContext ctx, int x, int y, int w, int h, float f, int color, int n) {
        n = Math.max(1, n);
        float cf = MathHelper.clamp(f, 0, 1);
        int lit = cf <= 0 ? 0 : Math.max(1, Math.round(cf * n));
        for (int i = 0; i < n; i++) {
            int a = x + i * w / n, b = x + (i + 1) * w / n - 1;
            ctx.fill(a, y, b, y + h, i < lit ? color : CELL);
            if (i < lit) ctx.fill(a, y, b, y + 1, 0x50FFFFFF);
        }
    }

    static void segBar(DrawContext ctx, int x, int y, int w, int h, float f, int color) {
        int n = Math.max(1, (w + 1) / 4);
        float cf = MathHelper.clamp(f, 0, 1);
        int lit = cf <= 0 ? 0 : Math.max(1, Math.round(cf * n));
        int x0 = x + (w - (n * 4 - 1)) / 2;
        for (int i = 0; i < n; i++) {
            int sx = x0 + i * 4;
            boolean on = i < lit;
            ctx.fill(sx, y, sx + 3, y + h, on ? color : CELL);
            if (on) ctx.fill(sx, y, sx + 3, y + 1, 0x50FFFFFF);
        }
    }

    static int pc(char ch, int[] p) {
        return switch (ch) {
            case 'o' -> p[0];
            case 'x' -> p[1];
            case 'h' -> p[2];
            case 's' -> p[3];
            case 'w' -> p[4];
            case 'k' -> p[5];
            default -> 0;
        };
    }

    /** Draws a pixel icon shaded from one base colour, merging equal neighbours into single fills. */
    static void icon(DrawContext ctx, String[] bm, int x, int y, int base) {
        int b = base | 0xFF000000;
        int[] p = {mul(b, 0.28f), b, mix(b, 0xFFFFFFFF, 0.55f), mul(b, 0.62f), 0xFFFFFFFF, 0xFF0B0B0E};
        for (int r = 0; r < bm.length; r++) {
            String row = bm[r];
            int c = 0;
            while (c < row.length()) {
                int col = pc(row.charAt(c), p);
                if (col == 0) { c++; continue; }
                int e = c + 1;
                while (e < row.length() && pc(row.charAt(e), p) == col) e++;
                ctx.fill(x + c, y + r, x + e, y + r + 1, col);
                c = e;
            }
        }
    }

    /** One heart: filled up to {@code fill} from the left, a pale ghost up to {@code ghost} (recently lost health). */
    static void heart(DrawContext ctx, int x, int y, float fill, float ghost, int color) {
        String[] bm = Icons.HEART;
        int w = bm[0].length();
        int fc = (int) Math.ceil(w * MathHelper.clamp(fill, 0, 1));
        int gc = (int) Math.ceil(w * MathHelper.clamp(ghost, 0, 1));
        int b = color | 0xFF000000;
        int[] on = {mul(b, 0.28f), b, mix(b, 0xFFFFFFFF, 0.55f), mul(b, 0.62f)};
        int[] gh = {0xFFF0F0F0, 0x99FFD0D0, 0xB0FFFFFF, 0x80F0B0B0};
        int[] off = {0xFF6E464A, 0xFF1C1719, 0xFF1C1719, 0xFF150F11};
        int[] line = new int[w];
        for (int r = 0; r < bm.length; r++) {
            String row = bm[r];
            for (int c = 0; c < w; c++) {
                int idx = switch (row.charAt(c)) {
                    case 'o' -> 0;
                    case 'x' -> 1;
                    case 'h' -> 2;
                    case 's' -> 3;
                    default -> -1;
                };
                line[c] = idx < 0 ? 0 : (c < fc ? on : c < gc ? gh : off)[idx];
            }
            int c = 0;
            while (c < w) {
                if (line[c] == 0) { c++; continue; }
                int e = c + 1;
                while (e < w && line[e] == line[c]) e++;
                ctx.fill(x + c, y + r, x + e, y + r + 1, line[c]);
                c = e;
            }
        }
        if (gc == 0) {
            int crack = 0xFF0A0809;
            ctx.fill(x + 5, y + 2, x + 6, y + 3, crack);
            ctx.fill(x + 6, y + 3, x + 7, y + 4, crack);
            ctx.fill(x + 5, y + 4, x + 6, y + 5, crack);
            ctx.fill(x + 6, y + 5, x + 7, y + 6, crack);
        }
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

    /** Segments 3 wide with a 2 px gap; returns {x of the first segment, segment count}. */
    static int[] segBar5(DrawContext ctx, int x, int y, int w, int h, float f, int color) {
        int n = Math.max(1, (w + 2) / 5);
        float cf = MathHelper.clamp(f, 0, 1);
        int lit = cf <= 0 ? 0 : Math.max(1, Math.round(cf * n));
        int x0 = x + (w - (n * 5 - 2)) / 2;
        for (int i = 0; i < n; i++) {
            int sx = x0 + i * 5;
            boolean on = i < lit;
            ctx.fill(sx, y, sx + 3, y + h, on ? color : CELL);
            if (on) ctx.fill(sx, y, sx + 3, y + 1, 0x50FFFFFF);
        }
        return new int[]{x0, n};
    }

    /**
     * Hold-progress dial: dark disc, an aliased arc in the action colour, the action icon in the centre and the percent
     * under it (label may be null for a small dial: then only the icon is drawn). The box is (2R+3) square around (cx, cy).
     */
    static void dial(DrawContext ctx, TextRenderer tr, int cx, int cy, int radius, int thick, float p, int color, String[] icon, String label) {
        double inner = radius - thick;
        for (int yy = cy - radius - 1; yy <= cy + radius + 1; yy++) {
            int runStart = 0, runColor = 0;
            for (int xx = cx - radius - 1; xx <= cx + radius + 2; xx++) {
                int col = 0;
                if (xx <= cx + radius + 1) {
                    double dx = xx - cx, dy = yy - cy, d = Math.sqrt(dx * dx + dy * dy);
                    if (d <= radius + 1) {
                        if (d > radius) col = 0xFF000000;
                        else if (d < inner) col = 0xFF16161A;
                        else {
                            double ang = Math.atan2(dx, -dy);
                            if (ang < 0) ang += Math.PI * 2;
                            col = ang / (Math.PI * 2) <= p ? color : 0xFF2A2A30;
                        }
                    }
                }
                if (col != runColor) {
                    if (runColor != 0) ctx.fill(runStart, yy, xx, yy + 1, runColor);
                    runStart = xx;
                    runColor = col;
                }
            }
        }
        int iw = Icons.w(icon), ih = Icons.h(icon);
        icon(ctx, icon, cx - iw / 2, label != null ? cy - 9 : cy - ih / 2, color);
        if (label != null) ctx.drawText(tr, label, cx - (tr.getWidth(label) - 1) / 2, cy, TEXT, false);
    }

    /** 3x3 bolt head: highlight top-left, dark slot in the middle, shadow bottom-right. */
    static void bolt(DrawContext ctx, int x, int y, int tone) {
        ctx.fill(x, y, x + 3, y + 3, mul(tone, 0.8f));
        ctx.fill(x, y, x + 1, y + 1, mix(tone, 0xFFFFFFFF, 0.6f));
        ctx.fill(x + 1, y, x + 2, y + 1, tone);
        ctx.fill(x, y + 1, x + 1, y + 2, tone);
        ctx.fill(x + 1, y + 1, x + 2, y + 2, mul(tone, 0.35f));
        ctx.fill(x + 2, y + 2, x + 3, y + 3, mul(tone, 0.45f));
        ctx.fill(x + 2, y + 1, x + 3, y + 2, mul(tone, 0.6f));
        ctx.fill(x + 1, y + 2, x + 2, y + 3, mul(tone, 0.6f));
    }
}
