package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

/** Slide-in notifications on metal plates stacked at the top-right; style 4 is a centered banner. */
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

    record BannerBox(int x, int y, int w, List<net.minecraft.text.OrderedText> lines) {
        int height() { return lines.size() * 10 + 10; }
    }

    /** The banner sits in the span between the left cards and their mirror image and never reaches the crosshair. */
    static BannerBox bannerBox(DrawContext ctx, TextRenderer tr) {
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        int span = Math.max(80, sw - 2 * (HudState.leftRight + 6));
        int w = Math.min(span, tr.getWidth(banner.text) + 40);
        int top = HudState.bannerTop > 0 ? HudState.bannerTop : sh / 4;
        int maxLines = Math.max(1, (sh / 2 - 12 - top - 10) / 10);
        List<net.minecraft.text.OrderedText> lines = tr.wrapLines(net.minecraft.text.Text.literal(banner.text), w - 16);
        if (lines.size() > maxLines) {
            lines = maxLines == 1
                    ? List.of(net.minecraft.text.Text.literal(UiKit.fit(tr, banner.text, w - 16)).asOrderedText())
                    : lines.subList(0, maxLines);
        }
        return new BannerBox((sw - w) / 2, top, w, lines);
    }

    public static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        TextRenderer tr = mc.textRenderer;
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();
        long now = System.currentTimeMillis();
        list.removeIf(t -> now - t.born > 4500);
        if (banner != null && now - banner.born > 3500) banner = null;

        // toasts: below the coins/timer/banner, and above whatever sits in the same screen columns lower down
        int y = HudState.toastTop;
        BannerBox box = banner == null ? null : bannerBox(ctx, tr);
        if (box != null) y = Math.max(y, box.y() + box.height() + 6);
        int toastW = 200;
        int left = sw - 8 - toastW;
        int limit = left < sw / 2 + 84 ? sh / 2 - 12 : left < sw / 2 + HudRenderer.PANEL_W / 2 + 8 ? sh - 62 : sh - 8;
        boolean compact = limit - y < 70;
        for (T t : list) {
            float age = (now - t.born) / 1000f;
            float in = MathHelper.clamp(age / 0.25f, 0, 1), out = MathHelper.clamp((4.5f - age) / 0.4f, 0, 1);
            float a = Math.min(in, out);
            int w = Math.min(toastW, tr.getWidth(t.text) + 20);
            List<net.minecraft.text.OrderedText> lines = compact
                    ? List.of(net.minecraft.text.Text.literal(UiKit.fit(tr, t.text, w - 16)).asOrderedText())
                    : tr.wrapLines(net.minecraft.text.Text.literal(t.text), w - 16);
            int h = lines.size() * 10 + 10;
            if (y + h > limit) break;
            int x = sw - 8 - (int) (w * (0.3f + 0.7f * ease(in)));
            int alpha = (int) (a * 255);
            int accent = ACCENT[t.style];
            UiKit.plate(ctx, x, y, w, h, a, false);
            ctx.fill(x + 3, y + 3, x + 5, y + h - 3, UiKit.alpha(accent, a));
            int ly = y + 4;
            for (var l : lines) { ctx.drawText(tr, l, x + 10, ly, (Math.max(alpha, 8) << 24) | 0xECEEF2, false); ly += 10; }
            ctx.fill(x + 10, y + h - 4, x + w - 4, y + h - 3, UiKit.alpha(UiKit.CELL, a));
            ctx.fill(x + 10, y + h - 4, x + 10 + (int) ((w - 14) * MathHelper.clamp(1 - age / 4.5f, 0, 1)), y + h - 3, UiKit.alpha(accent, a));
            y += (int) ((h + 4) * a);
        }

        if (box != null) {
            float age = (now - banner.born) / 1000f;
            float a = Math.min(MathHelper.clamp(age / 0.3f, 0, 1), MathHelper.clamp((3.5f - age) / 0.5f, 0, 1));
            int alpha = Math.max(8, (int) (a * 255));
            int bh = box.height();
            UiKit.plate(ctx, box.x(), box.y(), box.w(), bh, a, false);
            ctx.fill(box.x() + 2, box.y() + 2, box.x() + box.w() - 2, box.y() + 4, UiKit.alpha(UiKit.RUST, a));
            ctx.fill(box.x() + 2, box.y() + bh - 4, box.x() + box.w() - 2, box.y() + bh - 2, UiKit.alpha(UiKit.RUST, a));
            int ly = box.y() + 5;
            for (var l : box.lines()) {
                ctx.drawCenteredTextWithShadow(tr, l, sw / 2, ly, (alpha << 24) | 0xFFFFFF);
                ly += 10;
            }
        }
    }

    static float ease(float t) { return 1 - (1 - t) * (1 - t) * (1 - t); }
}
