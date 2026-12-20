package com.maniac.mod.client;

import com.maniac.mod.net.Net;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Non-pausing round summary. */
public final class StatsScreen extends Screen {
    private final Net.Stats stats;
    private boolean lobbySeen;

    public StatsScreen(Net.Stats stats) {
        super(Text.literal("Итоги раунда"));
        this.stats = stats;
    }

    @Override public boolean shouldPause() { return false; }

    public boolean shouldCloseForNextRound() {
        Net.Hud hud = HudState.hud;
        if (hud == null || hud.phase() == 0) lobbySeen = true;
        return lobbySeen && hud != null && hud.phase() == 1;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        renderBackground(ctx, mx, my, delta);
        int w = 330;
        int h = Math.min(300, 146 + stats.lines().size() * 14 + stats.modifiers().size() * 12);
        int x = (width - w) / 2, y = (height - h) / 2;
        int color = stats.role().trim().equals("МАНЬЯК") ? 0xFFEF4444 : 0xFF4ADE80;
        UiKit.plate(ctx, x, y, w, h, 1, true);
        UiKit.frame(ctx, x, y, w, h, color);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(stats.outcome()), width / 2, y + 14, color);
        ctx.drawCenteredTextWithShadow(textRenderer,
                Text.literal(stats.role() + " · " + stats.durationSec() / 60 + ":" + String.format("%02d", stats.durationSec() % 60)),
                width / 2, y + 30, UiKit.DIM);

        int yy = y + 52;
        for (Net.StatsLine line : stats.lines()) {
            ctx.drawTextWithShadow(textRenderer, line.label() + " ×" + line.count(), x + 18, yy, UiKit.TEXT);
            ctx.drawTextWithShadow(textRenderer, "+" + line.coins(), x + w - 58, yy, UiKit.AMBER);
            yy += 14;
        }
        for (String mod : stats.modifiers()) {
            ctx.drawTextWithShadow(textRenderer, mod, x + 18, yy, UiKit.DIM);
            yy += 12;
        }
        yy = Math.min(y + h - 36, yy + 8);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ИТОГО +" + stats.total()), width / 2, yy, UiKit.AMBER);
        ctx.drawCenteredTextWithShadow(textRenderer,
                Text.literal("Баланс: " + stats.balance() + " ⛃  ·  ESC — закрыть"), width / 2, y + h - 18, UiKit.TEXT);
        super.render(ctx, mx, my, delta);
    }
}
