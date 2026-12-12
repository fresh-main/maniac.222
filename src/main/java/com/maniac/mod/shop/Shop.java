package com.maniac.mod.shop;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import com.maniac.mod.lobby.Lobby;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.*;
import java.util.function.ToIntFunction;
import java.util.function.ObjIntConsumer;

/**
 * Lobby shop: a row of physical boards (text + item icon + interaction hitbox).
 * Right click buys, left click explains. Coins are earned in rounds (see {@link #reward}).
 * Position is set by an admin with /maniac shop and stored in the config.
 */
public final class Shop {
    public static final String TAG = "maniac_shop";

    /** Upgrade values per level. */
    public static final int STAMINA_PCT_PER_LVL = 15, HP_PER_LVL = 2, DODGE_PCT_PER_LVL = 8;
    /** Coin rewards. */
    public static final int R_STUN = 2, R_ESCAPE = 3, R_WIN = 5, R_TEAM_WIN = 2, R_PLAYED = 1;

    record Offer(String id, String title, int color, ItemStack icon, int[] prices, String desc,
                 ToIntFunction<Wallet.Profile> get, ObjIntConsumer<Wallet.Profile> set, boolean upgrade) {
        int max() { return upgrade ? prices.length : 3; }
        int price(int have) { return upgrade ? prices[Math.min(have, prices.length - 1)] : prices[0]; }
    }

    final Game g;
    public final Wallet wallet = Wallet.load();
    final List<Offer> offers = new ArrayList<>();
    final Set<UUID> spawned = new HashSet<>();
    final Map<UUID, String> hitboxes = new HashMap<>();
    final Map<UUID, Long> clicks = new HashMap<>();
    int checkCd;

    public Shop(Game g) {
        this.g = g;
        offers.add(new Offer("stamina", "Выносливость", 0x55DD77, icon(net.minecraft.item.Items.SUGAR), new int[]{6, 10, 15},
                "+" + STAMINA_PCT_PER_LVL + "% к максимальной выносливости выжившего за уровень",
                p -> p.stamina, (p, v) -> p.stamina = v, true));
        offers.add(new Offer("hp", "Здоровье", 0xFF5555, icon(net.minecraft.item.Items.GOLDEN_APPLE), new int[]{8, 14},
                "+1 ❤ к здоровью выжившего за уровень",
                p -> p.hp, (p, v) -> p.hp = v, true));
        offers.add(new Offer("dodge", "Уклонение", 0x55FFFF, icon(net.minecraft.item.Items.FEATHER), new int[]{8, 12, 18},
                "+" + DODGE_PCT_PER_LVL + "% шанс, что удар маньяка пройдёт мимо",
                p -> p.dodge, (p, v) -> p.dodge = v, true));
        offers.add(new Offer("grenade", "Граната", 0xFFDD55, Items.stunGrenade(), new int[]{4},
                "Бросок ПКМ. Оглушает маньяков в радиусе 4 блоков на 5 с. Выдаётся в начале следующего раунда",
                p -> p.grenades, (p, v) -> p.grenades = v, false));
        offers.add(new Offer("shears", "Кусачки", 0xB0B4BC, Items.shears(), new int[]{3},
                "ПКМ рядом с растяжкой — обезвредить её (2 использования). Выдаются в начале следующего раунда",
                p -> p.shears, (p, v) -> p.shears = v, false));
        offers.add(new Offer("crowbar", "Монтировка", 0xFFAA00, Items.crowbar(), new int[]{5},
                "Дополнительная монтировка в начале следующего раунда",
                p -> p.crowbars, (p, v) -> p.crowbars = v, false));
    }

    static ItemStack icon(net.minecraft.item.Item item) { return new ItemStack(item); }

    // ============================================================ economy
    public void reward(ServerPlayerEntity p, int n, String why) {
        if (p == null || n <= 0) return;
        Wallet.Profile pr = wallet.get(p.getUuid());
        pr.coins += n;
        wallet.save();
        syncCoins(p, n);
        p.sendMessage(Text.literal("+" + n + " ⛃ ").formatted(Formatting.GOLD).append(Text.literal(why).formatted(Formatting.GRAY))
                .append(Text.literal("  (всего: " + pr.coins + ")").formatted(Formatting.DARK_GRAY)), false);
    }

