package com.maniac.mod.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import static com.maniac.mod.client.UiKit.*;

/** Player dossier and the nine usable inventory slots. */
public final class PlayerInventoryScreen extends Screen {
    private int x, y, w, h, slotX, slotY, chosen = -1;

    public PlayerInventoryScreen() { super(Text.literal("Инвентарь")); }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || !MenuModes.allowed()) { close(); return; }
        ctx.fill(0, 0, width, height, 0xB8101116);
        w = Math.min(370, width - 12);
        h = Math.min(218, height - 12);
        x = (width - w) / 2;
        y = (height - h) / 2;

        // An opaque surface keeps the world and other UI out of the dossier.
        ctx.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x66000000);
        ctx.fill(x, y, x + w, y + h, 0xFF232327);
        frame(ctx, x, y, w, h, EDGE_OUT);
        frame(ctx, x + 1, y + 1, w - 2, h - 2, EDGE_IN);
        rivet(ctx, x + 4, y + 4, 1);
        rivet(ctx, x + w - 6, y + 4, 1);
        ctx.fill(x + 9, y + 5, x + w - 9, y + 7, RUST);
        text(ctx, textRenderer, "ИНВЕНТАРЬ", x + 10, y + 11, TEXT);
        textRight(ctx, textRenderer, "E / ESC", x + w - 10, y + 11, DIM);
        ctx.fill(x + 9, y + 24, x + w - 9, y + 25, EDGE_IN);

        int top = y + 30, trayTop = y + h - 39;
        int cardH = Math.max(20, trayTop - top - 5);
        int previewW = Math.min(112, Math.max(48, (w - 30) / 3));
        int previewX = x + 9;
        framed(ctx, textRenderer, previewX, top, previewW, cardH, "ПЕРСОНАЖ", 0xFF465762);
        int entityTop = top + 15, entityBottom = top + cardH - 4;
        if (entityBottom > entityTop + 12) {
            int size = Math.max(8, Math.min(54, (entityBottom - entityTop) / 2));
            InventoryScreen.drawEntity(ctx, previewX + 4, entityTop, previewX + previewW - 4,
                    entityBottom, size, 0.0625f, mouseX, mouseY, mc.player);
        }

        int sx = previewX + previewW + 5, right = x + w - 9;
        int sw = right - sx;
        framed(ctx, textRenderer, sx, top, sw, cardH, "ДАННЫЕ ИГРОКА", 0xFF465762);
        int left = sx + 7, end = right - 7, lineW = end - left;
        var hud = HudState.hud;
        String role = hud != null && hud.role() > 0 && hud.role() < HudRenderer.ROLE.length
                ? HudRenderer.ROLE[hud.role()] : mc.player.isSpectator() ? "Спектатор" : "Игрок";
        textFit(ctx, textRenderer, mc.player.getName().getString(), left, top + 16, lineW, TEXT);
        textFit(ctx, textRenderer, role, left, top + 27, lineW, TEAL);
        int row = top + 41;
        if (row + 10 <= top + cardH) {
            inset(ctx, left - 3, row - 1, lineW + 6, 12);
            text(ctx, textRenderer, "Баланс", left, row, DIM);
            textRight(ctx, textRenderer, HudState.coins < 0 ? "—" : Integer.toString(HudState.coins), end, row, AMBER);
            row += 16;
        }
        if (row + 14 <= top + cardH) {
            float hp = mc.player.getHealth(), max = mc.player.getMaxHealth();
            text(ctx, textRenderer, "Здоровье", left, row, DIM);
            textRight(ctx, textRenderer, HudRenderer.fmt(hp) + " / " + HudRenderer.fmt(max), end, row, TEXT);
            bar(ctx, left, row + 10, lineW, 4, max > 0 ? hp / max : 0, RED);
            row += 20;
        }
        if (hud != null && hud.maxStamina() > 0 && row + 14 <= top + cardH) {
            text(ctx, textRenderer, "Выносливость", left, row, DIM);
            textRight(ctx, textRenderer, hud.stamina() + " / " + hud.maxStamina(), end, row, TEXT);
            bar(ctx, left, row + 10, lineW, 4, (float) hud.stamina() / hud.maxStamina(), TEAL);
            row += 20;
        }
        if (hud != null && hud.capacity() > 0 && row + 10 <= top + cardH) {
            text(ctx, textRenderer, "Вес", left, row, DIM);
            textRight(ctx, textRenderer, hud.carry() + " / " + hud.capacity(), end, row, TEXT);
        }

        text(ctx, textRenderer, "ПРЕДМЕТЫ", x + 10, trayTop + 2, DIM);
        int trayY = y + h - HotbarRenderer.HEIGHT - 5;
        HotbarRenderer.draw(ctx, textRenderer, mc, width, trayY + HotbarRenderer.HEIGHT + 5, 192, 5);
        slotX = width / 2 - HotbarRenderer.CELLS / 2;
        slotY = trayY + 1;
        int hovered = slotAt(mouseX, mouseY);
        if (chosen >= 0) frame(ctx, slotX + chosen * 20, slotY, 20, 20, AMBER);
        if (hovered >= 0 && hovered != chosen) frame(ctx, slotX + hovered * 20, slotY, 20, 20, TEAL);
        if (hovered >= 0) {
            ItemStack stack = mc.player.getInventory().getStack(hovered);
            if (!stack.isEmpty()) ctx.drawItemTooltip(textRenderer, stack, mouseX, mouseY);
        }
    }

    private int slotAt(double mouseX, double mouseY) {
        if (mouseX < slotX || mouseX >= slotX + 180 || mouseY < slotY || mouseY >= slotY + 20) return -1;
        return (int) (mouseX - slotX) / 20;
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var mc = MinecraftClient.getInstance();
        int index = slotAt(mouseX, mouseY);
        if (button != 0 || index < 0 || mc.player == null || mc.interactionManager == null
                || mc.player.isSpectator()) {
            chosen = -1;
            return super.mouseClicked(mouseX, mouseY, button);
        }
        if (chosen < 0) chosen = index;
        else {
            if (chosen != index) mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId,
                    36 + index, chosen, SlotActionType.SWAP, mc.player);
            chosen = -1;
        }
        return true;
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (client != null && client.options.inventoryKey.matchesKey(keyCode, scanCode)) { close(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean shouldPause() { return false; }
}