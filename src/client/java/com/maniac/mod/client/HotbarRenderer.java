package com.maniac.mod.client;

import com.maniac.mod.client.UiKit.Rect;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;

import java.util.Random;

import static com.maniac.mod.client.UiKit.*;

/** The nine-slot tray that replaces the vanilla hotbar: iron plate, bolted end caps and octagonal sockets. */
public final class HotbarRenderer {
    static final int CELLS = 180, HEIGHT = 22;
    private static final int[] SPECK = new int[80 * 3];

    static {
        Random r = new Random(7);
        for (int i = 0; i < 80; i++) {
            SPECK[i * 3] = 8 + r.nextInt(190);
            SPECK[i * 3 + 1] = 2 + r.nextInt(18);
            SPECK[i * 3 + 2] = r.nextBoolean() ? 0x16FFFFFF : 0x1C000000;
        }
    }

    private HotbarRenderer() {}

    static boolean hasItems(MinecraftClient mc) {
        if (mc.player == null) return false;
        PlayerInventory inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) if (!inv.getStack(i).isEmpty()) return true;
        return false;
    }

    /** Draws the tray with its bottom edge {@code bottomMargin} above the screen bottom. */
    static Rect draw(DrawContext ctx, TextRenderer tr, MinecraftClient mc, int sw, int sh, int trayW, int bottomMargin) {
        return tray(ctx, tr, mc, sw / 2 - trayW / 2, sh - bottomMargin - HEIGHT, trayW,
                mc.player.getInventory().selectedSlot);
    }

    static Rect tray(DrawContext ctx, TextRenderer tr, MinecraftClient mc, int x, int y, int trayW, int sel) {
        int cap = (trayW - CELLS) / 2;
        ctx.fill(x + 2, y + HEIGHT, x + trayW + 1, y + HEIGHT + 2, 0x55000000);
        for (int r = 0; r < HEIGHT; r++) ctx.fill(x, y + r, x + trayW, y + r + 1, mix(0xFF3C3D43, 0xFF232428, r / (float) (HEIGHT - 1)));
        for (int i = 0; i < SPECK.length; i += 3) {
            int dx = SPECK[i];
            if (dx < trayW - 1) ctx.fill(x + dx, y + SPECK[i + 1], x + dx + 1, y + SPECK[i + 1] + 1, SPECK[i + 2]);
        }
        for (int k = 0; k < 7; k++) {
            int sx = x + cap + 10 + k * 25, sy = y + 4 + (k * 7) % 13;
            for (int j = 0; j < 3; j++) ctx.fill(sx + j, sy + j / 2, sx + j + 1, sy + j / 2 + 1, k % 2 == 0 ? 0x30FFFFFF : 0x38000000);
        }
        frame(ctx, x, y, trayW, HEIGHT, 0xFF0A0A0C);
        ctx.fill(x + 1, y + 1, x + trayW - 1, y + 2, 0x33FFFFFF);
        ctx.fill(x + 1, y + 1, x + 2, y + HEIGHT - 1, 0x22FFFFFF);
        ctx.fill(x + 1, y + HEIGHT - 2, x + trayW - 1, y + HEIGHT - 1, 0x44000000);
        ctx.fill(x + trayW - 2, y + 1, x + trayW - 1, y + HEIGHT - 1, 0x33000000);
        for (int c = 0; c < 2; c++) {
            int ox = c == 0 ? x : x + trayW - cap;
            for (int r = 0; r < HEIGHT; r++) ctx.fill(ox, y + r, ox + cap, y + r + 1, mix(0xFF55585F, 0xFF35363B, r / (float) (HEIGHT - 1)));
            frame(ctx, ox, y, cap, HEIGHT, 0xFF0A0A0C);
            ctx.fill(ox + 1, y + 1, ox + cap - 1, y + 2, 0x55FFFFFF);
            bolt(ctx, ox + 2, y + 3, 0xFF8E9098);
            bolt(ctx, ox + 2, y + 16, 0xFF8E9098);
            for (int k = 0; k < 3; k++) ctx.fill(ox + 3, y + 9 + k * 2, ox + 4, y + 10 + k * 2, 0xFF17181B);
        }
        int x0 = x + cap;
        for (int i = 0; i < 9; i++) socket(ctx, x0 + i * 20, y + 1, i == sel);
        for (int i = 1; i < 9; i++) {
            int dx = x0 + i * 20;
            ctx.fill(dx - 1, y + 2, dx, y + 3, 0xFF7A7C84);
            ctx.fill(dx, y + 2, dx + 1, y + 3, 0xFF4A4B50);
            ctx.fill(dx - 1, y + 19, dx, y + 20, 0xFF2A2B2F);
            ctx.fill(dx, y + 19, dx + 1, y + 20, 0xFF1B1C20);
            bolt(ctx, dx - 1, y + 9, 0xFF8E9098);
        }
        for (int i = 0; i < 9; i++) {
            ItemStack st = mc.player.getInventory().getStack(i);
            if (st.isEmpty()) continue;
            int ix = x0 + i * 20 + 2, iy = y + 3;
            ctx.drawItem(st, ix, iy);
            ctx.drawStackOverlay(tr, st, ix, iy);
            int percent = com.maniac.mod.game.Items.percent(st);
            if (percent >= 0) percent(ctx, tr, percent, ix + 8, iy + 12);
        }
        return new Rect(x, y, trayW, HEIGHT);
    }

    private static void percent(DrawContext ctx, TextRenderer tr, int percent, int cx, int y) {
        String s = percent + "%";
        ctx.getMatrices().push();
        ctx.getMatrices().translate(cx, y, 300);
        ctx.getMatrices().scale(0.5f, 0.5f, 1);
        int w = tr.getWidth(s);
        ctx.fill(-w / 2 - 1, -1, w / 2 + 2, 9, 0xD0101114);
        ctx.drawTextWithShadow(tr, s, -w / 2, 0, percent > 50 ? GREEN : percent > 25 ? AMBER : RED);
        ctx.getMatrices().pop();
    }

    /** Octagonal 20x20 socket (corners cut by 3): bezel, recessed floor, inner bevel; the selected one glows teal. */
    static void socket(DrawContext ctx, int cx, int cy, boolean lit) {
        int bezel = lit ? 0xFF4FD6C8 : 0xFF6B6E76;
        int deep = lit ? mix(0xFF1A1B1F, 0xFF4A4E58, 0.45f) : 0xFF1A1B1F;
        for (int r = 0; r < 20; r++) {
            int xl = Math.max(0, Math.max(3 - r, 3 - (19 - r)));
            int xr = 19 - xl;
            if (r == 0 || r == 19) { ctx.fill(cx + xl, cy + r, cx + xr + 1, cy + r + 1, bezel); continue; }
            ctx.fill(cx + xl, cy + r, cx + xl + 1, cy + r + 1, bezel);
            ctx.fill(cx + xr, cy + r, cx + xr + 1, cy + r + 1, bezel);
            ctx.fill(cx + xl + 1, cy + r, cx + xr, cy + r + 1, deep);
        }
        ctx.fill(cx + 3, cy + 1, cx + 17, cy + 3, 0x70000000);
        ctx.fill(cx + 1, cy + 3, cx + 3, cy + 17, 0x70000000);
        ctx.fill(cx + 3, cy + 17, cx + 17, cy + 18, 0x26FFFFFF);
        ctx.fill(cx + 17, cy + 3, cx + 18, cy + 17, 0x1AFFFFFF);
        if (lit) {
            ctx.fill(cx - 1, cy + 9, cx, cy + 11, 0x884FD6C8);
            ctx.fill(cx + 20, cy + 9, cx + 21, cy + 11, 0x884FD6C8);
            ctx.fill(cx + 4, cy - 1, cx + 16, cy, 0x884FD6C8);
            ctx.fill(cx + 4, cy + 20, cx + 16, cy + 21, 0x884FD6C8);
        }
    }
}
