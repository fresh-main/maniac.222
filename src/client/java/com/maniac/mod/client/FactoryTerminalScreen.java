package com.maniac.mod.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import static com.maniac.mod.client.UiKit.*;

/** Director's terminal with keyboard entry and an on-screen keypad. */
public final class FactoryTerminalScreen extends Screen {
    private static final int W = 200, H = 236, KEY_W = 54, KEY_H = 24, KEYS_X = 15, KEYS_Y = 107;
    private static final String[] KEYS = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "C", "0", "OK"};
    private String code = "";
    private float scale = 1, left, up;

    public FactoryTerminalScreen() { super(Text.literal("Компьютер директора")); }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, width, height, 0xB8101116);
        scale = Math.min(1f, Math.min((width - 8f) / W, (height - 8f) / H));
        left = (width - W * scale) / 2;
        up = (height - H * scale) / 2;
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - up) / scale);
        boolean full = code.length() == 5;

        ctx.getMatrices().push();
        ctx.getMatrices().translate(left, up, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        ctx.fill(0, 0, W, H, 0xFF232327);
        frame(ctx, 0, 0, W, H, EDGE_OUT);
        frame(ctx, 1, 1, W - 2, H - 2, EDGE_IN);
        ctx.fill(9, 5, W - 9, 7, RUST);
        text(ctx, textRenderer, "КОМПЬЮТЕР ДИРЕКТОРА", 10, 13, TEXT);
        ctx.fill(W - 16, 14, W - 10, 20, full ? GREEN : AMBER);

        framed(ctx, textRenderer, 8, 26, 184, 74, "ДОСТУП ЗАПРЕЩЁН", 0xFF465762);
        ctx.fill(12, 40, 188, 96, 0xFF0C1F1C);
        for (int y = 42; y < 96; y += 3) ctx.fill(12, y, 188, y + 1, 0x14000000);
        text(ctx, textRenderer, "> Код разрешения", 17, 45, TEAL);
        for (int i = 0; i < 5; i++) {
            int x = 24 + i * 31;
            inset(ctx, x, 58, 27, 28);
            frame(ctx, x, 58, 27, 28, full ? GREEN : i == code.length() ? TEAL : EDGE_IN);
            if (i < code.length()) {
                ctx.getMatrices().push();
                ctx.getMatrices().translate(x + 8, 65, 0);
                ctx.getMatrices().scale(2, 2, 1);
                text(ctx, textRenderer, code.substring(i, i + 1), 0, 0, full ? GREEN : TEXT);
                ctx.getMatrices().pop();
            } else if (i == code.length() && System.currentTimeMillis() / 400 % 2 == 0) {
                ctx.fill(x + 8, 78, x + 19, 80, TEAL);
            }
        }

        for (int i = 0; i < KEYS.length; i++) {
            int x = KEYS_X + (i % 3) * (KEY_W + 4), y = KEYS_Y + (i / 3) * (KEY_H + 4);
            boolean enabled = i != 11 || full;
            boolean hover = enabled && keyAt(mx, my) == i;
            ctx.fill(x, y, x + KEY_W, y + KEY_H, hover ? 0xFF55545A : 0xFF3A393F);
            frame(ctx, x, y, KEY_W, KEY_H, hover ? TEAL : EDGE_OUT);
            ctx.fill(x + 1, y + 1, x + KEY_W - 1, y + 2, 0x30FFFFFF);
            int color = i == 9 ? RED : i == 11 ? (full ? GREEN : DIM) : TEXT;
            text(ctx, textRenderer, KEYS[i], x + (KEY_W - textRenderer.getWidth(KEYS[i])) / 2, y + 8, color);
        }
        String hint = "Enter — ввод   Esc — выход";
        text(ctx, textRenderer, hint, (W - textRenderer.getWidth(hint)) / 2, 222, DIM);
        ctx.getMatrices().pop();
    }

    private int keyAt(int x, int y) {
        for (int i = 0; i < KEYS.length; i++) {
            int kx = KEYS_X + (i % 3) * (KEY_W + 4), ky = KEYS_Y + (i / 3) * (KEY_H + 4);
            if (x >= kx && x < kx + KEY_W && y >= ky && y < ky + KEY_H) return i;
        }
        return -1;
    }

    private void append(char digit) {
        if (code.length() < 5) code += digit;
    }

    private void submit() {
        if (code.length() != 5) return;
        ManiacClient.send("factory_code", code);
        close();
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int key = button == 0 ? keyAt((int) ((mouseX - left) / scale), (int) ((mouseY - up) / scale)) : -1;
        if (key < 0) return super.mouseClicked(mouseX, mouseY, button);
        if (key == 9) code = "";
        else if (key == 11) submit();
        else append(KEYS[key].charAt(0));
        return true;
    }

    @Override public boolean charTyped(char chr, int modifiers) {
        if (chr < '0' || chr > '9') return false;
        append(chr);
        return true;
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!code.isEmpty()) code = code.substring(0, code.length() - 1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean shouldPause() { return false; }
}
