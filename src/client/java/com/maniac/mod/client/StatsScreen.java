package com.maniac.mod.client;

import com.maniac.mod.net.Net;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;

import static com.maniac.mod.client.UiKit.*;

/** Non-pausing animated round summary. */
public final class StatsScreen extends Screen {
    private static final int W = 430, H = 262, HEADER = 0xFF465762;
    private final Net.Stats stats;
    private final long opened = System.currentTimeMillis();
    private boolean lobbySeen;
    private OtherClientPlayerEntity doll;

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
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        var mc = MinecraftClient.getInstance();
        long time = System.currentTimeMillis() - opened;
        ctx.fill(0, 0, width, height, 0xB8101116);
        float scale = Math.min(1f, Math.min((width - 8f) / W, (height - 8f) / H));
        float left = (width - W * scale) / 2, up = (height - H * scale) / 2;
        boolean maniac = stats.role().trim().equals("МАНЬЯК");
        boolean won = maniac == stats.maniacWon();

        ctx.getMatrices().push();
        ctx.getMatrices().translate(left, up, 0);
        ctx.getMatrices().scale(scale, scale, 1);
        ctx.fill(0, 0, W, H, 0xFF232327);
        frame(ctx, 0, 0, W, H, EDGE_OUT);
        frame(ctx, 1, 1, W - 2, H - 2, EDGE_IN);
        ctx.fill(9, 5, W - 9, 7, RUST);
        banner(ctx, time, won);

        framed(ctx, textRenderer, 8, 52, 74, 162, "ПЕРСОНАЖ", HEADER);
        inset(ctx, 17, 180, 56, 6);
        if (mc.player != null) textFit(ctx, textRenderer, mc.player.getName().getString(), 13, 190, 64, TEXT);
        ctx.fill(13, 201, 77, 211, maniac ? RUST : 0xFF2E9E57);
        ctx.drawText(textRenderer, stats.role(), 45 - textRenderer.getWidth(stats.role()) / 2, 202, 0xFFFFFFFF, false);

        earnings(ctx, time);
        team(ctx, maniac);
        goal(ctx, time);
        modifiers(ctx);
        textRight(ctx, textRenderer, "ESC", W - 10, 248, DIM);
        ctx.getMatrices().pop();

