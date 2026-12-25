package com.maniac.mod.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Director's terminal with keyboard entry and an on-screen keypad. */
public final class FactoryTerminalScreen extends Screen {
    private TextFieldWidget input;
    private ButtonWidget confirm;
    private int x, y, w, h;

    public FactoryTerminalScreen() { super(Text.literal("Компьютер директора")); }

    @Override protected void init() {
        w = Math.min(290, width - 12);
        h = Math.min(238, height - 8);
        x = (width - w) / 2;
        y = (height - h) / 2;
        int top = y + 40, keyH = Math.max(12, Math.min(23, (h - 94) / 4));
        int keyW = Math.min(46, (w - 36) / 3), left = width / 2 - (3 * keyW + 8) / 2;
        input = new TextFieldWidget(textRenderer, left, top, 3 * keyW + 8, 20, Text.literal("Код"));
        input.setMaxLength(5);
        input.setTextPredicate(s -> s.matches("[0-9]{0,5}"));
        input.setChangedListener(s -> { if (confirm != null) confirm.active = s.length() == 5; });
        addDrawableChild(input);
        for (int i = 0; i < 9; i++) {
            String digit = Integer.toString(i + 1);
            addDrawableChild(ButtonWidget.builder(Text.literal(digit), b -> append(digit))
                    .dimensions(left + (i % 3) * (keyW + 4), top + 25 + (i / 3) * (keyH + 3), keyW, keyH).build());
        }
        int last = top + 25 + 3 * (keyH + 3);
        addDrawableChild(ButtonWidget.builder(Text.literal("C"), b -> input.setText(""))
                .dimensions(left, last, keyW, keyH).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("0"), b -> append("0"))
                .dimensions(left + keyW + 4, last, keyW, keyH).build());
        confirm = addDrawableChild(ButtonWidget.builder(Text.literal("OK"), b -> submit())
                .dimensions(left + 2 * (keyW + 4), last, keyW, keyH).build());
        confirm.active = false;
        setInitialFocus(input);
    }

    private void append(String digit) {
        if (input.getText().length() < 5) input.setText(input.getText() + digit);
    }

    private void submit() {
        if (input == null || input.getText().length() != 5) return;
        ManiacClient.send("factory_code", input.getText());
        close();
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean shouldPause() { return false; }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        renderBackground(ctx, mx, my, delta);
        UiKit.plate(ctx, x, y, w, h, 1, true);
        ctx.fill(x + 8, y + 8, x + w - 8, y + h - 8, 0xFF102124);
        UiKit.frame(ctx, x + 8, y + 8, w - 16, h - 16, 0xFF39565A);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ТЕРМИНАЛ • ДИРЕКТОР"), width / 2, y + 14, UiKit.TEAL);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Код разрешения"), width / 2, y + 28, UiKit.DIM);
        super.render(ctx, mx, my, delta);
    }
}
