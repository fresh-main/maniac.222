package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/** Slide-in notifications stacked at the top-right; style 4 is a centered banner. */
public final class Toasts {
    static final int[] ACCENT = {0xFF9AA3B2, 0xFF4ADE80, 0xFFEF4444, 0xFFF5B83D, 0xFFE0E0E0};
    record T(String text, int style, long born) {}
    static final List<T> list = new ArrayList<>();
    static T banner;

    public static void push(String text, int style) {
        long now = System.currentTimeMillis();
        if (style == 4) { banner = new T(text, style, now); return; }
        list.removeIf(t -> t.text.equals(text));
        list.add(0, new T(text, style, now));
        while (list.size() > 5) list.remove(list.size() - 1);
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = mc.textRenderer;
        int sw = ctx.getScaledWindowWidth();
        long now = System.currentTimeMillis();
        list.removeIf(t -> now - t.born > 4500);
        int y = 8;
        for (T t : list) {
            float age = (now - t.born) / 1000f;
            float in = MathHelper.clamp(age / 0.25f, 0, 1), out = MathHelper.clamp((4.5f - age) / 0.4f, 0, 1);
            float a = Math.min(in, out);
            int w = Math.min(220, tr.getWidth(t.text) + 18);
            List<net.minecraft.text.OrderedText> lines = tr.wrapLines(net.minecraft.text.Text.literal(t.text), w - 14);
            int h = lines.size() * 10 + 8;
            int x = sw - 8 - (int) (w * (0.3f + 0.7f * ease(in)));
            int alpha = (int) (a * 255);
            ctx.fill(x, y, x + w, y + h, (int) (a * 0xD0) << 24 | 0x0E1015);
            ctx.fill(x, y, x + 2, y + h, (alpha << 24) | (ACCENT[t.style] & 0xFFFFFF));
            int ly = y + 5;
            for (var l : lines) { ctx.drawText(tr, l, x + 9, ly, (Math.max(alpha, 8) << 24) | 0xECEEF2, false); ly += 10; }
            y += (int) ((h + 4) * a);
        }
        if (banner != null) {
            float age = (now - banner.born) / 1000f;
            if (age > 3.5f) { banner = null; return; }
            float a = Math.min(MathHelper.clamp(age / 0.3f, 0, 1), MathHelper.clamp((3.5f - age) / 0.5f, 0, 1));
            int alpha = Math.max(8, (int) (a * 255));
            int w = tr.getWidth(banner.text) + 40, x = (sw - w) / 2, by = ctx.getScaledWindowHeight() / 4;
            ctx.fill(x, by, x + w, by + 20, (int) (a * 0xC0) << 24);
            ctx.fill(x, by, x + w, by + 1, (alpha << 24) | 0xC8323C);
            ctx.fill(x, by + 19, x + w, by + 20, (alpha << 24) | 0xC8323C);
            ctx.drawCenteredTextWithShadow(tr, banner.text, sw / 2, by + 6, (alpha << 24) | 0xFFFFFF);
        }
    }

    static float ease(float t) { return 1 - (1 - t) * (1 - t) * (1 - t); }
}
