package com.maniac.mod.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Factory director's computer. The code is verified by the server. */
public final class FactoryTerminalScreen extends Screen {
    private TextFieldWidget input;
    private ButtonWidget confirm;
    private int x, y, w, h;

    public FactoryTerminalScreen() {
        super(Text.literal("Компьютер директора"));
    }

    @Override protected void init() {
        w = Math.min(350, width - 16);
        h = Math.min(210, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2;
        int fieldW = Math.min(150, w - 40);
        input = new TextFieldWidget(textRenderer, (width - fieldW) / 2, y + h / 2 - 4,
                fieldW, 22, Text.literal("Код разрешения"));
        input.setMaxLength(5);
        input.setTextPredicate(s -> s.matches("[0-9]{0,5}"));
        input.setChangedListener(s -> { if (confirm != null) confirm.active = s.length() == 5; });
        addDrawableChild(input);
        confirm = addDrawableChild(ButtonWidget.builder(Text.literal("Подтвердить"), b -> submit())
                .dimensions((width - fieldW) / 2, y + h / 2 + 26, fieldW, 20).build());
        confirm.active = false;
        setInitialFocus(input);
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
        ctx.fill(x + 9, y + 9, x + w - 9, y + h - 15, 0xFF101D20);
        UiKit.frame(ctx, x + 9, y + 9, w - 18, h - 24, 0xFF39565A);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("КОМПЬЮТЕР ДИРЕКТОРА"),
                width / 2, y + 23, UiKit.TEAL);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Введите пятизначный код разрешения"),
                width / 2, y + h / 2 - 21, UiKit.TEXT);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("ESC — закрыть"),
                width / 2, y + h - 12, UiKit.DIM);
        super.render(ctx, mx, my, delta);
    }
}
