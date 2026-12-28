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

/** Two independently anchored physical shop boards. */
public final class Shop {
    public static final String TAG = "maniac_shop";

    record Offer(String id, String title, int color, int[] prices, String desc,
                 ToIntFunction<Wallet.Profile> get, ObjIntConsumer<Wallet.Profile> set, boolean upgrade) {
        int max() { return upgrade ? prices.length : id.equals("grenade")||id.equals("shears")||id.equals("wire")?2:1; }
        int price(int have) { return upgrade ? prices[Math.min(have, prices.length - 1)] : prices[0]; }
    }

    final Game g;
    public Wallet wallet;
    final List<Offer> offers = new ArrayList<>();
    final Map<String, Boolean> maniacBoard = new HashMap<>();
    final Set<UUID> spawned = new HashSet<>();
    final Map<String,Set<UUID>> boardEntities=new HashMap<>();
    final Map<UUID, String> hitboxes = new HashMap<>();
    final Map<UUID, Long> clicks = new HashMap<>();
    int checkCd;
    String activeBoard="";

    public Shop(Game g) {
        this.g = g;
        offers.add(new Offer("stamina", "Выносливость", 0x55DD77, new int[]{50,70,90,130,160},
                "+6% регенерации стамины за уровень",
                p -> p.stamina, (p, v) -> p.stamina = v, true));
        offers.add(new Offer("sprint", "Спринт", 0x55FFFF, new int[]{60,80,120,160}, "+0.0012/+0.0023/+0.0035/+0.0046 к скорости",
                p -> p.sprint, (p,v)->p.sprint=v, true));
        offers.add(new Offer("instinct", "Инстинкт", 0xAAFFFF, new int[]{60,80,100,130,160,200,240}, "+1% уклонения за уровень, максимум 7%",
                p -> p.instinct, (p,v)->p.instinct=v, true));
        offers.add(new Offer("adrenaline", "Адреналин", 0xFF5555, new int[]{100,180,350}, "Скорость маньяка +3/6/9%",
                p -> p.adrenaline, (p,v)->p.adrenaline=v, true));
        offers.add(new Offer("tenacity", "Неудержимость", 0xCC5555, new int[]{100,180,350}, "Оглушение короче на 0.5/1/1.5 с; минимум 1 с",
                p -> p.tenacity, (p,v)->p.tenacity=v, true));
        offers.add(new Offer("trapmaster", "Мастер ловушек", 0xCCAA55, new int[]{100,180,350}, "Перезарядка −5 с за уровень; минимум 30 с",
                p -> p.trapmaster, (p,v)->p.trapmaster=v, true));
        offers.add(new Offer("grenade", "Граната", 0xFFDD55, new int[]{50},
                "Бросок ПКМ. Радиус 5, оглушение 3 с. Выдаётся в начале следующего раунда",
                p -> p.grenades, (p, v) -> p.grenades = v, false));
        offers.add(new Offer("shears", "Кусачки", 0xB0B4BC, new int[]{45},
                "Перерезают растяжку и капкан; 1 заряд",
                p -> p.shears, (p, v) -> p.shears = v, false));
        offers.add(new Offer("crowbar", "Монтировка", 0xFFAA00, new int[]{60},
                "4 прочности: удар по маньяку — 1, доски с двери — 2. Оглушение 3–5 с",
                p -> p.crowbars, (p, v) -> p.crowbars = v, false));
        offers.add(new Offer("wire", "Растяжка", 0xBBBBBB, new int[]{30}, "Покупка на следующий раунд маньяка",
                p -> p.wires, (p,v)->p.wires=v, false));
        offers.add(new Offer("bear", "Капкан", 0xBBBBBB, new int[]{40}, "Покупка на следующий раунд маньяка",
                p -> p.bearTraps, (p,v)->p.bearTraps=v, false));
    }

    // ============================================================ economy
    public void reward(ServerPlayerEntity p, int n, String why) {
        if (p == null || n <= 0) return;
        why = why.trim();
        Game.PState state=g.st(p); int paid=Math.min(n,Math.max(0,50-state.roundEarned)); if(paid<=0)return;
        if(why.equals("Победа команды")&&g.currentTick()-state.lastActivityTick>3600)paid=(int)Math.floor(paid*0.3);
        if(paid<=0)return;
        state.roundEarned+=paid; int[] row=state.ledger.computeIfAbsent(why,k->new int[2]);row[0]++;row[1]+=paid;
        g.notice(p, "+"+paid+" ⛃ за "+why, 1);
    }

