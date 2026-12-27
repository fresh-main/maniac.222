package com.maniac.mod.client;

import com.maniac.mod.game.Items;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.List;

import static com.maniac.mod.client.UiKit.*;

/** Player dossier: match state or shop progress, plus the nine usable inventory slots. */
public final class PlayerInventoryScreen extends Screen {
    private static final int W = 430, H = 262, TOP = 28, CARD = 162, SLOT_Y = 207, SLOT_X = 22, STEP = 43;
    private static final int HEADER = 0xFF465762;
    private int chosen = -1, viewed = -1;
    private float scale = 1, left, up;

    public PlayerInventoryScreen() { super(Text.literal("Инвентарь")); }

    @Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || !MenuModes.allowed()) { close(); return; }
        ctx.fill(0, 0, width, height, 0xB8101116);
        scale = Math.min(1f, Math.min((width - 8f) / W, (height - 8f) / H));
        left = (width - W * scale) / 2;
        up = (height - H * scale) / 2;
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - up) / scale);
        boolean match = HudState.inMatch();

        ctx.getMatrices().push();
        ctx.getMatrices().translate(left, up, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        ctx.fill(0, 0, W, H, 0xFF232327);
        frame(ctx, 0, 0, W, H, EDGE_OUT);
        frame(ctx, 1, 1, W - 2, H - 2, EDGE_IN);
        ctx.fill(9, 5, W - 9, 7, RUST);
        header(ctx, match);
        person(ctx, mc, match);
        if (match) {
            state(ctx, mc);
            item(ctx, mc);
        } else {
            upgrades(ctx);
            nextRound(ctx);
        }
        int hovered = slotAt(mx, my);
        slots(ctx, mc, hovered);
        ctx.getMatrices().pop();

        InventoryScreen.drawEntity(ctx, screenX(12), screenY(TOP + 16), screenX(74), screenY(TOP + 128),
                Math.max(8, Math.round(46 * scale)), 0.0625f, mouseX, mouseY, mc.player);
        if (hovered >= 0) {
            ItemStack stack = mc.player.getInventory().getStack(hovered);
            if (!stack.isEmpty()) ctx.drawItemTooltip(textRenderer, stack, mouseX, mouseY);
        }
    }

    private int screenX(int x) { return Math.round(left + x * scale); }
    private int screenY(int y) { return Math.round(up + y * scale); }

    private void header(DrawContext ctx, boolean match) {
        text(ctx, textRenderer, "ИНВЕНТАРЬ", 10, 13, TEXT);
        var hud = HudState.hud;
        String sub = "ЛОББИ";
        if (match) {
            sub = "РАУНД";
            if (hud.timeLeft() >= 0) sub += " · " + clock(hud.timeLeft() / 20);
            int from = 76 + textRenderer.getWidth(sub) + 8;
            int to = W - 62 - textRenderer.getWidth(HudState.coins + " ⛃");
            textFit(ctx, textRenderer, "Живы " + hud.alive() + "  Сбежали " + hud.escaped() + "  Погибли " + hud.dead(),
                    from, 13, to - from, DIM);
        }
        text(ctx, textRenderer, sub, 76, 13, TEAL);
        textRight(ctx, textRenderer, HudState.coins < 0 ? "" : HudState.coins + " ⛃", W - 56, 13, AMBER);
        textRight(ctx, textRenderer, "E / ESC", W - 10, 13, DIM);
    }

    private void person(DrawContext ctx, MinecraftClient mc, boolean match) {
        framed(ctx, textRenderer, 8, TOP, 74, CARD, "ПЕРСОНАЖ", HEADER);
        textFit(ctx, textRenderer, mc.player.getName().getString(), 13, TOP + 133, 64, TEXT);
        int role = match ? HudState.hud.role() : 0;
        boolean known = role > 0 && role < HudRenderer.ROLE.length;
        ctx.fill(13, TOP + 145, 77, TOP + 157, known ? HudRenderer.ROLE_HEAD[role] : HEADER);
        String label = known ? HudRenderer.ROLE[role] : "В ЛОББИ";
        ctx.drawText(textRenderer, label, 45 - textRenderer.getWidth(label) / 2, TOP + 147, 0xFFFFFFFF, false);
    }

    private void state(DrawContext ctx, MinecraftClient mc) {
        framed(ctx, textRenderer, 86, TOP, 154, CARD, "СОСТОЯНИЕ", HEADER);
        var hud = HudState.hud;
        int x = 93, w = 140, y = TOP + 14;
        float hp = mc.player.getHealth(), max = mc.player.getMaxHealth();
        meter(ctx, x, y, w, "Здоровье", HudRenderer.fmt(hp) + " / " + HudRenderer.fmt(max), hp / max, RED);
        if (hud.maxStamina() > 0) meter(ctx, x, y + 19, w, "Выносливость", hud.stamina() + " / " + hud.maxStamina(),
                (float) hud.stamina() / hud.maxStamina(), TEAL);
        if (hud.capacity() > 0) meter(ctx, x, y + 38, w, "Вес", hud.carry() + " / " + hud.capacity(),
                (float) hud.carry() / hud.capacity(), AMBER);
        ctx.fill(x, TOP + 73, x + w, TOP + 74, EDGE_IN);
        text(ctx, textRenderer, "ТВОИ ПРОКАЧКИ", x, TOP + 78, DIM);
        int[] u = HudState.upgrades;
        if (u == null || (hud.role() != 1 && hud.role() != 2)) {
            text(ctx, textRenderer, "Нет", x, TOP + 92, DIM);
            return;
        }
        int first = hud.role() == 2 ? 3 : 0;
        for (int i = 0; i < 3; i++) upgrade(ctx, x, TOP + 90 + i * 23, w, first + i, u[first + i]);
    }

    private void meter(DrawContext ctx, int x, int y, int w, String name, String value, float f, int color) {
        text(ctx, textRenderer, name, x, y, DIM);
        textRight(ctx, textRenderer, value, x + w, y, TEXT);
        segBar(ctx, x, y + 10, w, 5, f, color);
    }

    private void upgrades(DrawContext ctx) {
        framed(ctx, textRenderer, 86, TOP, 218, CARD, "ПРОКАЧКИ", HEADER);
        text(ctx, textRenderer, "ВЫЖИВШИЙ", 92, TOP + 15, GREEN);
        text(ctx, textRenderer, "МАНЬЯК", 194, TOP + 15, RED);
        ctx.fill(189, TOP + 15, 190, TOP + 137, EDGE_IN);
        int[] u = HudState.upgrades;
        if (u == null) return;
        for (int i = 0; i < 3; i++) {
            upgrade(ctx, 91, TOP + 31 + i * 36, 96, i, u[i]);
            upgrade(ctx, 194, TOP + 31 + i * 36, 106, i + 3, u[i + 3]);
        }
        textFit(ctx, textRenderer, "Покупаются в магазине и не сгорают", 92, TOP + 147, 206, DIM);
    }

    private void upgrade(DrawContext ctx, int x, int y, int w, int id, int level) {
        String[] names = {"Выносливость", "Спринт", "Инстинкт", "Адреналин", "Неудержимость", "Мастер ловушек"};
        int[] max = {5, 4, 7, 3, 3, 3};
        int lv = Math.max(0, Math.min(max[id], level));
        String count = lv + "/" + max[id];
        textFit(ctx, textRenderer, names[id], x, y, w - textRenderer.getWidth(count) - 3, TEXT);
        textRight(ctx, textRenderer, count, x + w, y, lv > 0 ? AMBER : DIM);
        for (int k = 0; k < max[id]; k++)
            ctx.fill(x + k * w / max[id], y + 9, x + (k + 1) * w / max[id] - 1, y + 12,
                    k < lv ? (id < 3 ? GREEN : RED) : CELL);
        textFit(ctx, textRenderer, lv == 0 ? "не куплено" : effect(id, lv), x, y + 13, w, lv > 0 ? TEAL : DIM);
    }

    private static String effect(int id, int lv) {
        return switch (id) {
            case 0 -> "+" + lv * 6 + "% реген";
            case 1 -> "+" + new String[]{"0", "1,2", "2,3", "3,5", "4,6"}[lv] + "% скорость";
            case 2 -> lv + "% уклонение";
            case 3 -> "+" + lv * 3 + "% скорость";
            case 4 -> "оглушение −" + new String[]{"0", "0,5", "1", "1,5"}[lv] + " с";
            default -> "перезарядка −" + lv * 5 + " с";
        };
    }

    private void nextRound(DrawContext ctx) {
        framed(ctx, textRenderer, 308, TOP, 114, CARD, "СЛЕДУЮЩИЙ РАУНД", RUST);
        int[] u = HudState.upgrades;
        if (u != null) {
            text(ctx, textRenderer, "ВЫЖИВШЕМУ", 314, TOP + 15, GREEN);
            bought(ctx, TOP + 25, "Граната", u[6], 2);
            bought(ctx, TOP + 39, "Кусачки", u[7], 2);
            bought(ctx, TOP + 53, "Монтировка", u[8], 1);
            text(ctx, textRenderer, "МАНЬЯКУ", 314, TOP + 71, RED);
            bought(ctx, TOP + 81, "Растяжка", u[9], 2);
            bought(ctx, TOP + 95, "Капкан", u[10], 1);
        }
        var lobby = HudState.lobby;
        if (lobby == null) return;
        inset(ctx, 312, TOP + 119, 106, 38);
        info(ctx, TOP + 122, "Карта", lobby.location().equals("camp") ? "Лагерь" : "Фабрика");
        info(ctx, TOP + 134, "Игроков", lobby.players() + " / " + lobby.capacity());
        if (lobby.countdown() >= 0) info(ctx, TOP + 146, "Старт через", clock(lobby.countdown() / 20));
    }

    private void bought(DrawContext ctx, int y, String name, int have, int max) {
        inset(ctx, 312, y, 106, 12);
        text(ctx, textRenderer, name, 316, y + 2, have > 0 ? TEXT : DIM);
        textRight(ctx, textRenderer, have + "/" + max, 414, y + 2, have > 0 ? AMBER : DIM);
    }

    private void info(DrawContext ctx, int y, String name, String value) {
        text(ctx, textRenderer, name, 316, y, DIM);
        textRight(ctx, textRenderer, value, 414, y, TEXT);
    }

    private void item(DrawContext ctx, MinecraftClient mc) {
        framed(ctx, textRenderer, 244, TOP, 178, CARD, "ВЫБРАННЫЙ ПРЕДМЕТ", RUST);
        ItemStack stack = viewed < 0 ? ItemStack.EMPTY : mc.player.getInventory().getStack(viewed);
        if (stack.isEmpty()) {
            String a = "Ничего не выбрано", b = "Нажмите на предмет";
            text(ctx, textRenderer, a, 333 - textRenderer.getWidth(a) / 2, TOP + 70, DIM);
            text(ctx, textRenderer, b, 333 - textRenderer.getWidth(b) / 2, TOP + 84, DIM);
            return;
        }
        ctx.fill(250, TOP + 16, 294, TOP + 60, CELL);
        frame(ctx, 250, TOP + 16, 44, 44, AMBER);
        ctx.getMatrices().push();
        ctx.getMatrices().translate(252, TOP + 18, 0);
        ctx.getMatrices().scale(2.5f, 2.5f, 1);
        ctx.drawItem(stack, 0, 0);
        ctx.getMatrices().pop();

        int y = TOP + 18;
        List<OrderedText> name = textRenderer.wrapLines(stack.getName(), 116);
        for (int i = 0; i < Math.min(2, name.size()); i++, y += 10)
            ctx.drawTextWithShadow(textRenderer, name.get(i), 300, y, TEXT);
        text(ctx, textRenderer, "Ячейка " + (viewed + 1), 300, y + 2, DIM);
        int weight = Items.weight(stack);
        text(ctx, textRenderer, weight > 0 ? "Вес: " + weight : "Без веса", 300, y + 12, TEXT);

        y = TOP + 68;
        var data = Items.data(stack);
        if (data.contains("dur")) {
            charges(ctx, y, "Прочность", data.getInt("dur"), 4);
            y += 24;
            ctx.fill(250, y, 416, y + 1, EDGE_IN);
            text(ctx, textRenderer, "ПРИМЕНЕНИЕ", 250, y + 5, DIM);
            use(ctx, y + 18, "Оглушить маньяка", "−1");
            use(ctx, y + 30, "Снять доски с двери", "−2");
            use(ctx, y + 42, "Разобрать подъёмник", "−2");
            return;
        }
        if (data.contains("uses")) {
            int uses = data.getInt("uses");
            charges(ctx, y, "Использований", uses, data.contains("max") ? data.getInt("max") : uses);
            y += 24;
        }
        var lore = stack.get(DataComponentTypes.LORE);
        if (lore == null || lore.lines().isEmpty()) return;
        ctx.fill(250, y, 416, y + 1, EDGE_IN);
        text(ctx, textRenderer, "ОПИСАНИЕ", 250, y + 5, DIM);
        y += 18;
        for (Text line : lore.lines()) {
            String s = line.getString();
            if (s.startsWith("Использований") || s.equals("Одноразовый")) continue;
            for (OrderedText part : textRenderer.wrapLines(line, 166)) {
                if (y > TOP + CARD - 12) return;
                ctx.drawTextWithShadow(textRenderer, part, 250, y, TEXT);
                y += 10;
            }
        }
    }

    private void charges(DrawContext ctx, int y, String name, int have, int max) {
        text(ctx, textRenderer, name, 250, y, DIM);
        textRight(ctx, textRenderer, have + " / " + max, 416, y, TEXT);
        for (int k = 0; k < max; k++)
            ctx.fill(250 + k * 166 / max, y + 11, 250 + (k + 1) * 166 / max - 2, y + 17, k < have ? GREEN : CELL);
    }

    private void use(DrawContext ctx, int y, String name, String cost) {
        text(ctx, textRenderer, name, 250, y, TEXT);
        textRight(ctx, textRenderer, cost, 416, y, AMBER);
    }

    private void slots(DrawContext ctx, MinecraftClient mc, int hovered) {
        int used = 0;
        for (int i = 0; i < 9; i++) if (!mc.player.getInventory().getStack(i).isEmpty()) used++;
        text(ctx, textRenderer, "ПРЕДМЕТЫ", 10, 196, DIM);
        textRight(ctx, textRenderer, used == 0 ? "Пусто" : "Занято " + used + " из 9", W - 10, 196, DIM);
        for (int i = 0; i < 9; i++) {
            int x = SLOT_X + i * STEP;
            ctx.fill(x, SLOT_Y, x + 41, SLOT_Y + 40, CELL);
            frame(ctx, x, SLOT_Y, 41, 40, i == chosen ? AMBER : i == hovered ? TEAL : EDGE_IN);
            text(ctx, textRenderer, Integer.toString(i + 1), x + 3, SLOT_Y + 3, DIM);
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty()) continue;
            ctx.getMatrices().push();
            ctx.getMatrices().translate(x + 9, SLOT_Y + 8, 0);
            ctx.getMatrices().scale(1.5f, 1.5f, 1);
            ctx.drawItem(stack, 0, 0);
            ctx.drawStackOverlay(textRenderer, stack, 0, 0);
            ctx.getMatrices().pop();
            int weight = Items.weight(stack);
            if (weight > 0) {
                ctx.getMatrices().push();
                ctx.getMatrices().translate(0, 0, 300);
                textRight(ctx, textRenderer, Integer.toString(weight), x + 38, SLOT_Y + 3, AMBER);
                ctx.getMatrices().pop();
            }
            var data = Items.data(stack);
            if (data.contains("dur")) bar(ctx, x + 4, SLOT_Y + 35, 33, 2, data.getInt("dur") / 4f, GREEN);
        }
    }

    private static String clock(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private int slotAt(double x, double y) {
        if (x < SLOT_X || x >= SLOT_X + 9 * STEP || y < SLOT_Y || y >= SLOT_Y + 40) return -1;
        return (int) (x - SLOT_X) / STEP;
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var mc = MinecraftClient.getInstance();
        int index = slotAt((mouseX - left) / scale, (mouseY - up) / scale);
        if (button != 0 || index < 0 || mc.player == null || mc.interactionManager == null) {
            chosen = -1;
            return super.mouseClicked(mouseX, mouseY, button);
        }
        viewed = index;
        if (mc.player.isSpectator()) return true;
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