    /** Copies permanent upgrades into the round state. */
    public void applyUpgrades(ServerPlayerEntity p, Game.PState s) {
        Wallet.Profile pr = wallet.get(p.getUuid());
        s.bonusHp = pr.hp * HP_PER_LVL;
        s.staminaBonusPct = pr.stamina * STAMINA_PCT_PER_LVL;
        s.dodgePct = pr.dodge * DODGE_PCT_PER_LVL;
    }

    /** Hands out bought items to a survivor at round start; they are spent. */
    public void giveItems(ServerPlayerEntity p) {
        Wallet.Profile pr = wallet.get(p.getUuid());
        if (pr.grenades + pr.shears + pr.crowbars == 0) return;
        for (int i = 0; i < pr.grenades; i++) p.getInventory().offerOrDrop(Items.stunGrenade());
        for (int i = 0; i < pr.shears; i++) p.getInventory().offerOrDrop(Items.shears());
        for (int i = 0; i < pr.crowbars; i++) p.getInventory().offerOrDrop(Items.crowbar());
        pr.grenades = pr.shears = pr.crowbars = 0;
        wallet.save();
        g.notice(p, "Покупки из магазина у вас в инвентаре", 1);
    }

    // ============================================================ interaction
    public ActionResult onUse(ServerPlayerEntity p, Entity e) {
        String id = hitboxes.get(e.getUuid());
        if (id == null) return null;
        if (g.running()) return ActionResult.FAIL;
        long now = g.world().getTime();
        Long last = clicks.put(p.getUuid(), now);
        if (last != null && now - last < 8) return ActionResult.SUCCESS;
        if (id.equals("wallet")) { showWallet(p); return ActionResult.SUCCESS; }
        Offer o = find(id);
        if (o != null) buy(p, o);
        return ActionResult.SUCCESS;
    }

    public boolean onAttack(ServerPlayerEntity p, Entity e) {
        String id = hitboxes.get(e.getUuid());
        if (id == null) return false;
        if (g.throttled(p, "shop_explain")) return true;
        if (id.equals("wallet")) {
            p.sendMessage(Text.literal("Монеты ⛃: +" + R_STUN + " за оглушение маньяка (монтировка/граната), +" + R_ESCAPE
                    + " за побег, +" + R_WIN + " за победу (выжившим погибшим при победе команды +" + R_TEAM_WIN + "), +"
                    + R_PLAYED + " за участие.").formatted(Formatting.YELLOW), false);
            return true;
        }
        Offer o = find(id);
        if (o == null) return true;
        Wallet.Profile pr = wallet.get(p.getUuid());
        int have = o.get.applyAsInt(pr);
        MutableText t = Text.literal(o.title + ": ").styled(s -> s.withColor(o.color)).append(Text.literal(o.desc).formatted(Formatting.GRAY));
        t.append(Text.literal(o.upgrade ? "\nУровень " + have + "/" + o.max() : "\nКуплено на следующий раунд: " + have + "/" + o.max()).formatted(Formatting.DARK_GRAY));
        p.sendMessage(t, false);
        return true;
    }

    void buy(ServerPlayerEntity p, Offer o) {
        Wallet.Profile pr = wallet.get(p.getUuid());
        int have = o.get.applyAsInt(pr);
        if (have >= o.max()) { bar(p, o.upgrade ? o.title + ": максимальный уровень" : o.title + ": уже куплено максимум (" + o.max() + ")", Formatting.YELLOW); return; }
        int price = o.price(have);
        if (pr.coins < price) {
            bar(p, "Не хватает монет: нужно " + price + " ⛃, у вас " + pr.coins, Formatting.RED);
            Ents.play(p, "minecraft:block.note_block.bass", 1, 0.6f);
            return;
        }
        pr.coins -= price;
        o.set.accept(pr, have + 1);
        wallet.save();
        syncCoins(p, -price);
        Ents.play(p, "minecraft:entity.experience_orb.pickup", 1, 1.2f);
        bar(p, (o.upgrade ? o.title + " → уровень " + (have + 1) : "Куплено: " + o.title) + "  (осталось " + pr.coins + " ⛃)", Formatting.GREEN);
    }