        if (mc.player != null && mc.world != null) {
            boolean sad = !won || stats.team().contains("0" + mc.player.getName().getString());
            int hop = !sad && time % 1200 < 300 ? (int) (Math.sin((time % 1200) / 300.0 * Math.PI) * 6) : 0;
            if (doll == null) doll = doll(mc);
            MenuPose.mood = sad ? MenuPose.SAD : MenuPose.JOY;
            InventoryScreen.drawEntity(ctx, Math.round(left + 12 * scale), Math.round(up + (66 - hop) * scale),
                    Math.round(left + 78 * scale), Math.round(up + (180 - hop) * scale),
                    Math.max(8, Math.round(44 * scale)), 0.0625f, mouseX, mouseY, doll);
            MenuPose.mood = 0;
        }
    }

    /** A stand-in wearing the player's skin, so a spectator is still drawn as a whole body. */
    private static OtherClientPlayerEntity doll(MinecraftClient mc) {
        var own = mc.player;
        return new OtherClientPlayerEntity(mc.world, own.getGameProfile()) {
            {
                getDataTracker().set(PLAYER_MODEL_PARTS, own.getDataTracker().get(PLAYER_MODEL_PARTS));
            }

            @Override public boolean isSpectator() { return false; }
            @Override public boolean shouldRenderName() { return false; }
        };
    }

    private void banner(DrawContext ctx, long time, boolean won) {
        int y = 10 - Math.round(4 * (1 - ease(time, 0, 350)));
        int color = won ? GREEN : RED;
        inset(ctx, 8, y, W - 16, 38);
        ctx.fill(8, y + 3, W - 8, y + 35, won ? 0xFF163D2A : 0xFF45191C);
        int shift = (int) (time / 80 % 8);
        for (int x = 8 + shift; x < W - 12; x += 8) {
            ctx.fill(x, y, x + 4, y + 3, color);
            ctx.fill(x, y + 35, x + 4, y + 38, color);
        }
        String title = stats.maniacWon() ? "МАНЬЯК ПОБЕДИЛ" : "ВЫЖИВШИЕ ПОБЕДИЛИ";
        ctx.getMatrices().push();
        ctx.getMatrices().translate(W / 2f - textRenderer.getWidth(title), y + 6, 0);
        ctx.getMatrices().scale(2, 2, 1);
        text(ctx, textRenderer, title, 0, 0, TEXT);
        ctx.getMatrices().pop();
        String sub = stats.outcome() + "  ·  " + String.format("%d:%02d", stats.durationSec() / 60, stats.durationSec() % 60);
        sub = textRenderer.trimToWidth(sub, W - 30);
        text(ctx, textRenderer, sub, (W - textRenderer.getWidth(sub)) / 2, y + 25, DIM);
    }

    private void earnings(DrawContext ctx, long time) {
        framed(ctx, textRenderer, 86, 52, 250, 126, "НАЧИСЛЕНИЯ", HEADER);
        List<Net.StatsLine> lines = stats.lines();
        int n = Math.min(8, lines.size());
        int perRow = n <= 4 ? Math.max(1, n) : (n + 1) / 2;
        boolean small = n > 4;
        int w = Math.min(70, (242 - (perRow - 1) * 3) / perRow);
        int x0 = 211 - (perRow * w + (perRow - 1) * 3) / 2;

        float counted = 0, all = 0;
        for (int i = 0; i < lines.size(); i++) {
            all += lines.get(i).coins();
            counted += lines.get(i).coins() * ease(time, 400 + Math.min(i, 7) * 300, 300);
        }
        String sum = "+" + (all <= 0 ? stats.total() : Math.round(stats.total() * counted / all));
        int sumWidth = 16 + 6 + textRenderer.getWidth(sum) * 2;
        ctx.getMatrices().push();
        ctx.getMatrices().translate(211 - sumWidth / 2, 66, 0);
        ctx.drawItem(new ItemStack(Items.GOLD_NUGGET), 0, 0);
        ctx.getMatrices().translate(22, 0, 0);
        ctx.getMatrices().scale(2, 2, 1);
        text(ctx, textRenderer, sum, 0, 0, AMBER);
        ctx.getMatrices().pop();

        for (int i = 0; i < n; i++) {
            float t = ease(time, 400 + i * 300, 300);
            if (t <= 0) continue;
            boolean rest = i == 7 && lines.size() > 8;
            Net.StatsLine line = lines.get(i);
            String label = rest ? "Ещё " + (lines.size() - 7) : line.label() + (line.count() > 1 ? " ×" + line.count() : "");
            int coins = line.coins();
            if (rest) for (int k = 8; k < lines.size(); k++) coins += lines.get(k).coins();
            int x = x0 + (i % perRow) * (w + 3);
            int h = small ? 40 : 84;
            int y = 88 + (i / perRow) * (h + 3) + Math.round(8 * (1 - t));
            ctx.fill(x, y, x + w, y + h, CELL);
            frame(ctx, x, y, w, h, EDGE_IN);
            ctx.fill(x + 1, y + 1, x + w - 1, y + 3, AMBER);
            String value = "+" + coins;
            if (small) {
                text(ctx, textRenderer, value, x + (w - textRenderer.getWidth(value)) / 2, y + 7, AMBER);
                List<OrderedText> rows = textRenderer.wrapLines(Text.literal(label), w - 4);
                for (int k = 0; k < Math.min(2, rows.size()); k++)
                    ctx.drawTextWithShadow(textRenderer, rows.get(k), x + 3, y + 19 + k * 9, TEXT);
                continue;
            }
            inset(ctx, x + w / 2 - 12, y + 8, 24, 24);
            ctx.drawItem(icon(rest ? "" : line.label()), x + w / 2 - 8, y + 12);
            ctx.getMatrices().push();
            ctx.getMatrices().translate(x + w / 2 - textRenderer.getWidth(value), y + 38, 0);
            ctx.getMatrices().scale(2, 2, 1);
            text(ctx, textRenderer, value, 0, 0, AMBER);
            ctx.getMatrices().pop();
            List<OrderedText> parts = textRenderer.wrapLines(Text.literal(label), w - 4);
            for (int k = 0; k < Math.min(3, parts.size()); k++)
                ctx.drawTextWithShadow(textRenderer, parts.get(k), x + 3, y + 56 + k * 9, TEXT);
        }
    }

    private static ItemStack icon(String label) {
        return switch (label) {
            case "Оглушение", "Спасение" -> model("kluch_16");
            case "Оглушение гранатой", "Спасение гранатой" -> model("granade");
            case "Починка" -> model("otvertka");
            case "Побег" -> new ItemStack(Items.OAK_DOOR);
            case "Победа команды", "Полная победа" -> new ItemStack(Items.GOLD_INGOT);
            case "Убийство" -> new ItemStack(Items.SKELETON_SKULL);
            case "Срыв побега", "Срыв действия" -> new ItemStack(Items.IRON_BARS);
            case "Пассивный доход" -> new ItemStack(Items.CLOCK);
            default -> new ItemStack(Items.PAPER);
        };
    }

    private static ItemStack model(String id) {
        ItemStack stack = new ItemStack(Items.STICK);
        stack.set(DataComponentTypes.ITEM_MODEL, Identifier.of("minecraft", id));
        return stack;
    }

    private void team(DrawContext ctx, boolean maniac) {
        framed(ctx, textRenderer, 340, 52, 82, 162, maniac ? "ВЫЖИВШИЕ" : "КОМАНДА", RUST);
        List<String> team = stats.team();
        int shown = team.size() <= 9 ? team.size() : 8;
        int y = 66;
        for (int i = 0; i < shown; i++, y += 16) {
            char state = team.get(i).charAt(0);
            boolean dead = state == '0';
            inset(ctx, 344, y, 74, 13);
            ctx.fill(344, y, 346, y + 13, dead ? RED : state == '2' ? GREEN : AMBER);
            textFit(ctx, textRenderer, team.get(i).substring(1), 349, y + 3, 58, dead ? DIM : TEXT);
            textRight(ctx, textRenderer, dead ? "×" : "✓", 416, y + 3, dead ? RED : GREEN);
        }
        if (shown < team.size()) text(ctx, textRenderer, "ещё " + (team.size() - shown), 349, y + 3, DIM);
    }

    private void goal(DrawContext ctx, long time) {
        framed(ctx, textRenderer, 86, 182, 250, 32, "СЛЕДУЮЩАЯ ПРОКАЧКА", HEADER);
        if (stats.goal().isEmpty()) {
            text(ctx, textRenderer, "Всё прокачано", 92, 197, GREEN);
            return;
        }
        float t = ease(time, 400 + Math.min(8, stats.lines().size()) * 300, 700);
        float have = stats.balance() - stats.total() * (1 - t);
        int price = stats.goalPrice();
        boolean enough = have >= price;
        String value = enough ? "можно купить" : Math.round(have) + " / " + price;
        textFit(ctx, textRenderer, stats.goal(), 92, 195,
                236 - textRenderer.getWidth(value), enough ? GREEN : TEXT);
        textRight(ctx, textRenderer, value, 330, 195, AMBER);
        cells(ctx, 92, 205, 238, 5, have / price, enough ? GREEN : AMBER, 10);
    }

    private void modifiers(DrawContext ctx) {
        int y = 218;
        for (String mod : stats.modifiers())
            for (OrderedText part : textRenderer.wrapLines(Text.literal(mod), 390)) {
                if (y > 248) return;
                ctx.drawTextWithShadow(textRenderer, part, 10, y, DIM);
                y += 10;
            }
    }

    private static float ease(long time, long start, long length) {
        float t = Math.max(0, Math.min(1, (time - start) / (float) length));
        return 1 - (1 - t) * (1 - t) * (1 - t);
    }
}
