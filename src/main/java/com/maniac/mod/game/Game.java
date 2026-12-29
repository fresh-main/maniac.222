package com.maniac.mod.game;

import com.maniac.mod.lobby.LobbyBoards;
import com.maniac.mod.location.christmas_factory.ChristmasFactoryLocation;
import net.minecraft.nbt.NbtCompound;
import org.joml.Quaternionf;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.block.BlockState;
import net.minecraft.block.CampfireBlock;
import com.maniac.mod.game.lever.LeverController;
import com.maniac.mod.game.vent.VentSystem;
import com.maniac.mod.lobby.GameConfig;
import com.maniac.mod.lobby.Lobby;
import com.maniac.mod.location.Location;
import com.maniac.mod.location.camp.Camp;
import com.maniac.mod.location.camp.CampLocation;
import com.maniac.mod.net.Net;
import com.maniac.mod.shop.Shop;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ProfileComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.entity.decoration.InteractionEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.scoreboard.AbstractTeam;
import net.minecraft.scoreboard.ServerScoreboard;
import net.minecraft.scoreboard.Team;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.stat.Stats;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.Heightmap;
import org.joml.Vector3f;

import java.util.*;

/**
 * The whole match: roles, health, stamina, items, doors, escapes, cameras, blackout, traps, heartbeat, snow.
 * Only the summer camp location exists — the factory was intentionally removed.
 */
public final class Game {
    public final CameraSpawns cameraSpawns = new CameraSpawns(this);
    public enum Phase { LOBBY, RUNNING, HUNT, POLICE, ENDING }
    public enum Role { NONE, PEACEFUL, MANIAC, POLICE, DEAD, ESCAPED }

    public static final Game INSTANCE = new Game();
    public GameConfig cfg = new GameConfig();

    MinecraftServer server;
    Phase phase = Phase.LOBBY;
    long tick;
    int timeLeft, huntLeft, policeLeft, endTimer, elapsed; public double maniacRewardK=1; public int repairReward=3; int initialSurvivors=1,initialManiacs=1;
    public final Map<UUID, PState> players = new HashMap<>();
    public final Map<UUID, Obj> objs = new HashMap<>();
    final List<Trap> traps = new ArrayList<>();
    public final Random rnd = new Random();
    Location location = Location_reload();
    public final Lobby lobby = new Lobby(this);
    public final Shop shop = new Shop(this);
    final List<Grenade> grenades = new ArrayList<>();
    public final VentSystem vents = new VentSystem(this);
    public final LeverController levers = new LeverController(this);
    public final PhoneSpawns phoneSpawns = new PhoneSpawns(this);
    public final HelicopterPhone helicopter = new HelicopterPhone(this);
    public final PanelVisual panelVisual = new PanelVisual();

    public boolean phonePowerReady() { return location.phonePowerReady(); }

    void callHelicopterPolice() {
        if (!cfg.escapeHelicopter || phase != Phase.RUNNING || location.policeCalled()) return;
        location.markPoliceCalled();
        startHunt();
    }

    // objectives
    boolean blackout; int blackoutCd;
    final Map<UUID, UUID> rubilnikModels = new LinkedHashMap<>();
    final Map<BlockPos, Integer> fires = new HashMap<>();
    final Map<BlockPos, Set<UUID>> fireTouched = new HashMap<>();
    UUID coalModel;
    int itemsGlow;
    final List<Entity> cameras = new ArrayList<>();

    static final Identifier STAMINA_SLOW = Identifier.of("maniac", "stamina_slow");
    static final Identifier STAMINA_JUMP = Identifier.of("maniac", "stamina_jump");
    static final Identifier STUN_SLOW = Identifier.of("maniac", "stun");
    static final Identifier SHOP_SPRINT = Identifier.of("maniac", "shop_sprint");
    static final Identifier SHOP_ADRENALINE = Identifier.of("maniac", "shop_adrenaline");

    public static final class PState {
        public Role role = Role.NONE;
        public int stamina = 500; boolean exhausted; int lastJumps;
        public int pillsUsed;
        public int stun, crowbarCd, glowCd, hitCd;
        public String holdKey; int holdTicks; long holdLast; int holdNeed; String holdLabel = "";
        // camera
        public boolean inCam; int camIdx, camTime, camCd; Vec3d camOrigin; float camYaw, camPitch; UUID doll, dollModel;
        // traps
        public int[] bearCd = new int[2], wireCd = new int[2]; Vec3d wireA; int wirePending;
        public int shock, down; public boolean overweight;
        public int hbTier, hbT, redTier;
        public String name = "";
        // shop upgrades (copied at round start)
        public int staminaRegenPct, instinctPct, tenacityLvl, trapmasterLvl; public double sprintAttr, adrenalinePct; double regenCarry; public boolean survivorSide;
        public final LinkedHashMap<String,int[]> ledger=new LinkedHashMap<>(); public long deathTick=-1,lastActivityTick,lastManiacHit=-10000; public UUID lastManiacAttacker; public int paidStuns,paidRescues,roundEarned,passivePaid; double passiveCarry;
    }

    static final class Grenade {
        UUID entity, owner; Vec3d last; int fuse = 50;
    }

    public Location Location_reload() {
        if (cfg.location.equals("camp")) return new CampLocation(this);
        if (cfg.location.equals("christmas_factory")) return new ChristmasFactoryLocation(this);
        return new CampLocation(this);
    }

    public record Obj(String kind, ItemStack stack, UUID display, Object extra) {}

    static final class Trap {
        String kind; UUID owner; Vec3d a, b; int life = 1200; List<UUID> parts = new ArrayList<>();
    }

    // ============================================================ helpers
    public ServerWorld world() { return server.getOverworld(); }
    public long currentTick() { return tick; }
    boolean wasRecentlyHitByManiac(UUID maniac) {
        // A recent hit still counts if the other player died from it; this is a rescue
        // reward for interrupting an active attack, not only one against a living target.
        for(PState state:players.values())if(state.role!=Role.MANIAC&&state.role!=Role.NONE&&maniac.equals(state.lastManiacAttacker)){long since=tick-state.lastManiacHit;if(since>=0&&since<=100)return true;}
        return false;
    }
    public boolean running() { return phase != Phase.LOBBY; }
    public void submitFactoryCode(ServerPlayerEntity p, String code) {
        if (running() && location instanceof ChristmasFactoryLocation factory) factory.submitCode(p, code);
    }
    public boolean unlockFactorySecret() {
        if (!running() || !(location instanceof ChristmasFactoryLocation factory)) return false;
        factory.unlockSecret();
        return true;
    }
    public boolean isBlackout() { return blackout; }
    public void factoryForkAction(ServerPlayerEntity p, boolean charging) {
        if (running() && location instanceof ChristmasFactoryLocation factory) factory.forkAction(p, charging);
    }
    public PState st(PlayerEntity p) { return players.computeIfAbsent(p.getUuid(), k -> new PState()); }
    public Role role(PlayerEntity p) { PState s = players.get(p.getUuid()); return s == null ? Role.NONE : s.role; }
    boolean isActive(PlayerEntity p) { Role r = role(p); return r == Role.PEACEFUL || r == Role.MANIAC || r == Role.POLICE; }
    boolean hunt() { return phase == Phase.HUNT; }

    public List<ServerPlayerEntity> online() { return server.getPlayerManager().getPlayerList(); }
    public List<ServerPlayerEntity> withRole(Role r) {
        List<ServerPlayerEntity> l = new ArrayList<>();
        for (ServerPlayerEntity p : online()) if (role(p) == r) l.add(p);
        return l;
    }

    final Map<UUID, Map<String, Integer>> spam = new HashMap<>();

    /** True when the same message was already sent to this player during the last two seconds. */
    public boolean throttled(ServerPlayerEntity p, String key) {
        int now = server.getTicks();
        Map<String, Integer> last = spam.computeIfAbsent(p.getUuid(), u -> new HashMap<>());
        Integer before = last.get(key);
        if (before != null && now - before < 40) return true;
        last.put(key, now);
        return false;
    }

    public void notice(ServerPlayerEntity p, String text, int style) {
        if (throttled(p, text)) return;
        if (ServerPlayNetworking.canSend(p, Net.Notice.ID)) ServerPlayNetworking.send(p, new Net.Notice(text, (byte) style));
        else p.sendMessage(Text.literal(text), true);
    }
    public void noticeAll(String text, int style) { for (ServerPlayerEntity p : online()) notice(p, text, style); }
    void noticeRole(Role r, String text, int style) { for (ServerPlayerEntity p : withRole(r)) notice(p, text, style); }