    private static final int MIN_COINS = 5, MIN_COINS_LEFT = 3;

    public int finalizeRound(ServerPlayerEntity p, Game.PState s, double early) {
        int total=(int)Math.floor(s.roundEarned*early);
        long roundLength=(long)g.cfg.gameMinutes*60*20;
        if(early<1&&s.deathTick>=0&&s.deathTick<roundLength/3)total=Math.max(3,Math.min(10,total));
        if (total < MIN_COINS) {
            s.ledger.computeIfAbsent("Участие в раунде", k -> new int[]{1, 0})[1] += MIN_COINS - total;
            total = MIN_COINS;
        }
        Wallet.Profile pr=wallet.get(p.getUuid()); pr.coins+=total; wallet.save(); syncCoins(p,total); return total;
    }

    public void payLeft(java.util.UUID id) {
        wallet.get(id).coins += MIN_COINS_LEFT;
        wallet.save();
    }

    /** Cheapest upgrade the player can still buy for the given side, as {title + level, price}. */
    public java.util.Map.Entry<String, Integer> nextGoal(java.util.UUID id, boolean maniac) {
        Wallet.Profile pr = wallet.get(id);
        String title = "";
        int price = 0;
        for (Offer o : offers) {
            if (!o.upgrade || maniac != java.util.List.of("adrenaline", "tenacity", "trapmaster").contains(o.id)) continue;
            int have = o.get.applyAsInt(pr);
            if (have < o.max() && (price == 0 || o.price(have) < price)) {
                title = o.title + " ур. " + (have + 1);
                price = o.price(have);
            }
        }
        return java.util.Map.entry(title, price);
    }

    /** Copies permanent upgrades into the round state. */
    public void applyUpgrades(ServerPlayerEntity p, Game.PState s) {
        Wallet.Profile pr = wallet.get(p.getUuid());
        s.staminaRegenPct=pr.stamina*6; s.instinctPct=pr.instinct;
        s.tenacityLvl=pr.tenacity; s.trapmasterLvl=pr.trapmaster;
        s.sprintAttr=new double[]{0,0.0012,0.0023,0.0035,0.0046}[Math.max(0,Math.min(4,pr.sprint))];
        s.adrenalinePct=pr.adrenaline*0.03;
    }