    void showWallet(ServerPlayerEntity p) {
        Wallet.Profile pr = wallet.get(p.getUuid());
        Ents.play(p, "minecraft:ui.button.click", 1, 1);
        p.sendMessage(Text.literal("Баланс: " + pr.coins + " ⛃").formatted(Formatting.GOLD)
                .append(Text.literal("\nВыносливость " + pr.stamina + "/3, Здоровье " + pr.hp + "/2, Уклонение " + pr.dodge + "/3"
                        + "\nНа следующий раунд: гранат " + pr.grenades + ", кусачек " + pr.shears + ", монтировок " + pr.crowbars).formatted(Formatting.GRAY)), false);
    }

    void bar(ServerPlayerEntity p, String text, Formatting c) { p.sendMessage(Text.literal(text).formatted(c), true); }

    Offer find(String id) {
        for (Offer o : offers) if (o.id.equals(id)) return o;
        return null;
    }

    // ============================================================ world
    /** Center position and yaw (direction a customer looks at the shop). */
    double[] anchor() {
        String s = g.cfg.shop;
        if (s != null && !s.isEmpty()) {
            try {
                String[] a = s.split(",");
                return new double[]{Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]), Double.parseDouble(a[3])};
            } catch (Exception ignored) {}
        }
        return new double[]{Lobby.POS.x + 4, Lobby.POS.y, Lobby.POS.z, -90};
    }

    /** Places the shop 2.5 blocks in front of the player, facing them. */
    public void place(Vec3d pos, float yaw) {
        float y = Math.round(yaw / 90f) * 90f;
        double rad = Math.toRadians(y);
        Vec3d c = pos.add(-Math.sin(rad) * 2.5, 0, Math.cos(rad) * 2.5);
        g.cfg.shop = String.format(Locale.ROOT, "%.2f,%.2f,%.2f,%.1f", c.x, c.y, c.z, y);
        g.cfg.save();
        ServerWorld w = g.world();
        for (Entity e : tagged(w, null)) e.discard();
        spawned.clear(); hitboxes.clear();
        spawn(w);
    }

    /** Self-healing: respawns the shop when its chunk is loaded and removes stale copies saved in the world. */
    /** Sends the coin balance to the client HUD. */
    public void syncCoins(ServerPlayerEntity p, int delta) {
        if (!net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, com.maniac.mod.net.Net.Coins.ID)) return;
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.maniac.mod.net.Net.Coins(wallet.get(p.getUuid()).coins, delta));
    }

    public void tick() {
        if (g.world().getTime() % 40 == 0)
            for (ServerPlayerEntity p : g.world().getServer().getPlayerManager().getPlayerList()) syncCoins(p, 0);
        if (--checkCd > 0) return;
        checkCd = 100;
        ServerWorld w = g.world();
        double[] a = anchor();
        if (!w.isChunkLoaded(((int) Math.floor(a[0])) >> 4, ((int) Math.floor(a[2])) >> 4)) return;
        boolean ok = !spawned.isEmpty();
        for (UUID u : spawned) { Entity e = w.getEntity(u); if (e == null || e.isRemoved()) { ok = false; break; } }
        if (!ok) { for (UUID u : spawned) Ents.kill(w, u); spawned.clear(); hitboxes.clear(); }
        for (Entity e : tagged(w, new Vec3d(a[0], a[1], a[2]))) if (!spawned.contains(e.getUuid())) e.discard();
        if (!ok) spawn(w);
    }

    List<Entity> tagged(ServerWorld w, Vec3d around) {
        List<Entity> out = new ArrayList<>();
        if (around == null) { for (Entity e : w.iterateEntities()) if (e != null && e.getCommandTags().contains(TAG)) out.add(e); }
        else out.addAll(w.getOtherEntities(null, new Box(around, around).expand(12), e -> e.getCommandTags().contains(TAG)));
        return out;
    }

    void spawn(ServerWorld w) {
        double[] a = anchor();
        Vec3d c = new Vec3d(a[0], a[1], a[2]);
        float yaw = (float) a[3];
        double rad = Math.toRadians(yaw);
        // "right" of a viewer facing the shop
        Vec3d right = new Vec3d(-Math.cos(rad), 0, -Math.sin(rad));
        float faceYaw = yaw + 180;
        int n = offers.size() + 1;
        double step = 1.8;
        for (int i = 0; i < n; i++) {
            Vec3d at = c.add(right.multiply((i - (n - 1) / 2.0) * step));
            if (i == n - 1) {
                text(w, at.add(0, 1.6, 0), faceYaw, Text.literal("Кошелёк").formatted(Formatting.GOLD, Formatting.BOLD)
                        .append(Text.literal("\nПКМ — баланс\nЛКМ — заработок").formatted(Formatting.GRAY)));
                icon(w, at.add(0, 0.9, 0), faceYaw, new ItemStack(net.minecraft.item.Items.GOLD_NUGGET));
                hitbox(w, at, "wallet");
                continue;
            }
            Offer o = offers.get(i);
            StringBuilder price = new StringBuilder();
            for (int k = 0; k < o.prices.length; k++) price.append(k == 0 ? "" : " / ").append(o.prices[k]);
            text(w, at.add(0, 1.6, 0), faceYaw, Text.literal(o.title).styled(s -> s.withColor(o.color).withBold(true))
                    .append(Text.literal("\n" + price + " ⛃").formatted(Formatting.GOLD))
                    .append(Text.literal(o.upgrade ? "\nулучшение" : "\nпредмет").formatted(Formatting.DARK_GRAY))
                    .append(Text.literal("\nПКМ — купить\nЛКМ — инфо").formatted(Formatting.GRAY)));
            icon(w, at.add(0, 0.9, 0), faceYaw, o.icon.copy());
            hitbox(w, at, o.id);
        }
        text(w, c.add(0, 2.6, 0), faceYaw, Text.literal("МАГАЗИН").formatted(Formatting.GOLD, Formatting.BOLD));
    }

    void tag(ServerWorld w, Entity e) {
        e.addCommandTag(TAG);
        w.spawnEntity(e);
        spawned.add(e.getUuid());
    }

    void text(ServerWorld w, Vec3d p, float yaw, Text t) {
        var e = EntityType.TEXT_DISPLAY.create(w, SpawnReason.COMMAND);
        if (e == null) return;
        e.refreshPositionAndAngles(p.x, p.y, p.z, yaw, 0);
        e.setText(t);
        e.setBillboardMode(DisplayEntity.BillboardMode.FIXED);
        e.setTransformation(new net.minecraft.util.math.AffineTransformation(new Vector3f(), new Quaternionf(), new Vector3f(0.5f), new Quaternionf()));
        tag(w, e);
    }

    void icon(ServerWorld w, Vec3d p, float yaw, ItemStack s) {
        var e = EntityType.ITEM_DISPLAY.create(w, SpawnReason.COMMAND);
        if (e == null) return;
        e.refreshPositionAndAngles(p.x, p.y, p.z, yaw, 0);
        e.setItemStack(s);
        e.setBillboardMode(DisplayEntity.BillboardMode.VERTICAL);
        e.setTransformation(new net.minecraft.util.math.AffineTransformation(new Vector3f(), new Quaternionf(), new Vector3f(0.6f), new Quaternionf()));
        tag(w, e);
    }

    void hitbox(ServerWorld w, Vec3d p, String id) {
        var e = EntityType.INTERACTION.create(w, SpawnReason.COMMAND);
        if (e == null) return;
        e.refreshPositionAndAngles(p.x, p.y, p.z, 0, 0);
        e.setInteractionWidth(1.1f);
        e.setInteractionHeight(2.0f);
        e.setResponse(true);
        tag(w, e);
        hitboxes.put(e.getUuid(), id);
    }
}