    void title(ServerPlayerEntity p, String title, int color, String sub) {
        p.networkHandler.sendPacket(new TitleFadeS2CPacket(10, 60, 20));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal(sub).formatted(Formatting.GRAY)));
        p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal(title).styled(s -> s.withColor(color).withBold(true))));
    }

    static void effect(PlayerEntity p, RegistryEntry<StatusEffect> e, int ticks, int amp) {
        p.addStatusEffect(new StatusEffectInstance(e, ticks, amp, true, false, true));
    }

    public ItemStack held(PlayerEntity p) { return p.getMainHandStack(); }

    public void consumeHeld(PlayerEntity p) { held(p).decrement(1); }

    public boolean spendCrowbar(ServerPlayerEntity p, ItemStack stack, int cost) {
        NbtCompound n = Items.data(stack);
        int dur = n.contains("dur") ? n.getInt("dur") : 4;
        dur -= cost;
        if (dur <= 0) {
            stack.decrement(1);
            Ents.play(p, "minecraft:entity.item.break", 1, 1);
            notice(p, "Монтировка сломалась", 2);
            return true;
        }
        n.putInt("dur", dur);
        Items.setData(stack, n);
        Items.crowbarLore(stack, dur);
        if (dur == 1) notice(p, "Осталась 1 прочность! Может, снять доски с двери, пока монтировка не сломалась?", 3);
        return false;
    }

    // ============================================================ lifecycle
    public void init(MinecraftServer server) {
        this.server = server;
        this.cfg = GameConfig.load(server.getSavePath(net.minecraft.util.WorldSavePath.ROOT));
        this.location = Location_reload();
        shop.wallet = com.maniac.mod.shop.Wallet.load(com.maniac.mod.WorldData.file(server, "maniac_wallet_v2.json"));
        vents.load(com.maniac.mod.WorldData.file(server, "maniac_vents.json"));
    }

    public String start() {
        if (running()) return "Игра уже идёт";
        List<ServerPlayerEntity> pool = new ArrayList<>();
        for (ServerPlayerEntity p : online()) if (!p.isSpectator() || p.hasPermissionLevel(0)) pool.add(p);
        int maniacs = Math.max(1, Math.min(3, cfg.maniacCount));
        String err = Lobby.checkStart(pool.size(), maniacs);
        if (err != null) return err;
        int cap = Lobby.capacity(maniacs);
        if (pool.size() > cap) pool = new ArrayList<>(pool.subList(0, cap));
        location = Location_reload();
        ServerWorld w = world();
        resetWorldState(w);
        setupTeams();
        GameRules rules = w.getGameRules();
        rules.get(GameRules.NATURAL_REGENERATION).set(false, server);
        rules.get(GameRules.KEEP_INVENTORY).set(true, server);
        rules.get(GameRules.FALL_DAMAGE).set(false, server);
        rules.get(GameRules.DO_IMMEDIATE_RESPAWN).set(true, server);
        rules.get(GameRules.ANNOUNCE_ADVANCEMENTS).set(false, server);

        players.clear();
        Collections.shuffle(pool, rnd);
        List<ServerPlayerEntity> chosen = lobby.chosenManiacs(pool, maniacs);
        pool.removeAll(chosen);
        pool.addAll(0, chosen);
        List<double[]> sSpawns = new ArrayList<>(Arrays.asList(Camp.SURVIVOR_SPAWNS));
        List<double[]> mSpawns = new ArrayList<>(Arrays.asList(Camp.MANIAC_SPAWNS));
        Collections.shuffle(sSpawns, rnd);
        Collections.shuffle(mSpawns, rnd);
        int si = 0, mi = 0;
        initialManiacs=maniacs; initialSurvivors=Math.max(1,pool.size()-maniacs); maniacRewardK=Math.max(1,Math.min(2.5,7.0/(initialSurvivors/(double)initialManiacs))); repairReward=Math.max(3,Math.min(21,initialSurvivors));
        for (int i = 0; i < pool.size(); i++) {
            ServerPlayerEntity p = pool.get(i);
            PState s = st(p);
            s.name = p.getGameProfile().getName();
            s.role = i < maniacs ? Role.MANIAC : Role.PEACEFUL;
            s.survivorSide = s.role != Role.MANIAC;
            shop.applyUpgrades(p, s);
            double[] sp = s.role == Role.MANIAC ? mSpawns.get(mi++ % mSpawns.size()) : sSpawns.get(si++ % sSpawns.size());
            prepare(p, s.role);
            shop.giveItems(p);
            p.teleport(w, sp[0] + 0.5, sp[1], sp[2] + 0.5, Set.of(), (float) sp[3], 0, true);
        }
        phase = Phase.RUNNING;
        tick = 0; elapsed = 0;
        timeLeft = cfg.gameMinutes * 60 * 20;
        spawnWorld(w);
        if (cfg.escapeHelicopter) {
            helicopter.prepareDoor();
            phoneSpawns.randomize();
        }
        for (ServerPlayerEntity p : pool) {
            if (role(p) == Role.MANIAC) {
            title(p, "МАНЬЯК", 0xE03030, location instanceof ChristmasFactoryLocation
                    ? "Не дай никому сбежать с фабрики" : "Не дай никому сбежать из лагеря");
                notice(p, "Ты маньяк. Топор, капканы и рубильник — твои инструменты.", 2);
            } else {
                if (location instanceof ChristmasFactoryLocation) {
                    title(p, "ВЫЖИВШИЙ", 0x40D080, "Найди способ выбраться с фабрики");
                    notice(p, "Главный выход фабрики. Клавиша F — подсветить предметы.", 1);
                } else {
                    title(p, "ВЫЖИВШИЙ", 0x40D080, "Найди способ выбраться из лагеря");
                    notice(p, "4 пути спасения: грузовик, лодка, рация, КПП. Клавиша F — подсветить предметы.", 1);
                }
            }
            Ents.play(p, "custom.sounds.alarm", 0.6f, 1f);
        }
        return null;
    }

    void prepare(ServerPlayerEntity p, Role r) {
        p.getInventory().clear();
        p.clearStatusEffects();
        p.changeGameMode(GameMode.ADVENTURE);
        PState s = st(p);
        s.role = r;
        s.survivorSide=r!=Role.MANIAC;
        s.stamina = staminaMax(s); s.exhausted = false; s.pillsUsed = 0; s.stun = 0;
        s.lastJumps = p.getStatHandler().getStat(Stats.CUSTOM, Stats.JUMP);
        s.bearCd = new int[2]; s.wireCd = new int[2];
        int hp = r == Role.MANIAC ? cfg.maniacMaxHp : cfg.playerMaxHp;
        EntityAttributeInstance mh = p.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (mh != null) mh.setBaseValue(Math.max(1, hp));
        p.setHealth(Math.max(1, hp));
        p.getHungerManager().setFoodLevel(20);
        clearMods(p);
        EntityAttributeInstance speed=p.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if(speed!=null){if(r!=Role.MANIAC&&s.sprintAttr>0)speed.addTemporaryModifier(new EntityAttributeModifier(SHOP_SPRINT,s.sprintAttr,EntityAttributeModifier.Operation.ADD_VALUE));if(r==Role.MANIAC&&s.adrenalinePct>0)speed.addTemporaryModifier(new EntityAttributeModifier(SHOP_ADRENALINE,s.adrenalinePct,EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));}
        effect(p, StatusEffects.SATURATION, 20 * 5, 0);
        joinTeam(p, switch (r) { case MANIAC -> "maniac"; case PEACEFUL -> "peaceful"; case POLICE -> "police"; default -> "hub"; });
        switch (r) {
            case MANIAC -> {
                p.getInventory().insertStack(Items.maniacAxe(server));
                p.equipStack(EquipmentSlot.HEAD, Items.maniacMask(server));
                if (cfg.traps) { give(p, Items.bearTrap(), 2); give(p, Items.wire(false), 2); }
                blackoutCd = 60 * 20;
            }
            case POLICE -> {
                p.getInventory().insertStack(Items.baton());
                List<ItemStack> armor = Items.policeArmor();
                p.equipStack(EquipmentSlot.CHEST, armor.get(0));
                p.equipStack(EquipmentSlot.LEGS, armor.get(1));
            }
            default -> {}
        }
    }

    void give(PlayerEntity p, ItemStack s, int n) { for (int i = 0; i < n; i++) p.getInventory().insertStack(s.copy()); }

    void clearMods(ServerPlayerEntity p) {
        EntityAttributeInstance sp = p.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        if (sp != null) { sp.removeModifier(STAMINA_SLOW); sp.removeModifier(STUN_SLOW); sp.removeModifier(SHOP_SPRINT); sp.removeModifier(SHOP_ADRENALINE); }
        EntityAttributeInstance j = p.getAttributeInstance(EntityAttributes.JUMP_STRENGTH);
        if (j != null) { j.removeModifier(STAMINA_JUMP); j.removeModifier(STUN_SLOW); }
    }

    void setupTeams() {
        ServerScoreboard sb = server.getScoreboard();
        team(sb, "man_maniac", Formatting.RED);
        team(sb, "man_peaceful", Formatting.GREEN);
        team(sb, "man_police", Formatting.BLUE);
        team(sb, "man_hub", Formatting.GRAY);
        team(sb, "man_vent", Formatting.GREEN).setCollisionRule(AbstractTeam.CollisionRule.NEVER);
    }

    Team team(ServerScoreboard sb, String name, Formatting color) {
        Team t = sb.getTeam(name);
        if (t == null) t = sb.addTeam(name);
        t.setColor(color);
        t.setNameTagVisibilityRule(AbstractTeam.VisibilityRule.NEVER);
        t.setFriendlyFireAllowed(true);
        return t;
    }

    public void joinTeam(ServerPlayerEntity p, String name) {
        ServerScoreboard sb = server.getScoreboard();
        String id = "man_" + name;
        Team t = sb.getTeam(id);
        if (t == null) { setupTeams(); t = sb.getTeam(id); }
        sb.addScoreHolderToTeam(p.getNameForScoreboard(), t);
    }

    public void stop(boolean toLobby) {
        phoneSpawns.cancel();
        ServerWorld w = world();
        for (ServerPlayerEntity p : online()) {
            PState s = players.get(p.getUuid());
            if (s == null) continue;
            if (s.inCam) endCamera(p, s, false);
            p.setCameraEntity(p);
            p.getInventory().clear();
            p.clearStatusEffects();
            clearMods(p);
            EntityAttributeInstance mh = p.getAttributeInstance(EntityAttributes.MAX_HEALTH);
            if (mh != null) mh.setBaseValue(20);
            p.setHealth(20);
            p.changeGameMode(GameMode.ADVENTURE);
            joinTeam(p, "hub");
            if (toLobby) p.teleport(w, Lobby.POS.x, Lobby.POS.y, Lobby.POS.z, Set.of(), 0, 0, true);
            sendHud(p, s, true);
        }
        players.clear();
        resetWorldState(w);
        phase = Phase.LOBBY;
    }

    void resetWorldState(ServerWorld w) {
        panelVisual.reset(w);
        helicopter.reset();
        Ents.wipe(w);
        objs.clear(); traps.clear(); cameras.clear(); grenades.clear();
        safeZonePrevious.clear();
        CopperLights.setDark(world(), false); blackout = false; blackoutCd = 0; rubilnikModels.clear(); itemsGlow = 0;
        huntLeft = policeLeft = endTimer = 0;
        for (BlockPos pos : fires.keySet()) {
            BlockState b = w.getBlockState(pos);
            if (b.getBlock() instanceof CampfireBlock && b.get(CampfireBlock.LIT)) w.setBlockState(pos, b.with(CampfireBlock.LIT, false));
        }
        fires.clear(); fireTouched.clear(); coalModel = null;
        vents.reset(w);
        levers.reset(w);
        Crawl.dropAll(server);
        tankPercent.clear();
        location.reset(w);
    }

    // ============================================================ world spawning
    void spawnWorld(ServerWorld w) {
        if (cfg.escapeHelicopter || cfg.escapeCheckpoint || location instanceof ChristmasFactoryLocation) {
            panelVisual.spawn(w, location instanceof ChristmasFactoryLocation
                    ? com.maniac.mod.location.christmas_factory.ChristmasFactory.ELECTRICAL_PANEL
                    : Camp.PANEL);
        }
        location.generateItems(w);
        vents.spawn(w);
        levers.spawn(w);
        location.spawnEscapes(w);
        if (cfg.blackout) spawnRubilnik(w);
        spawnCoalPile(w);
        if (cfg.cameras) {
            cameraSpawns.spawn(w);
            Vec3d pc = cfg.location.equals("christmas_factory")
                    ? com.maniac.mod.location.christmas_factory.ChristmasFactory.CAMERA_PC : Camp.CAMERA_PC;
            obj(w, pc.add(0.5, 0, 0.5), 1f, 1f, "camera_pc");
            scanCameras(w);
        }
        if (cfg.newYear) spawnSnow(w);
    }

    void scanCameras(ServerWorld w) {
        var configured = new java.util.TreeMap<Integer, Entity>();
        for (Entity e : w.iterateEntities()) {
            for (String tag : e.getCommandTags()) {
                if (!tag.startsWith("maniac_cam_")) continue;
                try { configured.put(Integer.parseInt(tag.substring(11)), e); }
                catch (NumberFormatException ignored) {}
            }
        }
        if (!configured.isEmpty()) {
            cameras.clear();
            cameras.addAll(configured.values());
            for (Entity e : cameras) w.setChunkForced(e.getBlockX() >> 4, e.getBlockZ() >> 4, true);
            return;
        }
        Entity[] byIndex = new Entity[12];
        for (Entity e : w.iterateEntities()) {
            if (e == null) continue;
            for (String t : e.getCommandTags()) {
                if (!t.startsWith("camera_l1_")) continue;
                try {
                    int i = Integer.parseInt(t.substring(10));
                    if (i >= 0 && i < byIndex.length) byIndex[i] = e;
                } catch (NumberFormatException ignored) {
                }
            }
        }
        cameras.clear();
        for (Entity e : byIndex) {
            if (e == null) continue;
            cameras.add(e);
            w.setChunkForced(e.getBlockX() >> 4, e.getBlockZ() >> 4, true);
        }
    }

    public ItemStack model(String m) { return Items.base(net.minecraft.item.Items.PAPER, "deco", m, Text.literal(m)); }

    public void obj(ServerWorld w, Vec3d p, float wd, float h, String kind) {
        InteractionEntity e = Ents.interaction(w, p, wd, h);
        if (e != null) objs.put(e.getUuid(), new Obj(kind, ItemStack.EMPTY, null, null));
    }

    // ============================================================ interaction entry points
    public ActionResult onUseEntity(ServerPlayerEntity p, Entity target) {
        st(p).lastActivityTick=tick;
        if (!running()) return ActionResult.PASS;
        ActionResult phone = helicopter.use(p, target);
        if (phone != null) return phone;
        Obj o = objs.get(target.getUuid());
        if (o == null) return ActionResult.PASS;
        PState s = st(p);
        if (s.role == Role.DEAD || s.role == Role.ESCAPED || s.stun > 0) return ActionResult.FAIL;
        ServerWorld w = world();
        ItemStack h = held(p);
        String mid = Items.mid(h);
        boolean survivor = s.role == Role.PEACEFUL || s.role == Role.POLICE;
        switch (o.kind) {
            case "pickup" -> {
                if (!survivor) { notice(p, "Маньяку это ни к чему", 0); return ActionResult.FAIL; }
                if (!giveHotbar(p, o.stack.copy())) { notice(p, "Инвентарь полон", 2); return ActionResult.FAIL; }
                Ents.kill(w, o.display);
                target.discard();
                objs.remove(target.getUuid());
                p.playSoundToPlayer(net.minecraft.sound.SoundEvents.ENTITY_ITEM_PICKUP, net.minecraft.sound.SoundCategory.PLAYERS, 0.6f, 1.2f);
                notice(p, "+ " + o.stack.getName().getString(), 0);
            }
            case "corpse" -> {
                if (!survivor) return ActionResult.FAIL;
                @SuppressWarnings("unchecked") List<ItemStack> loot = (List<ItemStack>) o.extra;
                boolean full = false;
                for (var it = loot.iterator(); it.hasNext();) {
                    if (giveHotbar(p, it.next().copy())) it.remove(); else full = true;
                }
                notice(p, full ? "Инвентарь полон" : "Вы обыскали тело", full ? 2 : 0);
            }
            case "coal" -> {
                if (s.role != Role.MANIAC) { notice(p, "Уголь нужен маньяку", 0); break; }
                if (!fires.isEmpty()) { notice(p, "Уголь появится, когда костёр потухнет", 0); break; }
                boolean has = false;
                for (int i = 0; i < p.getInventory().size(); i++) has |= Items.mid(p.getInventory().getStack(i)).equals("coal");
                if (has) { notice(p, "У вас уже есть уголь", 0); break; }
                if (!giveHotbar(p, Items.coal())) { notice(p, "Инвентарь полон", 2); break; }
                notice(p, "Вы взяли уголь — ПКМ по костру, чтобы разжечь", 1);
            }
            case "rubilnik" -> {
                if (s.role == Role.PEACEFUL && blackout) { hold(p, s, "power", 100, "Восстановление питания"); break; }
                if (s.role != Role.MANIAC) { notice(p, "Рубильник отключает свет — им управляет маньяк", 0); break; }
                if (blackout) { notice(p, "Свет уже отключён", 0); break; }
                if (blackoutCd > 0) { notice(p, "Рубильник перезаряжается: " + (blackoutCd / 20 + 1) + " с", 3); break; }
                startBlackout();
            }
            case "camera_pc" -> {
                if (s.role != Role.PEACEFUL) return ActionResult.FAIL;
                startCamera(p, s);
            }
            case "snow" -> {
                if (!isActive(p)) return ActionResult.FAIL;
                Ents.kill(w, o.display);
                target.discard();
                objs.remove(target.getUuid());
                p.getInventory().offerOrDrop(Items.snowball());
                Ents.playAt(w, target.getPos(), "minecraft:block.snow.break", 1, 1);
            }
            default -> {
                ActionResult r = location.onUseEntity(p, s, o);
                if (r != null) return r;
            }
        }
        return ActionResult.SUCCESS;
    }

    /** Hold-to-interact: vanilla repeats entity interaction every 4 ticks while the button is held. */
    public void hold(ServerPlayerEntity p, PState s, String key, int need, String label) {
        if (key.equals(s.holdKey) && tick - s.holdLast <= 6) s.holdTicks += (int) (tick - s.holdLast);
        else { s.holdKey = key; s.holdTicks = 0; }
        s.holdLast = tick; s.holdNeed = need; s.holdLabel = label;
        if (s.holdTicks >= need) {
            s.holdKey = null; s.holdTicks = 0;
            completeHold(p, key);
        }
    }

    private final Map<String, Integer> tankPercent = new HashMap<>();

    /** One step of pouring from the held canister; true when the tank has taken another full canister. */
    public boolean pourFuel(ServerPlayerEntity p, String tank, String label) {
        PState s = st(p);
        String key = "fuel_" + tank;
        if (key.equals(s.holdKey) && tick - s.holdLast < 3) return false;
        ItemStack h = held(p);
        int fill = Items.fill(h);
        int have = tankPercent.getOrDefault(tank, 0);
        int step = Math.min(5, Math.min(fill, 100 - have));
        fill -= step;
        have += step;
        if (fill <= 0) consumeHeld(p);
        else Items.setFill(h, fill);
        s.holdKey = key; s.holdLast = tick; s.holdNeed = 100; s.holdTicks = have;
        s.holdLabel = label + " · канистра " + fill + "%";
        Ents.playAt(world(), p.getPos(), "minecraft:item.bucket.empty", 0.3f, 1.4f);
        tankPercent.put(tank, have % 100);
        return have >= 100;
    }

    /** True while the button that filled this tank is still held. */
    public boolean stillPouring(ServerPlayerEntity p, String tank) {
        PState s = st(p);
        if (!("fuel_" + tank).equals(s.holdKey) || tick - s.holdLast > 6) return false;
        s.holdLast = tick;
        return true;
    }

    void completeHold(ServerPlayerEntity p, String key) {
        ServerWorld w = world();
        switch (key) {
            case "power" -> endBlackout();
            default -> location.onHoldComplete(p, key);
        }
    }

    public ActionResult onUseBlock(ServerPlayerEntity p, BlockPos pos) {
        st(p).lastActivityTick=tick;
        if (helicopter.blocksDoor(pos)) { notice(p, "Дверь на крышу пока закрыта", 3); return ActionResult.FAIL; }
        if (!running()) return ActionResult.PASS;
        PState s = st(p);
        if (!isActive(p) || s.stun > 0) return ActionResult.FAIL;
        if (Items.mid(held(p)).equals("shears")) { useShears(p, held(p)); return ActionResult.SUCCESS; }
        if (pryTrap(p, s, held(p))) return ActionResult.SUCCESS;
        if (Items.mid(held(p)).equals("stun_grenade")) { throwGrenade(p, held(p)); return ActionResult.SUCCESS; }
        ActionResult fire = lightCampfire(p, s, pos);
        if (fire != null) return fire;
        ActionResult r = location.onUseBlock(p, pos, s);
        return r == null ? ActionResult.PASS : r;
    }

    /** Right-click with an item in the air. Returns true if handled. */
    public boolean onUseItem(ServerPlayerEntity p, ItemStack stack) {
        st(p).lastActivityTick=tick;
        if (!running()) return false;
        PState s = st(p);
        String mid = Items.mid(stack);
        if (mid.equals("factory_fork")) return true;
        if (isActive(p) && s.stun <= 0 && pryTrap(p, s, stack)) return true;
        if (mid.equals("radio") && s.role == Role.PEACEFUL && s.stun <= 0 && !location.policeCalled() && !throttled(p, "radio_ring")) {
            Ents.playAt(world(), p.getPos(), "minecraft:block.note_block.pling", 10, 0.5f);
            noticeRole(Role.PEACEFUL, "[Рация] Вызов полиции...", 3);
        }
        if (mid.equals("stun_grenade") || mid.equals("shears")) {
            if (!isActive(p) || s.stun > 0) return true;
            if (mid.equals("stun_grenade")) throwGrenade(p, stack);
            else useShears(p, stack);
            return true;
        }

        if (s.role != Role.MANIAC) return false;
        if (s.stun > 0) return true;
        ServerWorld w = world();
        switch (mid) {
            case "bear_trap" -> {
                int slot = firstReadySlot(s.bearCd);
                if (slot < 0) return true;
                stack.decrement(1);
                s.bearCd[slot] = Math.max(600,cfg.bearTrapCooldown*20-s.trapmasterLvl*100);
                Vec3d c = Vec3d.ofBottomCenter(p.getBlockPos());
                Trap t = new Trap();
                t.kind = "bear"; t.owner = p.getUuid(); t.a = c;
                var model = Ents.item(w, c, Items.bearTrap(), 1f, p.getYaw(), new Vector3f(0, 0.25f, 0));
                if (model != null) t.parts.add(model.getUuid());
                traps.add(t);
                Ents.playAt(w, c, "custom.sounds.trap_place", 0.5f, 1);
                notice(p, "Капкан установлен", 0);
                return true;
            }
            case "wire" -> {
                if (s.wireA != null) { notice(p, "Сначала поставьте второй конец", 3); return true; }
                int slot = firstReadySlot(s.wireCd);
                if (slot < 0) return true;
                stack.decrement(1);
                s.wireCd[slot] = Math.max(600,cfg.wireTrapCooldown*20-s.trapmasterLvl*100);
                s.wireA = p.getPos();
                s.wirePending = 1200;
                p.getInventory().offerOrDrop(Items.wire(true));
                Ents.playAt(w, s.wireA, "custom.sounds.wire_place", 0.5f, 1.2f);
                notice(p, "Первый конец установлен. Второй — не дальше 5 блоков", 0);
                return true;
            }
            case "wire_end" -> {
                if (s.wireA == null) { stack.decrement(1); return true; }
                Vec3d b = p.getPos();
                if (b.distanceTo(s.wireA) > 5) { notice(p, "Слишком далеко — максимум 5 блоков", 2); return true; }
                stack.decrement(1);
                Trap t = new Trap();
                t.kind = "wire"; t.owner = p.getUuid(); t.a = s.wireA.add(0, 0.3, 0); t.b = b.add(0, 0.3, 0);
                Vec3d dir = t.b.subtract(t.a);
                double len = dir.length();
                if (len > 0.01) {
                    Vec3d center = t.a.add(t.b).multiply(0.5);
                    float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
                    float pitch = (float) Math.atan2(-dir.y, Math.hypot(dir.x, dir.z));
                    var cord = Ents.display(w, center, model("tripwire_cord"), ModelTransformationMode.FIXED, yaw,
                            null, new Quaternionf().rotationX(pitch), new Vector3f(1f, 1f, (float) len));
                    if (cord != null) t.parts.add(cord.getUuid());
                    for (Vec3d end : new Vec3d[]{s.wireA, b}) {
                        var post = Ents.display(w, end, model("tripwire_post"), ModelTransformationMode.FIXED, yaw,
                                new Vector3f(0, 0.5f, 0), new Quaternionf(), new Vector3f(1));
                        if (post != null) t.parts.add(post.getUuid());
                    }
                }
                traps.add(t);
                s.wireA = null;
                Ents.playAt(w, b, "custom.sounds.wire_place", 0.5f, 1);
                notice(p, "Растяжка установлена", 0);
                return true;
            }
            default -> { return false; }
        }
    }

    /** Called from the ItemStack.finishUsing mixin for consumable game items. */
    public boolean onConsume(ServerPlayerEntity p, ItemStack stack) {
        if (!running()) return false;
        String mid = Items.mid(stack);
        PState s = st(p);
        switch (mid) {
            case "pills" -> {
                stack.decrement(1);
                s.pillsUsed++;
                if (s.pillsUsed > cfg.maxPillsUse) {
                    effect(p, StatusEffects.NAUSEA, 200, 0);
                    hurt(p, null, 2);
                    notice(p, "Передозировка! Вам стало хуже", 2);
                } else {
                    p.setHealth(Math.min(p.getMaxHealth(), p.getHealth() + 2));
                    notice(p, "+1 ❤", 1);
                }
                return true;
            }
            case "medkit" -> {
                stack.decrement(1);
                p.setHealth(p.getMaxHealth());
                notice(p, "Вы полностью вылечились", 1);
                return true;
            }
            case "radio" -> {
                if (cfg.escapeHelicopter && location instanceof ChristmasFactoryLocation) { notice(p, "Для вызова полиции используйте телефон", 3); return true; }
                if (location.policeCalled() || s.role != Role.PEACEFUL) return true;
                stack.decrement(1);
                location.markPoliceCalled();
                startHunt();
                return true;
            }
            default -> { return false; }
        }
    }

    // ============================================================ combat
    /** @return true to cancel the vanilla attack */
    public boolean onAttack(ServerPlayerEntity attacker, Entity target) {
        if (!running()) return false;
        PState a = st(attacker);
        a.lastActivityTick=tick;
        if (!isActive(attacker) || a.stun > 0) return true;
        if (a.hitCd > 0) return true;
        // body doll left behind by a camera viewer
        if (target instanceof InteractionEntity && a.role == Role.MANIAC) {
            if (!Items.mid(held(attacker)).equals("axe")) return true;
            for (ServerPlayerEntity v : online()) {
                PState vs = st(v);
                if (vs.inCam && target.getUuid().equals(vs.doll)) {
                    endCamera(v, vs, true);
                    hurt(v, attacker, 2);
                    stun(attacker, 60);
                    notice(v, "Маньяк нашёл вас у монитора!", 2);
                    return true;
                }
            }
            return true;
        }
        if (!(target instanceof ServerPlayerEntity victim)) return true;
        PState v = st(victim);
        v.lastActivityTick=tick;
        a.hitCd = 10;
        if (a.role == Role.MANIAC && (v.role == Role.PEACEFUL || v.role == Role.POLICE)) {
            if (!Items.mid(held(attacker)).equals("axe")) return true;
            if (attacker.getAttackCooldownProgress(0.5f) < 0.8f) return true;
            attacker.resetLastAttackedTicks();
            if (v.instinctPct > 0 && rnd.nextInt(100) < v.instinctPct) {
                Ents.playAt(world(), victim.getPos(), "minecraft:entity.player.attack.nodamage", 1, 1.2f);
                notice(attacker, "Промах!", 3);
                notice(victim, "Вы увернулись от удара!", 1);
                return true;
            }
            hurt(victim, attacker, hunt() ? 1000 : 2);
            stun(attacker, 100, false);
            return true;
        }
        if (v.role == Role.MANIAC && a.role == Role.PEACEFUL) {
            ItemStack h = held(attacker);
            if (Items.mid(h).equals("key") && Items.data(h).getString("key").equals("crowbar")) {
                if (a.crowbarCd > 0) { notice(attacker, "Монтировка: подождите " + (a.crowbarCd / 20 + 1) + " с", 3); return true; }
                if (attacker.distanceTo(victim) > 3.5) return true;
                a.crowbarCd = 400;
                if (rnd.nextFloat() < 0.3f) {
                    notice(attacker, "Монтировка соскочила!", 2);
                    return true;
                }
                stun(victim, 60 + rnd.nextInt(41), true);
                spendCrowbar(attacker, h, 1);
                notice(attacker, "Маньяк оглушён — бегите!", 1);
                if(a.paidStuns<2){a.paidStuns++;shop.reward(attacker,10,"Оглушение");}
                if(wasRecentlyHitByManiac(victim.getUuid())&&a.paidRescues<2){a.paidRescues++;shop.reward(attacker,8,"Спасение");}
            } else {
                stun(victim, cfg.stunSeconds * 20, true);
            }
            return true;
        }
        if (v.role == Role.MANIAC && a.role == Role.POLICE) {
            if (attacker.getAttackCooldownProgress(0.5f) < 0.8f) return true;
            attacker.resetLastAttackedTicks();
            hurt(victim, attacker, Items.mid(held(attacker)).equals("baton") ? 2 : 1);
            stun(victim, 20);
            return true;
        }
        return true; // no friendly fire
    }

    private static int firstReadySlot(int[] cooldowns) {
        for (int i = 0; i < cooldowns.length; i++) if (cooldowns[i] == 0) return i;
        return -1;
    }

    boolean allowDamage;

    public boolean allowDamage(ServerPlayerEntity p) { return !running() || !players.containsKey(p.getUuid()) || allowDamage; }

    public void hurt(ServerPlayerEntity p, ServerPlayerEntity by, float amount) {
        PState victimState=st(p); victimState.lastActivityTick=tick;
        if(by!=null&&role(by)==Role.MANIAC){victimState.lastManiacHit=tick;victimState.lastManiacAttacker=by.getUuid();st(by).lastActivityTick=tick;if(victimState.holdKey!=null&&role(p)==Role.PEACEFUL)shop.reward(by,(int)Math.round(2*maniacRewardK),"Срыв действия");}
        allowDamage = true;
        try {
            ServerWorld w = world();
            p.damage(w, by != null ? w.getDamageSources().playerAttack(by) : w.getDamageSources().magic(), amount);
        } finally { allowDamage = false; }
        if (p.getHealth() <= 0 || p.isDead()) eliminate(p, by);
    }

    void stun(ServerPlayerEntity p, int ticks) {
        stun(p,ticks,false);
    }
    void stun(ServerPlayerEntity p, int ticks, boolean reducible) {
        if(reducible&&role(p)==Role.MANIAC){int lvl=st(p).tenacityLvl;ticks=Math.max(20,ticks-lvl*10);}
        PState s = st(p);
        s.stun = Math.max(s.stun, ticks);
        effect(p, StatusEffects.BLINDNESS, ticks + 10, 0);
        effect(p, StatusEffects.SLOWNESS, ticks, 6);
        effect(p, StatusEffects.JUMP_BOOST, ticks, 128);
        effect(p, StatusEffects.MINING_FATIGUE, ticks, 4);
        Ents.playAt(world(), p.getPos(), "minecraft:entity.player.attack.knockback", 1, 0.6f);
        notice(p, "Вы оглушены!", 2);
    }

    /** Called instead of vanilla death. */
    public boolean onDeath(ServerPlayerEntity p) {
        if (!running() || !players.containsKey(p.getUuid())) return true;
        p.setHealth(p.getMaxHealth());
        eliminate(p, null);
        return false;
    }

    void eliminate(ServerPlayerEntity p, ServerPlayerEntity by) {
        PState s = st(p);
        if (!isActive(p)) return;
        ServerWorld w = world();
        vents.evict(p);
        Crawl.drop(server, p.getUuid());
        if (s.inCam) endCamera(p, s, false);
        p.setHealth(p.getMaxHealth());
        Role was = s.role;
        s.deathTick=tick;
        if(by!=null&&role(by)==Role.MANIAC){boolean escapeZone=location.escapeAt(p.getBoundingBox(),phase==Phase.POLICE)!=null;shop.reward(by,(int)Math.round((escapeZone?8:6)*maniacRewardK),escapeZone?"Срыв побега":"Убийство");}
        if (was == Role.PEACEFUL || was == Role.POLICE) {
            // corpse with loot
            List<ItemStack> loot = new ArrayList<>();
            for (int i = 0; i < p.getInventory().size(); i++) {
                ItemStack it = p.getInventory().getStack(i);
                if (!it.isEmpty() && !Items.mid(it).equals("baton")) loot.add(it.copy());
            }
            Vec3d at = p.getPos();
            ItemStack corpseModel = model("dead");
            net.minecraft.nbt.NbtCompound corpseData = Items.data(corpseModel);
            corpseData.putString("corpse_owner", p.getUuid().toString());
            Items.setData(corpseModel, corpseData);
            Ents.item(w, at.add(0, 0.1, 0), corpseModel, 1f, p.getYaw(), null);
            InteractionEntity ie = Ents.interaction(w, at, 1.2f, 0.5f);
            if (ie != null) objs.put(ie.getUuid(), new Obj("corpse", ItemStack.EMPTY, null, loot));
            Ents.playAt(w, at, "minecraft:entity.player.death", 1.2f, 0.8f);
            if (cfg.infection && was == Role.PEACEFUL) {
                prepare(p, Role.MANIAC);
                title(p, "ЗАРАЖЁН", 0xE03030, "Теперь вы на стороне маньяка");
                noticeAll(s.name + " стал маньяком!", 2);
                checkEnd();
                return;
            }
            noticeAll(s.name + (was == Role.POLICE ? " (полиция) погиб" : " погиб"), 2);
        } else if (was == Role.MANIAC) {
            noticeAll("Маньяк " + s.name + " обезврежен!", 4);
        }
        s.role = Role.DEAD;
        p.getInventory().clear();
        p.clearStatusEffects();
        clearMods(p);
        p.changeGameMode(GameMode.SPECTATOR);
        joinTeam(p, "hub");
        title(p, "ВЫ ПОГИБЛИ", 0x9A9A9A, phase == Phase.HUNT || location.policeCalled() ? "Ждите полицию..." : "Наблюдайте за игрой");
        checkEnd();
    }

    public void escape(ServerPlayerEntity p, String how) {
        PState s = st(p);
        if (s.role != Role.PEACEFUL && s.role != Role.POLICE) return;
        s.lastActivityTick=tick;
        if (s.inCam) endCamera(p, s, false);
        s.role = Role.ESCAPED;
        p.getInventory().clear();
        p.clearStatusEffects();
        p.changeGameMode(GameMode.SPECTATOR);
        title(p, "ВЫ СБЕЖАЛИ", 0x40D080, how);
        shop.reward(p, 12, "Побег");
        noticeAll(s.name + " сбежал " + how + "!", 4);
        checkEnd();
    }

    void checkEnd() {
        if (phase == Phase.ENDING || phase == Phase.LOBBY) return;
        int maniacs = withRole(Role.MANIAC).size();
        int peaceful = withRole(Role.PEACEFUL).size();
        int police = withRole(Role.POLICE).size();
        long escaped = players.values().stream().filter(x -> x.role == Role.ESCAPED).count();
        if (maniacs == 0) finish(false, "Маньяк обезврежен");
        else if (peaceful == 0 && police == 0) {
            if (escaped > 0) finish(false, "Сбежали: " + escaped);
            else finish(true, "Никто не выжил");
        }
    }

    void finish(boolean maniacWon, String reason) {
        phase = Phase.ENDING;
        endTimer = 200;
        boolean teamEscape=players.values().stream().anyMatch(state->state.role==Role.ESCAPED);
        List<String> team = new ArrayList<>();
        for (PState s : players.values())
            if (s.survivorSide && s.name != null)
                team.add((s.role == Role.ESCAPED ? "2" : s.role == Role.DEAD ? "0" : "1") + s.name);
        for (ServerPlayerEntity p : online()) {
            PState s = players.get(p.getUuid());
            if (s == null) continue;
            boolean maniacSide = s.role == Role.MANIAC || (s.role == Role.DEAD && !s.survivorSide);
            if(!maniacWon&&teamEscape&&s.survivorSide)shop.reward(p,8,"Победа команды");
            if(maniacWon&&maniacSide)shop.reward(p,12,"Полная победа");
            boolean diedEarly=s.role==Role.DEAD&&s.deathTick>=0;
            double elapsedForScale=diedEarly?s.deathTick:elapsed;
            double fraction=elapsedForScale/(double)(cfg.gameMinutes*60*20); double early=fraction<1.0/6?0.25:fraction<1.0/3?0.5:fraction<2.0/3?0.75:1.0;
            double activity=tick-s.lastActivityTick>3600?0.3:1.0;
            int earned=shop.finalizeRound(p,s,diedEarly?early:1);
            List<Net.StatsLine> lines=new ArrayList<>();s.ledger.forEach((label,v)->lines.add(new Net.StatsLine(label,v[0],v[1])));
            List<String> mods=new ArrayList<>();mods.add("Состав "+initialSurvivors+"/"+initialManiacs+" ×"+String.format(Locale.ROOT,"%.2f",maniacRewardK));
            if(diedEarly&&early<1){int seconds=(int)(s.deathTick/20);boolean clamped=s.deathTick<(long)cfg.gameMinutes*60*20/3;mods.add("☠ Ранняя смерть "+seconds/60+":"+String.format(Locale.ROOT,"%02d",seconds%60)+" ×"+early+" → "+earned+(clamped?" (лимит 3–10)":""));}
            if(activity<1&&(s.ledger.containsKey("Пассивный доход")||s.ledger.containsKey("Победа команды")))mods.add("Пассив/команда ×0.3 (простой)");
            String roleName=s.survivorSide?"ВЫЖИВШИЙ":"МАНЬЯК";
            var goal = shop.nextGoal(p.getUuid(), !s.survivorSide);
            if(ServerPlayNetworking.canSend(p,Net.Stats.ID))ServerPlayNetworking.send(p,new Net.Stats(roleName.trim(),reason,elapsed/20,lines,mods,earned,shop.wallet.get(p.getUuid()).coins,
                    maniacWon, team, goal.getKey(), goal.getValue()));
        }
        for (UUID id : players.keySet()) if (server.getPlayerManager().getPlayer(id) == null) shop.payLeft(id);
        for (ServerPlayerEntity p : online()) {
            if (!players.containsKey(p.getUuid())) continue;
            title(p, maniacWon ? "МАНЬЯК ПОБЕДИЛ" : "ВЫЖИВШИЕ ПОБЕДИЛИ", maniacWon ? 0xE03030 : 0x40D080, reason);
            Ents.play(p, maniacWon ? "custom.sounds.alarm" : "minecraft:ui.toast.challenge_complete", 0.7f, 1f);
        }
    }

    // ============================================================ hunt / police
    void startHunt() {
        phase = Phase.HUNT;
        huntLeft = cfg.huntSeconds * 20;
        for (ServerPlayerEntity m : withRole(Role.MANIAC)) {
            effect(m, StatusEffects.SPEED, huntLeft, 0);
            effect(m, StatusEffects.GLOWING, huntLeft, 0);
        }
        for (ServerPlayerEntity p : online()) {
            if (!players.containsKey(p.getUuid())) continue;
            Ents.play(p, "custom.sounds.alarm", 0.8f, 0.8f);
            notice(p, "ОХОТА НАЧАЛАСЬ", 4);
        }
    }

    void policeArrive() {
        phase = Phase.POLICE;
        policeLeft = cfg.policeHuntSeconds * 20;
        location.openRoof();
        helicopter.openDoor();
        ServerWorld w = world();
        double[] sp = cfg.escapeHelicopter ? helicopter.policeSpawn() : Camp.POLICE_SPAWN;
        int slots = cfg.maxPolicemen;
        for (ServerPlayerEntity p : sp == null ? List.<ServerPlayerEntity>of() : withRole(Role.DEAD)) {
            if (slots-- <= 0) break;
            prepare(p, Role.POLICE);
            p.teleport(w, sp[0] + 0.5, sp[1], sp[2] + 0.5, Set.of(), (float) sp[3], 0, true);
            title(p, "ПОЛИЦИЯ", 0x5599FF, "Обезвредьте маньяка");
        }
        if (sp == null) noticeAll("Точка появления полиции не настроена", 3);
        noticeAll("ВЫЕХАЛА ПОЛИЦИЯ", 4);
        for (ServerPlayerEntity p : online()) if (players.containsKey(p.getUuid()))
            Ents.play(p, "minecraft:block.bell.use", 1f, 0.8f);
        for (ServerPlayerEntity m : withRole(Role.MANIAC)) { m.removeStatusEffect(StatusEffects.SPEED); m.removeStatusEffect(StatusEffects.GLOWING); }
    }

    // ============================================================ blackout
    void startBlackout() {
        blackout = true;
        CopperLights.setDark(world(), true);
        setRubilnikModel("rubilnik_off");
        for (ServerPlayerEntity p : online()) {
            Role r = role(p);
            Ents.play(p, "custom.sounds.power_down", 1, 1);
            notice(p, "[Свет] Электричество отключено! Включить: удерживать ПКМ на рубильнике 5 секунд", 2);
            if (r == Role.PEACEFUL || r == Role.POLICE) {
                PState s = st(p);
                if (s.inCam) endCamera(p, s, false);
            } else if (r == Role.MANIAC) {
                effect(p, StatusEffects.NIGHT_VISION, -1, 0);
            }
        }
        playRubilniki(0.8f);
    }

    void endBlackout() {
        if (!blackout) return;
        blackout = false;
        blackoutCd = 90 * 20;
        CopperLights.setDark(world(), false);
        setRubilnikModel("rubilnik_on");
        for (ServerPlayerEntity p : online()) {
            p.removeStatusEffect(StatusEffects.DARKNESS);
            if (role(p) == Role.MANIAC) p.removeStatusEffect(StatusEffects.NIGHT_VISION);
            if (players.containsKey(p.getUuid())) {
                Ents.play(p, "custom.sounds.power_up", 1, 1);
                notice(p, "[Свет] Электричество восстановлено", 1);
            }
        }
        playRubilniki(1.2f);
    }

    void playRubilniki(float pitch) {
        for (UUID id : rubilnikModels.keySet()) {
            Entity hit = world().getEntity(id);
            if (hit != null) Ents.playAt(world(), hit.getPos(), "minecraft:block.lever.click", 1, pitch);
        }
    }

    void spawnRubilnik(ServerWorld w) {
        spawnRubilnikAt(w, cfg.rubilnik);
        if (cfg.rubilniki != null) for (String value : cfg.rubilniki.values()) spawnRubilnikAt(w, value);
    }

    void spawnRubilnikAt(ServerWorld w, String setting) {
        if (setting == null) return;
        String[] a = setting.split(",");
        if (a.length != 4) return;
        try {
            Vec3d at = new Vec3d(Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2]));
            float yaw = Float.parseFloat(a[3]);
            var display = Ents.item(w, at, model(blackout ? "rubilnik_off" : "rubilnik_on"),
                    1.2f, yaw, new Vector3f(0, 0.6f, 0));
            if (display == null) return;
            display.setTransformationMode(net.minecraft.item.ModelTransformationMode.FIXED);
            var hit = Ents.interaction(w, at, 0.8f, 1.2f);
            if (hit == null) { display.discard(); return; }
            rubilnikModels.put(hit.getUuid(), display.getUuid());
            objs.put(hit.getUuid(), new Obj("rubilnik", ItemStack.EMPTY, display.getUuid(), null));
        } catch (NumberFormatException ignored) {}
    }

    void removeRubilnik(ServerWorld w) {
        rubilnikModels.forEach((hit, display) -> {
            Ents.kill(w, hit);
            Ents.kill(w, display);
            objs.remove(hit);
        });
        rubilnikModels.clear();
    }

    void setRubilnikModel(String modelName) {
        for (UUID id : rubilnikModels.values()) {
            if (world().getEntity(id) instanceof DisplayEntity.ItemDisplayEntity display)
                display.setItemStack(model(modelName));
        }
    }

    static final Set<String> ARTIFACT_TAGS = Set.of(
            "Item", "Item_interact", "temp",
            "locked_doors", "key_need", "door_marker", "door_model",
            "snow_pile", "snow_cursor", "ny_ceiling", "ny_new",
            "truck_display", "truck_fuel_interaction", "truck_crowbar_interaction", "truck_crowbar_display", "truck_crowbar_stage1",
            "escape_boat", "boat_display", "boat_seat", "boat_seat_1", "boat_seat_2", "boat_seat_3", "boat_seat_4",
            "boat_seat_interaction", "boat_motor_interaction", "boat_motor_display", "boat_rider",
            "radio_display", "radio_interaction", "motor_table_interaction", "motor_table_display", "motor_assembly_display",
            "crowbar_hitbox", "player_doll_model", "corpse", "falling_corpse", "trap_part", "tw_b",
            "blackout_panel", "blackout_model");

    static boolean isArtifact(Entity e) {
        if (e instanceof net.minecraft.entity.ItemEntity) return true;
        for (String t : e.getCommandTags()) if (t.equals(Ents.TAG) || t.startsWith("door_int_") || ARTIFACT_TAGS.contains(t)) return true;
        return false;
    }

    public int cleanArtifacts() {
        if (running()) return -1;
        int n = 0;
        for (ServerWorld w : server.getWorlds()) {
            List<Entity> list = new ArrayList<>();
            for (Entity e : w.iterateEntities()) if (e != null && !(e instanceof PlayerEntity) && isArtifact(e)) list.add(e);
            list.forEach(Entity::discard);
            n += list.size();
        }
        objs.clear();
        rubilnikModels.clear();
        return n;
    }

    void spawnCoalPile(ServerWorld w) {
        String[] a = cfg.coalPile.split(",");
        if (a.length != 4) return;
        Vec3d at;
        try { at = new Vec3d(Double.parseDouble(a[0]), Double.parseDouble(a[1]), Double.parseDouble(a[2])); }
        catch (NumberFormatException e) { return; }
        var d = Ents.block(w, at, Blocks.COAL_BLOCK.getDefaultState(), new Vector3f(0.8f, 0.8f, 0.8f), new Vector3f(-0.4f, 0, -0.4f));
        if (d != null) coalModel = d.getUuid();
        obj(w, at, 0.9f, 0.9f, "coal");
    }

    void removeCoalPile(ServerWorld w) {
        Ents.kill(w, coalModel);
        coalModel = null;
        objs.entrySet().removeIf(e -> {
            if (!e.getValue().kind().equals("coal")) return false;
            Ents.kill(w, e.getKey());
            return true;
        });
    }

    public void placeCoalPile(Vec3d pos, float yaw) {
        cfg.coalPile = String.format(Locale.ROOT, "%.3f,%.3f,%.3f,%.1f", pos.x, pos.y, pos.z, yaw);
        cfg.save();
        if (!running()) return;
        ServerWorld w = world();
        removeCoalPile(w);
        spawnCoalPile(w);
    }

    ActionResult lightCampfire(ServerPlayerEntity p, PState s, BlockPos pos) {
        if (s.role != Role.MANIAC || !Items.mid(held(p)).equals("coal")) return null;
        ServerWorld w = world();
        BlockState b = w.getBlockState(pos);
        if (!(b.getBlock() instanceof CampfireBlock)) return null;
        if (b.get(CampfireBlock.LIT)) { notice(p, "Костёр уже горит", 0); return ActionResult.FAIL; }
        if (b.get(CampfireBlock.WATERLOGGED)) return ActionResult.FAIL;
        w.setBlockState(pos, b.with(CampfireBlock.LIT, true));
        fires.put(pos.toImmutable(), 2400);
        for (ServerPlayerEntity q : online()) if (players.containsKey(q.getUuid())) effect(q, StatusEffects.FIRE_RESISTANCE, 60, 0);
        consumeHeld(p);
        Ents.playAt(w, Vec3d.ofCenter(pos), "minecraft:item.flintandsteel.use", 1, 1);
        notice(p, "Костёр разожжён на 2 минуты", 1);
        return ActionResult.SUCCESS;
    }

    void tickFires(ServerWorld w) {
        if (fires.isEmpty()) return;
        if (tick % 20 == 0) {
            for (ServerPlayerEntity p : online()) if (players.containsKey(p.getUuid())) effect(p, StatusEffects.FIRE_RESISTANCE, 60, 0);
        }
        boolean out = false;
        Iterator<Map.Entry<BlockPos, Integer>> it = fires.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Integer> e = it.next();
            BlockPos pos = e.getKey();
            BlockState b = w.getBlockState(pos);
            if (!(b.getBlock() instanceof CampfireBlock) || !b.get(CampfireBlock.LIT)) {
                it.remove(); fireTouched.remove(pos);
                out = true;
                continue;
            }
            int left = e.getValue() - 1;
            if (left <= 0) {
                w.setBlockState(pos, b.with(CampfireBlock.LIT, false));
                Ents.playAt(w, Vec3d.ofCenter(pos), "minecraft:block.fire.extinguish", 1, 1);
                it.remove(); fireTouched.remove(pos);
                out = true;
                continue;
            }
            e.setValue(left);
            Box zone = new Box(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 2, pos.getZ() + 1);
            Set<UUID> touched = fireTouched.computeIfAbsent(pos, k -> new HashSet<>());
            for (ServerPlayerEntity p : online()) {
                PState s = players.get(p.getUuid());
                if (s == null || p.isSpectator() || (s.role != Role.PEACEFUL && s.role != Role.POLICE)) continue;
                if (p.getBoundingBox().intersects(zone)) {
                    if (touched.add(p.getUuid())) hurt(p, null, 1);
                } else touched.remove(p.getUuid());
            }
        }
        if (out && fires.isEmpty()) noticeRole(Role.MANIAC, "Уголь снова доступен", 3);
    }

    public void placeRubilnik(Vec3d pos, float yaw) {
        cfg.rubilnik = rubilnikSetting(pos, yaw);
        cfg.save();
        refreshRubilniki();
    }

    private String rubilnikSetting(Vec3d pos, float yaw) {
        return String.format(Locale.ROOT, "%.3f,%.3f,%.3f,%.1f", pos.x, pos.y, pos.z, yaw);
    }

    private void refreshRubilniki() {
        if (!running()) return;
        ServerWorld w = world();
        removeRubilnik(w);
        if (cfg.blackout) spawnRubilnik(w);
    }

    public boolean addRubilnik(String id, Vec3d pos, float yaw) {
        if (id.equals("default")) return false;
        if (cfg.rubilniki == null) cfg.rubilniki = new LinkedHashMap<>();
        if (cfg.rubilniki.containsKey(id)) return false;
        cfg.rubilniki.put(id, rubilnikSetting(pos, yaw));
        cfg.save();
        refreshRubilniki();
        return true;
    }

    public boolean removeRubilnik(String id) {
        boolean removed;
        if (id.equals("default")) {
            removed = !cfg.rubilnik.isEmpty();
            cfg.rubilnik = "";
        } else removed = cfg.rubilniki != null && cfg.rubilniki.remove(id) != null;
        if (removed) { cfg.save(); refreshRubilniki(); }
        return removed;
    }

    public List<String> rubilnikIds() {
        List<String> ids = new ArrayList<>();
        if (!cfg.rubilnik.isEmpty()) ids.add("default");
        if (cfg.rubilniki != null) ids.addAll(cfg.rubilniki.keySet());
        return ids;
    }

    // ============================================================ cameras
    void startCamera(ServerPlayerEntity p, PState s) {
        if (!cfg.cameras) return;
        if (blackout) { notice(p, "Нет питания — камеры не работают", 3); return; }
        if (s.camCd > 0) { notice(p, "Монитор перегрет: " + (s.camCd / 20 + 1) + " с", 3); return; }
        scanCameras(world());
        if (cameras.isEmpty()) { notice(p, "На карте не найдено ни одной камеры (camera_l1_*)", 3); return; }
        ServerWorld w = world();
        s.inCam = true; s.camIdx = 0; s.camTime = 40 * 20;
        s.camOrigin = p.getPos(); s.camYaw = p.getYaw(); s.camPitch = p.getPitch();
        var dollModel = Ents.display(w, s.camOrigin, model("man_camera"), ModelTransformationMode.NONE, s.camYaw,
                new Vector3f(0, 0.5f, 0), new Quaternionf(), new Vector3f(0.97f));
        InteractionEntity dollHitbox = Ents.interaction(w, s.camOrigin, 0.6f, 1.8f);
        if (dollModel != null) s.dollModel = dollModel.getUuid();
        if (dollHitbox != null) s.doll = dollHitbox.getUuid();
        p.changeGameMode(GameMode.SPECTATOR);
        p.setCameraEntity(cameras.get(0));
        sendCameraView(p, cameras.get(0));
        Ents.play(p, "custom.sounds.camera_beep", 0.6f, 1);
    }

    public void switchCamera(ServerPlayerEntity p, int dir) {
        PState s = st(p);
        if (!s.inCam || cameras.isEmpty()) return;
        s.camIdx = Math.floorMod(s.camIdx + dir, cameras.size());
        p.setCameraEntity(cameras.get(s.camIdx));
        sendCameraView(p, cameras.get(s.camIdx));
        Ents.play(p, "custom.sounds.camera_switch", 0.6f, 1);
    }

    void endCamera(ServerPlayerEntity p, PState s, boolean overheat) {
        if (!s.inCam) return;
        s.inCam = false;
        if (ServerPlayNetworking.canSend(p, Net.CameraView.ID))
            ServerPlayNetworking.send(p, new Net.CameraView(false, 0, 0));
        s.camCd = overheat ? 15 * 20 : 5 * 20;
        Ents.kill(world(), s.doll);
        Ents.kill(world(), s.dollModel);
        s.doll = null; s.dollModel = null;
        p.setCameraEntity(p);
        p.changeGameMode(GameMode.ADVENTURE);
        if (s.camOrigin != null) p.teleport(world(), s.camOrigin.x, s.camOrigin.y, s.camOrigin.z, Set.of(), s.camYaw, s.camPitch, true);
    }

    private void sendCameraView(ServerPlayerEntity player, Entity camera) {
        if (ServerPlayNetworking.canSend(player, Net.CameraView.ID))
            ServerPlayNetworking.send(player, new Net.CameraView(true, camera.getYaw(), camera.getPitch()));
    }

    // ============================================================ highlight
    public Role roleOf(UUID id) {
        PState s = players.get(id);
        return s == null ? Role.NONE : s.role;
    }

    public boolean canCrawl(ServerPlayerEntity p) {
        if (!running()) return !p.isSpectator();
        PState s = players.get(p.getUuid());
        return s != null && (s.role == Role.PEACEFUL || s.role == Role.POLICE || s.role == Role.MANIAC) && !s.inCam;
    }

    public boolean onSwapHands(ServerPlayerEntity p) {
        if (!running() || role(p) != Role.PEACEFUL) return false;
        highlight(p);
        p.currentScreenHandler.syncState();
        return true;
    }

    public void highlight(ServerPlayerEntity p) {
        if (!running() || role(p) != Role.PEACEFUL) return;
        PState s = st(p);
        if (s.glowCd > 0) { notice(p, "Подсветка перезаряжается: " + (s.glowCd / 20 + 1) + " с", 3); return; }
        s.glowCd = 30 * 20;
        itemsGlow = 10 * 20;
        setItemsGlow(true);
        Ents.play(p, "minecraft:block.amethyst_block.chime", 1, 1.4f);
    }

    void setItemsGlow(boolean on) {
        ServerWorld w = world();
        for (Obj o : objs.values()) {
            if (!o.kind.equals("pickup") || o.display == null) continue;
            if (w.getEntity(o.display) instanceof DisplayEntity d) { d.setGlowing(on); d.setGlowColorOverride(0xFFD34D); }
        }
    }

    // ============================================================ snow
    void spawnSnow(ServerWorld w) {
        int placed = 0;
        for (int attempt = 0; attempt < 4000 && placed < 70; attempt++) {
            int x = Camp.SNOW_X1 + rnd.nextInt(Camp.SNOW_X2 - Camp.SNOW_X1 + 1);
            int z = Camp.SNOW_Z1 + rnd.nextInt(Camp.SNOW_Z2 - Camp.SNOW_Z1 + 1);
            if (!w.isChunkLoaded(x >> 4, z >> 4)) continue;
            int top = Math.min(Camp.SNOW_Y2, w.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1);
            BlockPos ground = new BlockPos(x, top, z);
            if (top < Camp.SNOW_Y1) continue;
            String id = Registries.BLOCK.getId(w.getBlockState(ground).getBlock()).getPath();
            if (!(id.contains("snow") || id.equals("grass_block"))) continue;
            if (!w.getBlockState(ground.up()).isAir()) continue;
            Vec3d c = Vec3d.ofBottomCenter(ground.up());
            var d = Ents.block(w, c, Blocks.SNOW.getDefaultState().with(net.minecraft.block.SnowBlock.LAYERS, 3),
                    new Vector3f(0.9f), new Vector3f(-0.45f, 0, -0.45f));
            InteractionEntity e = Ents.interaction(w, c, 0.9f, 0.5f);
            if (d != null && e != null) { objs.put(e.getUuid(), new Obj("snow", ItemStack.EMPTY, d.getUuid(), null)); placed++; }
        }
    }

    void tickSnowballs(ServerWorld w) {
        for (SnowballEntity ball : w.getEntitiesByType(EntityType.SNOWBALL, Camp.MAP, b -> b.age > 1)) {
            if (!Items.mid(ball.getStack()).equals("snowball")) continue;
            Vec3d vel = ball.getVelocity();
            Vec3d dir = vel.lengthSquared() < 1.0E-4 ? Vec3d.ZERO : vel.normalize();
            ServerPlayerEntity hit = null;
            for (int k = 0; k <= 4 && hit == null; k++) {
                Vec3d at = ball.getPos().add(dir.multiply(k * 0.5)).subtract(0, 0.9, 0);
                for (ServerPlayerEntity p : online()) {
                    if (p.isSpectator() || p == ball.getOwner()) continue;
                    PState s = players.get(p.getUuid());
                    if (s == null || s.down > 0) continue;
                    if (p.getPos().distanceTo(at) <= 0.85) { hit = p; break; }
                }
            }
            if (hit == null) continue;
            knockDown(hit, players.get(hit.getUuid()));
            w.spawnParticles(ParticleTypes.SNOWFLAKE, ball.getX(), ball.getY() - 0.1, ball.getZ(), 25, 0.3, 0.3, 0.3, 0.1);
            Ents.playAt(w, ball.getPos(), "minecraft:block.snow.break", 1, 0.8f);
            ball.discard();
        }
    }

    void knockDown(ServerPlayerEntity p, PState s) {
        s.down = 60;
        effect(p, StatusEffects.SLOWNESS, 60, 6);
        effect(p, StatusEffects.JUMP_BOOST, 60, 128);
        Crawl.set(server, p.getUuid(), "knock", true);
        Ents.playAt(world(), p.getPos(), "minecraft:entity.player.big_fall", 0.8f, 1);
        notice(p, "Вас сбили снежком!", 3);
    }

    // ============================================================ tick
    public void tick() {
        if (server == null) return;
        phoneSpawns.tick(world());
        shop.tick();
        if (phase == Phase.LOBBY) {
            for (ServerPlayerEntity lp : online()) sendLobbyInfo(lp, server.getTicks() % 20 == 0);
            return;
        }
        tick++;
        ServerWorld w = world();
        if (phase == Phase.ENDING) {
            if (--endTimer <= 0) stop(true);
            else for (ServerPlayerEntity p : online()) { PState s = players.get(p.getUuid()); if (s != null) sendHud(p, s, false); }
            return;
        }
        elapsed++;
        helicopter.tick();
        if (cfg.gameTimer && phase == Phase.RUNNING && --timeLeft <= 0) { finish(true, "Время вышло"); return; }
        if (phase == Phase.HUNT && --huntLeft <= 0) policeArrive();
        if (phase == Phase.POLICE && --policeLeft <= 0) {
            for (ServerPlayerEntity p : withRole(Role.POLICE)) { st(p).role = Role.DEAD; p.getInventory().clear(); p.changeGameMode(GameMode.SPECTATOR); }
            noticeAll("Полиция уехала", 2);
            phase = Phase.RUNNING;
            checkEnd();
            if (phase == Phase.ENDING) return;
        }
        if (blackoutCd > 0 && !blackout && --blackoutCd == 0 && !rubilnikModels.isEmpty()) noticeRole(Role.MANIAC, "Рубильник снова готов", 3);
        if (itemsGlow > 0 && --itemsGlow == 0) setItemsGlow(false);

        location.tick(w);
        panelVisual.tick(w, tick);
        tickFires(w);
        vents.tick(w);
        levers.tick(w);
        tickTraps(w);
        tickGrenades(w);
        if (cfg.newYear) tickSnowballs(w);

        for (ServerPlayerEntity p : online()) {
            PState s = players.get(p.getUuid());
            if (s == null) continue;
            tickPlayer(w, p, s);
            sendHud(p, s, false);
        }
        if (tick % 20 == 0) checkEnd();
    }

    void tickPlayer(ServerWorld w, ServerPlayerEntity p, PState s) {
        if(s.role==Role.MANIAC){for(ServerPlayerEntity survivor:withRole(Role.PEACEFUL))if(survivor.squaredDistanceTo(p)<=144){s.lastActivityTick=tick;st(survivor).lastActivityTick=tick;}}
        if (s.stun > 0) s.stun--;
        if (s.crowbarCd > 0) s.crowbarCd--;
        if (s.glowCd > 0) s.glowCd--;
        if (s.hitCd > 0) s.hitCd--;
        if (s.camCd > 0) s.camCd--;
        if (s.holdKey != null && tick - s.holdLast > 6) { s.holdKey = null; s.holdTicks = 0; }
        for (int i = 0; i < Math.max(s.bearCd.length, s.wireCd.length); i++) {
            if (i < s.bearCd.length && s.bearCd[i] > 0 && --s.bearCd[i] == 0 && s.role == Role.MANIAC) { p.getInventory().offerOrDrop(Items.bearTrap()); notice(p, "Капкан готов", 0); }
            if (i < s.wireCd.length && s.wireCd[i] > 0 && --s.wireCd[i] == 0 && s.role == Role.MANIAC) { p.getInventory().offerOrDrop(Items.wire(false)); notice(p, "Растяжка готова", 0); }
        }
        if (s.wireA != null && --s.wirePending <= 0) {
            s.wireA = null;
            p.getInventory().remove(st -> Items.mid(st).equals("wire_end"), 64, p.playerScreenHandler.getCraftingInput());
        }
        // knock-down crawl
        if (s.down > 0) {
            s.down--;
            if (tick % 4 == 0) w.spawnParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 0.3, p.getZ(), 2, 0.3, 0.1, 0.3, 0.01);
            if (s.down == 0) Crawl.set(server, p.getUuid(), "knock", false);
        }
        if (s.shock > 0) {
            s.shock--;
            if (tick % 2 == 0) w.spawnParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + 1, p.getZ(), 3, 0.3, 0.6, 0.3, 0.3);
        }
        if (s.inCam) tickCamera(w, p, s);

        Role r = s.role;
        if(r==Role.PEACEFUL&&tick>0&&tick%6000==0&&s.passivePaid<cfg.gameMinutes/5){double mult=tick-s.lastActivityTick>3600?0.3:1.0;s.passiveCarry+=mult;if(s.passiveCarry>=1){int n=(int)s.passiveCarry;s.passiveCarry-=n;s.passivePaid+=n;shop.reward(p,n,"Пассивный доход");}}
        if (r == Role.PEACEFUL || r == Role.POLICE) {
            if (cfg.stamina) tickStamina(p, s);
            if ((blackout || cfg.darkMap) && !s.inCam) effect(p, StatusEffects.DARKNESS, 40, 0);
            tickCarry(p, s);
            if (s.role == Role.PEACEFUL && p.isUsingItem() && Items.mid(p.getActiveItem()).equals("radio")) radioDialogue(p);
            if (r == Role.PEACEFUL && tick % 5 == 0) tickHeartbeat(p, s);
            Box box = p.getBoundingBox();
            String how = helicopter.inEscapeZone(box) ? "на вертолёте" : location.escapeAt(box, phase == Phase.POLICE);
            if (how != null) escape(p, how);
        } else if (r == Role.MANIAC) {
            if (cfg.maniacStamina) tickStamina(p, s);
            if (cfg.darkMap && tick % 40 == 0) effect(p, StatusEffects.NIGHT_VISION, 400, 0);
            if (cfg.safeZones && !hunt()) tickSafezones(p);
            else safeZonePrevious.remove(p.getUuid());
            if (cfg.cameras) for (Entity cam : cameras) {
                if (cam != null && !cam.isRemoved() && cam.squaredDistanceTo(p) < 40 * 40 && tick % 10 == 0)
                    w.spawnParticles(p, new DustParticleEffect(0xFF2020, 1.2f), true, cam.getX(), cam.getY() + 0.6, cam.getZ(), 1, 0, 0, 0, 0);
            }
        }
    }

    void radioDialogue(ServerPlayerEntity p) {
        int left = p.getItemUseTimeLeft();
        boolean police = left == 199 || left == 120 || left == 40;
        String line = switch (left) {
            case 199 -> "Алло, вас слышно?";
            case 160 -> "Помогите, маньяк держит нас здесь!";
            case 120 -> "Приняли. Направляем помощь.";
            case 80 -> "Пожалуйста, поторопитесь!";
            case 40 -> "Держитесь, помощь уже в пути.";
            default -> null;
        };
        if (line == null) return;
        Text msg = Text.literal(police ? "[Полиция] " : "[Вы] ").formatted(police ? Formatting.BLUE : Formatting.GREEN)
                .append(Text.literal(line).formatted(Formatting.YELLOW));
        for (ServerPlayerEntity q : withRole(Role.PEACEFUL)) q.sendMessage(msg, true);
    }

    int staminaMax(PState s) {
        return s.role == Role.MANIAC ? cfg.maniacStaminaMax : cfg.survivorStamina;
    }

    int carriedWeight(ServerPlayerEntity p) {
        int weight = 0;
        for (int i = 0; i < p.getInventory().size(); i++) weight += Items.weight(p.getInventory().getStack(i));
        return weight;
    }

    void tickCarry(ServerPlayerEntity p, PState s) {
        int weight = carriedWeight(p);
        boolean over = weight > cfg.capacity;
        if (over) effect(p, StatusEffects.SLOWNESS, 60, 0);
        if (over && !s.overweight) notice(p, "Перегруз: " + weight + "/" + cfg.capacity + " — вы замедлены", 3);
        s.overweight = over;
    }

    void tickStamina(ServerPlayerEntity p, PState s) {
        boolean maniac = s.role == Role.MANIAC;
        int max = staminaMax(s);
        int sprint = maniac ? cfg.maniacStaminaSprint : cfg.survivorStaminaSprint;
        int jump = maniac ? cfg.maniacStaminaJump : cfg.survivorStaminaJump;
        int jumps = p.getStatHandler().getStat(Stats.CUSTOM, Stats.JUMP);
        int dj = jumps - s.lastJumps;
        s.lastJumps = jumps;
        if (p.isSprinting()) s.stamina -= sprint;
        else if (p.isOnGround()) { double gain=1+(maniac?0:s.staminaRegenPct/100.0); s.regenCarry+=gain; int whole=(int)s.regenCarry;s.stamina+=whole;s.regenCarry-=whole; }
        if (dj > 0) s.stamina -= jump * dj;
        s.stamina = Math.max(0, Math.min(max, s.stamina));
        if (s.stamina == 0) s.exhausted = true;
        if (s.exhausted && s.stamina >= max * 3 / 10) s.exhausted = false;
        if (s.exhausted) p.setSprinting(false);
        boolean low = s.stamina < max / 5;
        EntityAttributeInstance sp = p.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED);
        EntityAttributeInstance j = p.getAttributeInstance(EntityAttributes.JUMP_STRENGTH);
        if (sp != null && j != null) {
            if (low && !sp.hasModifier(STAMINA_SLOW)) {
                sp.addTemporaryModifier(new EntityAttributeModifier(STAMINA_SLOW, -0.03, EntityAttributeModifier.Operation.ADD_VALUE));
                j.addTemporaryModifier(new EntityAttributeModifier(STAMINA_JUMP, -0.43, EntityAttributeModifier.Operation.ADD_VALUE));
            } else if (!low && sp.hasModifier(STAMINA_SLOW)) {
                sp.removeModifier(STAMINA_SLOW);
                j.removeModifier(STAMINA_JUMP);
            }
        }
    }

    void tickHeartbeat(ServerPlayerEntity p, PState s) {
        double best = Double.MAX_VALUE;
        for (ServerPlayerEntity m : withRole(Role.MANIAC)) best = Math.min(best, m.squaredDistanceTo(p));
        s.redTier = best < 4 * 4 ? 3 : best < 7 * 7 ? 2 : best < 10 * 10 ? 1 : 0;
        int tier = best < 8 * 8 ? 3 : best < 16 * 16 ? 2 : best < 26 * 26 ? 1 : 0;
        if (tier == 0) { s.hbTier = 0; s.hbT = 0; return; }
        if (s.hbT > 0) s.hbT -= 5;
        if (tier != s.hbTier || s.hbT <= 0) {
            p.networkHandler.sendPacket(new net.minecraft.network.packet.s2c.play.StopSoundS2CPacket(Identifier.ofVanilla("custom.sounds.heartbeat_pulse"), null));
            s.hbTier = tier;
            s.hbT = tier == 1 ? 920 : tier == 2 ? 830 : 720;
            Ents.play(p, "custom.sounds.heartbeat_pulse", tier == 1 ? 0.35f : tier == 2 ? 0.65f : 1f, tier == 1 ? 0.9f : tier == 2 ? 1f : 1.15f);
        }
    }

    final Map<UUID, Vec3d> safeZonePrevious = new HashMap<>();

    void tickSafezones(ServerPlayerEntity p) {
        Vec3d now = p.getPos();
        Vec3d previous = safeZonePrevious.put(p.getUuid(), now);
        if (previous == null || previous.squaredDistanceTo(now) > 4) return;
        for (Camp.Safezone z : Camp.SAFEZONES) {
            Vec3d c = Vec3d.ofBottomCenter(z.pos());
            Direction in = z.dir();
            double nx = in.getOffsetX(), nz = in.getOffsetZ();
            double before = (previous.x - c.x) * nx + (previous.z - c.z) * nz;
            double after = (now.x - c.x) * nx + (now.z - c.z) * nz;
            if (before >= -0.2 || after < -0.2) continue;
            double t = (-0.2 - before) / (after - before);
            Vec3d crossing = previous.lerp(now, t);
            double across = (crossing.x - c.x) * nz - (crossing.z - c.z) * nx;
            if (Math.abs(across) > 0.75 || Math.abs(crossing.y - c.y) > 2.5) continue;
            Direction out = in.getOpposite();
            p.setVelocity(out.getOffsetX() * 0.35, 0.06, out.getOffsetZ() * 0.35);
            p.velocityModified = true;
            notice(p, "Безопасная зона — маньяку вход закрыт", 3);
            break;
        }
    }

    void tickCamera(ServerWorld w, ServerPlayerEntity p, PState s) {
        s.camTime--;
        if (p.getCameraEntity() == p || blackout) { endCamera(p, s, false); return; }
        if (s.camTime <= 0) {
            endCamera(p, s, true);
            notice(p, "Монитор перегрелся", 3);
            Ents.play(p, "custom.sounds.camera_static", 0.6f, 1);
        }
    }

    void tickTraps(ServerWorld w) {
        Iterator<Trap> it = traps.iterator();
        while (it.hasNext()) {
            Trap t = it.next();
            boolean remove = --t.life <= 0;
            if (!remove) {
                for (ServerPlayerEntity p : withRole(Role.PEACEFUL)) {
                    if (t.kind.equals("bear")) {
                        if (Math.abs(p.getY() - t.a.y) < 0.6 && Math.hypot(p.getX() - t.a.x, p.getZ() - t.a.z) < 0.55) {
                            hurt(p, null, 2);
                            effect(p, StatusEffects.SLOWNESS, 60, 3);
                            effect(p, StatusEffects.GLOWING, 200, 0);
                            w.spawnParticles(ParticleTypes.CRIT, t.a.x, t.a.y + 0.2, t.a.z, 20, 0.3, 0.1, 0.3, 0.4);
                            Ents.playAt(w, t.a, "custom.sounds.bear_snap", 1.5f, 1);
                            notice(p, "Капкан! −1 ❤", 2);
                            remove = true;
                            break;
                        }
                    } else if (segDist(p.getPos().add(0, 0.3, 0), t.a, t.b) < 0.5) {
                        PState s = st(p);
                        s.shock = 80;
                        effect(p, StatusEffects.SLOWNESS, 80, 6);
                        effect(p, StatusEffects.JUMP_BOOST, 80, 128);
                        effect(p, StatusEffects.GLOWING, 200, 0);
                        Ents.playAt(w, p.getPos(), "custom.sounds.electric_shock", 1, 1);
                        notice(p, "Вас бьёт током!", 2);
                        remove = true;
                        break;
                    }
                }
            }
            if (remove) { for (UUID u : t.parts) Ents.kill(w, u); it.remove(); }
        }
    }

    // ============================================================ shop items
    void throwGrenade(ServerPlayerEntity p, ItemStack stack) {
        ServerWorld w = world();
        ItemStack look = stack.copyWithCount(1);
        stack.decrement(1);
        SnowballEntity ball = new SnowballEntity(w, p, look);
        ball.setVelocity(p, p.getPitch(), p.getYaw(), 0, 1.1f, 1f);
        ball.addCommandTag(Ents.TAG);
        w.spawnEntity(ball);
        Grenade gr = new Grenade();
        gr.entity = ball.getUuid(); gr.owner = p.getUuid(); gr.last = ball.getPos();
        grenades.add(gr);
        Ents.playAt(w, p.getPos(), "minecraft:entity.snowball.throw", 1, 0.6f);
    }

    void tickGrenades(ServerWorld w) {
        Iterator<Grenade> it = grenades.iterator();
        while (it.hasNext()) {
            Grenade gr = it.next();
            Entity e = w.getEntity(gr.entity);
            boolean alive = e != null && !e.isRemoved();
            if (alive) gr.last = e.getPos();
            if (alive && --gr.fuse > 0) continue;
            if (alive) e.discard();
            it.remove();
            explodeGrenade(w, gr);
        }
    }

    void explodeGrenade(ServerWorld w, Grenade gr) {
        Vec3d at = gr.last;
        w.spawnParticles(ParticleTypes.FLASH, at.x, at.y + 0.3, at.z, 1, 0, 0, 0, 0);
        w.spawnParticles(ParticleTypes.CLOUD, at.x, at.y + 0.3, at.z, 30, 1, 0.5, 1, 0.05);
        Ents.playAt(w, at, "minecraft:entity.firework_rocket.large_blast", 2, 1.4f);
        ServerPlayerEntity owner = server.getPlayerManager().getPlayer(gr.owner);
        int hit = 0; boolean rescued=false;
        for (ServerPlayerEntity m : withRole(Role.MANIAC)) {
            if (m.getPos().distanceTo(at) > 5) continue;
            stun(m, 60, true);
            if(wasRecentlyHitByManiac(m.getUuid()))rescued=true;
            hit++;
        }
        if (owner != null && hit > 0) {
            notice(owner, hit == 1 ? "Маньяк оглушён гранатой!" : "Оглушено маньяков: " + hit, 1);
            PState ownerState=st(owner); for(int i=0;i<hit&&ownerState.paidStuns<2;i++){ownerState.paidStuns++;shop.reward(owner,10,"Оглушение гранатой");}
            if(rescued&&ownerState.paidRescues<2){ownerState.paidRescues++;shop.reward(owner,8,"Спасение гранатой");}
        }
    }

    void useShears(ServerPlayerEntity p, ItemStack stack) {
        ServerWorld w = world();
        Trap best = null; double bd = 2.5;
        Vec3d at = p.getPos().add(0, 0.3, 0);
        for (Trap t : traps) {
            double d;
            if(t.kind.equals("wire")) d=segDist(at,t.a,t.b);
            else if(t.kind.equals("bear")) d=at.distanceTo(t.a);
            else continue;
            if (d < bd) { bd = d; best = t; }
        }
        if (best == null) { if (!throttled(p, "shears")) notice(p, "Рядом нет ловушки", 0); return; }
        for (UUID u : best.parts) Ents.kill(w, u);
        traps.remove(best);
        Ents.playAt(w, p.getPos(), "minecraft:entity.sheep.shear", 1, 1);
        var n = Items.data(stack);
        int uses = n.getInt("uses") - 1;
        if (uses <= 0) { stack.decrement(1); notice(p, best.kind.equals("bear") ? "Капкан обезврежен. Кусачки сломались" : "Растяжка обезврежена. Кусачки сломались", 1); }
        else { n.putInt("uses", uses); Items.setData(stack, n); notice(p, best.kind.equals("bear") ? "Капкан обезврежен (осталось: " + uses + ")" : "Растяжка обезврежена (осталось: " + uses + ")", 1); }
    }

    /** Crowbar near a bear trap removes it for one point of durability. */
    private boolean pryTrap(ServerPlayerEntity p, PState s, ItemStack stack) {
        if (s.role == Role.MANIAC || !Items.data(stack).getString("key").equals("crowbar")) return false;
        Vec3d at = p.getPos().add(0, 0.3, 0);
        Trap best = null;
        double bd = 2.5;
        for (Trap t : traps)
            if (t.kind.equals("bear") && at.distanceTo(t.a) < bd) { bd = at.distanceTo(t.a); best = t; }
        if (best == null) return false;
        for (UUID u : best.parts) Ents.kill(world(), u);
        traps.remove(best);
        Ents.playAt(world(), best.a, "custom.sounds.bear_snap", 1, 1.3f);
        spendCrowbar(p, stack, 1);
        notice(p, "Капкан снят", 1);
        return true;
    }

    static double segDist(Vec3d p, Vec3d a, Vec3d b) {
        Vec3d ab = b.subtract(a);
        double len2 = ab.lengthSquared();
        double t = len2 < 1e-6 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dotProduct(ab) / len2));
        return p.distanceTo(a.add(ab.multiply(t)));
    }

    // ============================================================ HUD
    void sendHud(ServerPlayerEntity p, PState s, boolean clear) {
        if (!ServerPlayNetworking.canSend(p, Net.Hud.ID)) return;
        if (clear) {
            ServerPlayNetworking.send(p, Net.Hud.empty());
            return;
        }
        byte ph = (byte) phase.ordinal();
        int left = phase == Phase.HUNT ? huntLeft : phase == Phase.POLICE ? policeLeft : cfg.gameTimer ? timeLeft : -1;
        int hold = s.holdKey != null && s.holdNeed > 0 ? Math.min(100, s.holdTicks * 100 / s.holdNeed) : 0;
        boolean survivor = s.role == Role.PEACEFUL || s.role == Role.POLICE;
        int flags = 0;
        if (s.exhausted) flags |= 1;
        if (blackout) flags |= 2;
        if (s.inCam) {
            flags |= 4;
            Entity cam = s.camIdx < cameras.size() ? cameras.get(s.camIdx) : null;
            if (cam != null) for (ServerPlayerEntity m : withRole(Role.MANIAC)) if (m.squaredDistanceTo(cam) < 36) flags |= 8;
        }
        if (s.stun > 0) flags |= 16;
        if (s.down > 0 || s.shock > 0) flags |= 32;
        if (s.role == Role.MANIAC ? cfg.maniacStamina : survivor && cfg.stamina) flags |= 64;
        if (vents.isPlayerInVent(p.getUuid())) flags |= 128;
        ServerPlayNetworking.send(p, new Net.Hud(ph, (byte) s.role.ordinal(), p.getHealth(), p.getMaxHealth(), s.stamina, staminaMax(s),
                left, phase == Phase.HUNT ? cfg.huntSeconds * 20 : phase == Phase.POLICE ? cfg.policeHuntSeconds * 20 : 0,
                withRole(Role.PEACEFUL).size(), withRole(Role.ESCAPED).size(), withRole(Role.DEAD).size(), withRole(Role.POLICE).size(),
                chips(s), hold, s.holdKey == null ? "" : s.holdLabel, (byte) s.redTier,
                s.camIdx, s.camTime, cameras.size(), survivor ? carriedWeight(p) : 0, cfg.capacity, flags));
    }

    /** Abilities shown on the HUD, one per line: "label|key|state|ticks|total" (0 ready, 1 cooldown, 2 active; total = length of that state in ticks, 0 when unknown). */
    String chips(PState s) {
        StringBuilder b = new StringBuilder();
        if (s.role == Role.PEACEFUL) {
            chip(b, "Подсветка", "F", s.glowCd > 0 ? 1 : 0, s.glowCd, 30 * 20);
        } else if (s.role == Role.MANIAC) {
            if (cfg.blackout && !rubilnikModels.isEmpty()) chip(b, "Рубильник", "ПКМ", blackout ? 2 : blackoutCd > 0 ? 1 : 0, blackout ? 0 : blackoutCd, blackout ? 0 : 60 * 20);
            leverChip(b, "Закрыть вентиляцию", LeverController.VENTS);
            leverChip(b, "Заморозка", LeverController.COLD);
            if (coalModel != null) {
                int burn = 0;
                for (int t : fires.values()) burn = Math.max(burn, t);
                chip(b, "Костёр", "ПКМ", burn > 0 ? 2 : 0, burn, 2400);
            }
        }
        return b.toString();
    }

    void leverChip(StringBuilder b, String label, String id) {
        if (!levers.placed(id)) return;
        int active = levers.activeLeft(id), cd = levers.cooldownLeft(id);
        chip(b, label, "ПКМ", active > 0 ? 2 : cd > 0 ? 1 : 0, active > 0 ? active : cd, active > 0 ? 10 * 20 : 60 * 20);
    }

    static void chip(StringBuilder b, String label, String key, int state, int ticks, int total) {
        if (b.length() > 0) b.append('\n');
        b.append(label).append('|').append(key).append('|').append(state).append('|').append(ticks).append('|').append(total);
    }

    /** First free hotbar slot (stacks merge first); the inventory screen is blocked, so nothing is ever placed outside the nine slots. */
    boolean canGiveHotbar(ServerPlayerEntity p, ItemStack st) {
        int need = st.getCount();
        for (int i = 0; i < 9; i++) {
            ItemStack c = p.getInventory().getStack(i);
            if (c.isEmpty()) return true;
            if (ItemStack.areItemsAndComponentsEqual(c, st)) need -= c.getMaxCount() - c.getCount();
            if (need <= 0) return true;
        }
        return false;
    }

    boolean giveHotbar(ServerPlayerEntity p, ItemStack st) {
        if (!canGiveHotbar(p, st)) return false;
        for (int i = 0; i < 9 && !st.isEmpty(); i++) {
            ItemStack c = p.getInventory().getStack(i);
            if (c.isEmpty() || !ItemStack.areItemsAndComponentsEqual(c, st)) continue;
            int add = Math.min(st.getCount(), c.getMaxCount() - c.getCount());
            c.increment(add);
            st.decrement(add);
        }
        for (int i = 0; i < 9 && !st.isEmpty(); i++) {
            if (p.getInventory().getStack(i).isEmpty()) { p.getInventory().setStack(i, st.copy()); st.setCount(0); }
        }
        return true;
    }

    private final Map<ServerPlayerEntity, Net.LobbyInfo> lobbySent = new WeakHashMap<>();

    void sendLobbyInfo(ServerPlayerEntity p) {
        sendLobbyInfo(p, true);
    }

    private void sendLobbyInfo(ServerPlayerEntity p, boolean force) {
        if (!ServerPlayNetworking.canSend(p, Net.LobbyInfo.ID)) return;
        var info = new Net.LobbyInfo(cfg.location, online().size(), Lobby.capacity(cfg.maniacCount), -1);
        if (!force && info.equals(lobbySent.get(p))) return;
        lobbySent.put(p, info);
        ServerPlayNetworking.send(p, info);
    }

    public void onJoin(ServerPlayerEntity p) {
        if (players.containsKey(p.getUuid())) return;
        p.changeGameMode(GameMode.ADVENTURE);
        joinTeam(p, "hub");
        p.teleport(world(), Lobby.POS.x, Lobby.POS.y, Lobby.POS.z, Set.of(), 0, 0, true);
        sendLobbyInfo(p);
        if (running()) {
            PState s = st(p);
            s.role = Role.DEAD;
            s.name = p.getGameProfile().getName();
            notice(p, "Идёт игра — вы ждёте в лобби. Если вызовут полицию, вы присоединитесь к ней", 0);
        }
    }

    public void onLeave(ServerPlayerEntity p) {
        lobby.forget(p.getGameProfile().getName());
        vents.evict(p);
        Crawl.drop(server, p.getUuid());
        PState s = players.get(p.getUuid());
        if (s == null) return;
        if (s.inCam) endCamera(p, s, false);
        if (isActive(p)) { s.deathTick = tick; s.role = Role.DEAD; checkEnd(); }
    }

    public void offlineHack() { Hand.values(); }
}
