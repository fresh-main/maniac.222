package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

import static com.maniac.mod.client.UiKit.*;

/**
 * Notifications on metal plates in the right-middle zone (top = screen height / 2 - 40, never lower than height - 60):
 * at most 4, 4.5 s each, 2 lines at most (the rest is cut with an ellipsis). Style 4 is the 2.5 s start banner under the timer.
 */
public final class Toasts {
    record T(String text, int style, long born) {}

    static final List<T> list = new ArrayList<>();
    static T banner;
    static final int[] ACCENT = {0xFF8A93A3, 0xFF4ADE80, 0xFFEF4444, 0xFFF5B83D};
    static final float TOAST_SECONDS = 4.5f, BANNER_SECONDS = 2.5f;

    private Toasts() {}

    public static void push(String text, int style) {
        long now = System.currentTimeMillis();
        if (style == 4) { banner = new T(text, 4, now); return; }
        list.add(new T(text, style, now));
        while (list.size() > 4) list.remove(0);
    }

    public static void clear() {
        list.clear();
        banner = null;
    }

    static List<String> wrap(TextRenderer tr, String text, int maxW) {
        List<String> lines = new ArrayList<>();
        String cur = "";
        for (String word : text.split(" ")) {
            String t = cur.isEmpty() ? word : cur + " " + word;
            if (tr.getWidth(t) <= maxW || cur.isEmpty()) cur = t;
            else { lines.add(cur); cur = word; }
        }
        lines.add(cur);
        if (lines.size() > 2) {
            StringBuilder rest = new StringBuilder(lines.get(1));
            for (int i = 2; i < lines.size(); i++) rest.append(' ').append(lines.get(i));
            List<String> cut = new ArrayList<>();
            cut.add(lines.get(0));
            cut.add(fit(tr, rest.toString(), maxW));
            return cut;
        }
        for (int i = 0; i < lines.size(); i++) if (tr.getWidth(lines.get(i)) > maxW) lines.set(i, fit(tr, lines.get(i), maxW));
        return lines;
    }

    static float fade(float age, float total) {
        return Math.min(MathHelper.clamp(age / 0.25f, 0, 1), MathHelper.clamp((total - age) / 0.4f, 0, 1));
    }

    public static void render(DrawContext ctx, boolean visible) {
        long now = System.currentTimeMillis();
        list.removeIf(t -> (now - t.born) / 1000f > TOAST_SECONDS);
        if (banner != null && (now - banner.born) / 1000f > BANNER_SECONDS) banner = null;
        if (!visible) return;
        TextRenderer tr = MinecraftClient.getInstance().textRenderer;
        int sw = ctx.getScaledWindowWidth(), sh = ctx.getScaledWindowHeight();

        int y = Math.max(sh / 2 - 40, SocialQrHud.rightBottom()), limit = sh - 60;
        for (T t : list) {
            float age = (now - t.born) / 1000f, a = fade(age, TOAST_SECONDS);
            int w = Math.min(220, tr.getWidth(t.text) + 20);
            List<String> lines = wrap(tr, t.text, w - 16);
            int h = lines.size() * 10 + 10;
            int rightEdge = sw - 8 - HudState.rightInset;
            if (HudState.centerTop >= 0 && y < HudState.centerBottom && y + h > HudState.centerTop) {
                int free = rightEdge - (sw / 2 + HudState.centerHalf + 4);
                if (free < w) {
                    w = Math.max(60, free);
                    lines = wrap(tr, t.text, w - 16);
                    h = lines.size() * 10 + 10;
                }
            }
            if (y + h > limit) break;
            int x = rightEdge - (int) (w * (0.3f + 0.7f * (1 - (1 - a) * (1 - a) * (1 - a))));
            int accent = ACCENT[Math.min(3, t.style)];
            plate(ctx, x, y, w, h, a, false);
            ctx.fill(x + 3, y + 3, x + 5, y + h - 3, alpha(accent, a));
            int alpha = Math.max(8, (int) (a * 255));
            for (int i = 0; i < lines.size(); i++) ctx.drawText(tr, lines.get(i), x + 10, y + 4 + i * 10, (alpha << 24) | 0xECEEF2, false);
            ctx.fill(x + 10, y + h - 4, x + w - 4, y + h - 3, alpha(CELL, a));
            ctx.fill(x + 10, y + h - 4, x + 10 + (int) ((w - 14) * MathHelper.clamp(1 - age / TOAST_SECONDS, 0, 1)), y + h - 3, alpha(accent, a));
            y += h + 4;
        }

        if (banner != null) {
            float age = (now - banner.born) / 1000f, a = fade(age, BANNER_SECONDS);
            int w = tr.getWidth(banner.text) + 28, h = 20;
            int x = sw / 2 - w / 2, by = HudState.bannerTop > 0 ? HudState.bannerTop : 44;
            plate(ctx, x, by, w, h, a, false);
            ctx.fill(x + 2, by + 2, x + w - 2, by + 4, alpha(RUST, a));
            ctx.fill(x + 2, by + h - 4, x + w - 2, by + h - 2, alpha(RUST, a));
            ctx.drawText(tr, banner.text, x + (w - tr.getWidth(banner.text)) / 2, by + 6, (Math.max(8, (int) (a * 255)) << 24) | 0xECEEF2, false);
        }
    }
}