    /** Hands out bought items to a survivor at round start; they are spent. */
    public void giveItems(ServerPlayerEntity p) {
        Wallet.Profile pr = wallet.get(p.getUuid());
        if(g.role(p)==Game.Role.MANIAC){
            if(pr.wires+pr.bearTraps==0)return;
            Game.PState state=g.st(p);
            state.wireCd=new int[2+pr.wires];
            state.bearCd=new int[2+pr.bearTraps];
            for(int i=0;i<pr.wires;i++)p.getInventory().offerOrDrop(Items.wire(false));
            for(int i=0;i<pr.bearTraps;i++)p.getInventory().offerOrDrop(Items.bearTrap());
            pr.wires=pr.bearTraps=0;
        }else{
            if(pr.grenades+pr.shears+pr.crowbars==0)return;
            for(int i=0;i<pr.grenades;i++)p.getInventory().offerOrDrop(Items.stunGrenade());
            for(int i=0;i<pr.shears;i++)p.getInventory().offerOrDrop(Items.shears());
            for(int i=0;i<pr.crowbars;i++)p.getInventory().offerOrDrop(Items.crowbar());
            pr.grenades=pr.shears=pr.crowbars=0;
        }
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
        if(id.startsWith("toggle:")){String board=id.substring(7);maniacBoard.put(board,!maniacBoard.getOrDefault(board,false));clearBoard(g.world(),board);spawn(g.world(),board);return ActionResult.SUCCESS;}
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
            showWallet(p);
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
                .append(Text.literal("\nВыносливость " + pr.stamina + "/5, Спринт " + pr.sprint + "/4, Инстинкт " + pr.instinct + "/7"
                        + "\nАдреналин " + pr.adrenaline + "/3, Неудержимость " + pr.tenacity + "/3, Ловушки " + pr.trapmaster + "/3"
                        + "\nВыживший: гранаты " + pr.grenades + ", кусачки " + pr.shears + ", монтировка " + pr.crowbars
                        + "\nМаньяк: растяжки " + pr.wires + ", капканы " + pr.bearTraps).formatted(Formatting.GRAY)), false);
    }

    void bar(ServerPlayerEntity p, String text, Formatting c) { p.sendMessage(Text.literal(text).formatted(c), true); }

    Offer find(String id) {
        for (Offer o : offers) if (o.id.equals(id)) return o;
        return null;
    }

    // ============================================================ world
    /** Places the shop 2.5 blocks in front of the player, facing them. */
    public void place(Vec3d pos, float yaw, String board) {
        float y = Math.round(yaw / 90f) * 90f;
        double rad = Math.toRadians(y);
        Vec3d c = pos.add(-Math.sin(rad) * 2.5, 0, Math.cos(rad) * 2.5);
        String anchor=String.format(Locale.ROOT, "%.2f,%.2f,%.2f,%.1f", c.x, c.y, c.z, y);
        if(board.equals("upgrades"))g.cfg.shopUpgrades=anchor;else g.cfg.shopItems=anchor;
        g.cfg.save();
        ServerWorld w = g.world();
        clearBoard(w,board); spawn(w,board);
    }

    /** Self-healing: respawns the shop when its chunk is loaded and removes stale copies saved in the world. */
    /** Sends the coin balance to the client HUD. */
    public void syncCoins(ServerPlayerEntity p, int delta) {
        if (!net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(p, com.maniac.mod.net.Net.Coins.ID)) return;
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.maniac.mod.net.Net.Coins(wallet.get(p.getUuid()).coins, delta));
        Wallet.Profile pr = wallet.get(p.getUuid());
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new com.maniac.mod.net.Net.Upgrades(new int[]{
                pr.stamina, pr.sprint, pr.instinct, pr.adrenaline, pr.tenacity, pr.trapmaster,
                pr.grenades, pr.shears, pr.crowbars, pr.wires, pr.bearTraps}));
        sent.put(p, profileKey(p));
    }

    private final java.util.Map<ServerPlayerEntity, String> sent = new java.util.WeakHashMap<>();

    private String profileKey(ServerPlayerEntity p) {
        Wallet.Profile pr = wallet.get(p.getUuid());
        return java.util.Arrays.toString(new int[]{pr.coins, pr.stamina, pr.sprint, pr.instinct, pr.adrenaline,
                pr.tenacity, pr.trapmaster, pr.grenades, pr.shears, pr.crowbars, pr.wires, pr.bearTraps});
    }

    public void tick() {
        boolean resend = g.world().getTime() % 40 == 0;
        for (ServerPlayerEntity p : g.world().getServer().getPlayerManager().getPlayerList())
            if (resend || !profileKey(p).equals(sent.get(p))) syncCoins(p, 0);
        if (--checkCd > 0) return;
        checkCd = 100;
        ServerWorld w = g.world();
        for(Entity old:tagged(w,null))if(!old.getCommandTags().contains("board:items")&&!old.getCommandTags().contains("board:upgrades"))old.discard();
        for(String board:List.of("items","upgrades")) { double[] a=anchor(board); if(!w.isChunkLoaded(((int)Math.floor(a[0]))>>4,((int)Math.floor(a[2]))>>4))continue;
            String key="board:"+board; Set<UUID> ids=boardEntities.computeIfAbsent(board,k->new HashSet<>());
            if(ids.isEmpty())for(Entity e:tagged(w,new Vec3d(a[0],a[1],a[2])))if(e.getCommandTags().contains(key)){ids.add(e.getUuid());spawned.add(e.getUuid());}
            boolean ok=!ids.isEmpty()&&ids.stream().allMatch(u->{Entity e=w.getEntity(u);return e!=null&&!e.isRemoved();});
            if(!ok){clearBoard(w,board);spawn(w,board);}
        }
    }

    List<Entity> tagged(ServerWorld w, Vec3d around) {
        List<Entity> out = new ArrayList<>();
        if (around == null) { for (Entity e : w.iterateEntities()) if (e != null && e.getCommandTags().contains(TAG)) out.add(e); }
        else out.addAll(w.getOtherEntities(null, new Box(around, around).expand(12), e -> e.getCommandTags().contains(TAG)));
        return out;
    }

    double[] anchor(String board){String s=board.equals("upgrades")?g.cfg.shopUpgrades:g.cfg.shopItems;if(s!=null&&!s.isBlank())try{String[] a=s.split(",");return new double[]{Double.parseDouble(a[0]),Double.parseDouble(a[1]),Double.parseDouble(a[2]),Double.parseDouble(a[3])};}catch(Exception ignored){}return anchorFallback(board);}
    double[] anchorFallback(String board){return new double[]{Lobby.POS.x+4,Lobby.POS.y,Lobby.POS.z+(board.equals("upgrades")?4:0),-90};}
    void clearBoard(ServerWorld w,String board){String mark="board:"+board;Set<UUID> ids=boardEntities.remove(board);if(ids==null)ids=new HashSet<>();for(Entity e:tagged(w,null))if(e.getCommandTags().contains(mark)){ids.add(e.getUuid());e.discard();}spawned.removeAll(ids);hitboxes.keySet().removeIf(ids::contains);}
    void spawn(ServerWorld w,String board) {
        activeBoard=board;
        double[] a = anchor(board);
        Vec3d c = new Vec3d(a[0], a[1], a[2]);
        float yaw = (float) a[3];
        double rad = Math.toRadians(yaw);
        // "right" of a viewer facing the shop
        Vec3d right = new Vec3d(-Math.cos(rad), 0, -Math.sin(rad));
        float faceYaw = yaw + 180;
        boolean maniacView=maniacBoard.getOrDefault(board,false);
        List<Offer> rows=offers.stream().filter(o->o.upgrade==board.equals("upgrades"))
                .filter(o->board.equals("upgrades") ? (maniacView?List.of("adrenaline","tenacity","trapmaster").contains(o.id):List.of("stamina","sprint","instinct").contains(o.id))
                        : (maniacView?List.of("wire","bear").contains(o.id):List.of("grenade","shears","crowbar").contains(o.id))).toList();
        for (int i = 0; i < rows.size(); i++) {
            Vec3d at=c.add(0,1.6-i*0.42,0); Offer o=rows.get(i);
            String price=Arrays.stream(o.prices).mapToObj(String::valueOf).reduce((a1,b1)->a1+"/"+b1).orElse("0");
            MutableText row=Text.literal(o.title+"  "+price+" ⛃").styled(s->s.withColor(o.color).withBold(true));
            text(w,at,faceYaw,row);
            hitbox(w, at, o.id);
        }
        boolean maniac=maniacView;
        Vec3d header=c.add(0,2.2,0); text(w,header,faceYaw,Text.literal("⇄ "+(maniac?"МАНЬЯК":"ВЫЖИВШИЙ")).formatted(maniac?Formatting.RED:Formatting.GREEN,Formatting.BOLD).append(Text.literal("\nклик — сменить").formatted(Formatting.GRAY)));
        hitbox(w,header,"toggle:"+board);
        Vec3d footer=c.add(0,-0.5-rows.size()*0.42,0);
        text(w,footer,faceYaw,Text.literal("ПКМ — купить · ЛКМ — инфо/баланс").formatted(Formatting.GOLD));
        hitbox(w,footer,"wallet");
    }

    void tag(ServerWorld w, Entity e) {
        e.addCommandTag(TAG);
        if(!activeBoard.isEmpty())e.addCommandTag("board:"+activeBoard);
        w.spawnEntity(e);
        spawned.add(e.getUuid());
        if(!activeBoard.isEmpty())boardEntities.computeIfAbsent(activeBoard,k->new HashSet<>()).add(e.getUuid());
    }
    void text(ServerWorld w, Vec3d p, float yaw, Text t) {
        var e = EntityType.TEXT_DISPLAY.create(w, SpawnReason.COMMAND);
        if (e == null) return;
        e.refreshPositionAndAngles(p.x, p.y, p.z, yaw, 0);
        e.setText(t);
        e.setBillboardMode(DisplayEntity.BillboardMode.FIXED);
        e.setTransformation(new net.minecraft.util.math.AffineTransformation(new Vector3f(), new Quaternionf(), new Vector3f(0.4f), new Quaternionf()));
        tag(w, e);
    }

    void hitbox(ServerWorld w, Vec3d p, String id) {
        var e = EntityType.INTERACTION.create(w, SpawnReason.COMMAND);
        if (e == null) return;
        e.refreshPositionAndAngles(p.x, p.y, p.z, 0, 0);
        e.setInteractionWidth(2.2f);
        e.setInteractionHeight(id.startsWith("toggle:")?0.45f:0.32f);
        e.setResponse(true);
        tag(w, e);
        hitboxes.put(e.getUuid(), id);
    }
}
