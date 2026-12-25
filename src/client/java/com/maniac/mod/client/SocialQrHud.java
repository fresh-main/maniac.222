package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Displays the link and its QR bitmap without requiring the chat screen. */
public final class SocialQrHud {
    private record Link(String title, String url, String texture) {}
    private static Link current;
    private static long expires;

    public static void show(String name) {
        current = switch (name) {
            case "tg" -> new Link("Telegram", "https://t.me/leonfreshmain", "qr_tg");
            case "mc_inside" -> new Link("Minecraft Inside", "https://minecraft-inside.ru/user/Fresh__main", "qr_mc_inside");
            case "youtube" -> new Link("YouTube", "https://www.youtube.com/@Freshmain_oficial", "qr_youtube");
            default -> null;
        };
        expires = System.currentTimeMillis() + 20000;
    }

    public static void clear() { current = null; expires = 0; }

    public static boolean visible() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return MenuModes.allowed() && current != null && System.currentTimeMillis() < expires && !mc.options.hudHidden
                && mc.player != null && (mc.currentScreen == null || mc.currentScreen instanceof net.minecraft.client.gui.screen.ChatScreen);
    }

    private static int width() {
        return Math.min(240, Math.max(100, MinecraftClient.getInstance().getWindow().getScaledWidth() / 2 - 16));
    }
    private static int height() {
        if (current == null) return 0;
        var tr = MinecraftClient.getInstance().textRenderer;
        return 12 + 12 + tr.wrapLines(Text.literal(current.url()), width() - 12).size() * 10 + 4 + 82 + 6;
    }
    public static boolean inLeftColumn() {
        int top = HudState.roleTop >= 0 ? HudState.roleTop : MinecraftClient.getInstance().getWindow().getScaledHeight() - 12;
        return visible() && top >= height() + 46;
    }
    public static int top(int screenHeight) {
        int bottom = HudState.roleTop >= 0 ? HudState.roleTop : screenHeight - 12;
        return Math.max(4, bottom - 6 - height());
    }
    public static int rightBottom() {
        return visible() && !inLeftColumn() ? 42 + height() + 6 : 0;
    }

    public static void render(DrawContext ctx, RenderTickCounter tick) {
        if (!visible()) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        int width = width();
        var lines = mc.textRenderer.wrapLines(Text.literal(current.url()), width - 12);
        int height = height();
        int x = inLeftColumn() ? 8 : ctx.getScaledWindowWidth() - width - 8;
        int y = inLeftColumn() ? top(ctx.getScaledWindowHeight()) : 42;
        ctx.fill(x, y, x + width, y + height, 0xE51A1D27);
        ctx.fill(x, y, x + width, y + 2, 0xFF71C7E8);
        ctx.drawText(mc.textRenderer, current.title(), x + 6, y + 6, 0xFFFFFFFF, false);
        int lineY = y + 18;
        for (var line : lines) {
            ctx.drawText(mc.textRenderer, line, x + 6, lineY, 0xFFBDE6FF, false);
            lineY += 10;
        }
        ctx.drawTexture(RenderLayer::getGuiTextured,
                Identifier.of("maniac", "textures/font/" + current.texture() + ".png"),
                x + 6, lineY + 4, 0f, 0f, 82, 82, 82, 82);
    }
}
