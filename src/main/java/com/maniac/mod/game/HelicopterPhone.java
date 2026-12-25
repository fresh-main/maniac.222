package com.maniac.mod.game;

import com.maniac.mod.location.camp.Camp;
import com.maniac.mod.location.christmas_factory.ChristmasFactory;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.Formatting;

import java.util.*;

/** The map's phone interaction entities drive the same dial sequence as the datapack. */
public final class HelicopterPhone {
    private enum Stage { IDLE, RING, TALK, ERROR, COOLDOWN }
    private final Game g;
    private Stage stage = Stage.IDLE;
    private int remaining;
    private UUID holder, caller;
    private String digits = "";
    private final Map<UUID, Vec3d> tubeOrigins = new HashMap<>();
    private final Map<UUID, Vec3d> wireOrigins = new HashMap<>();
    private final Map<BlockPos, BlockState> doorStates = new HashMap<>();
    private UUID screen;
    private String lastDisplay;

    public HelicopterPhone(Game g) { this.g = g; }

    private boolean enabled() { return g.cfg.escapeHelicopter && g.running(); }

    private Entity nearby(String tag) {
        Vec3d anchor = g.phoneSpawns.anchor();
        if (anchor == null) return null;
        Entity best = null;
        double distance = 9;
        for (Entity e : g.world().getOtherEntities(null, new Box(anchor, anchor).expand(3))) {
            if (e.hasVehicle() || !e.getCommandTags().contains(tag)) continue;
            double d = e.squaredDistanceTo(anchor);
            if (d <= distance) { best = e; distance = d; }
        }
        return best;
    }

    private void display() {
        Entity e = screen == null ? null : g.world().getEntity(screen);
        if (!(e instanceof DisplayEntity.TextDisplayEntity)) {
            e = nearby("phone_display");
            screen = e == null ? null : e.getUuid();
            lastDisplay = null;
        }
        if (e instanceof DisplayEntity.TextDisplayEntity d) {
            String value = g.phonePowerReady() ? digits + "_".repeat(Math.max(0, 6 - digits.length())) : "";
            if (!value.equals(lastDisplay)) {
                d.setText(Text.literal(value).formatted(Formatting.GREEN));
                lastDisplay = value;
            }
        }
    }

    private void moveTube(boolean hide) {
        if (!hide) {
            restorePositions(tubeOrigins);
            return;
        }
        Vec3d anchor = g.phoneSpawns.anchor();
        if (anchor == null) return;
        float yaw = g.phoneSpawns.anchorYaw();
        double a = Math.toRadians(yaw);
        Vec3d shift = new Vec3d(-Math.sin(a) * 0.1, 0, Math.cos(a) * 0.1);
        for (Entity e : g.world().getOtherEntities(null, new Box(anchor, anchor).expand(3))) {
            if (!e.hasVehicle() && e.getCommandTags().contains("phone_tube") && e.squaredDistanceTo(anchor) <= 9) {
                tubeOrigins.putIfAbsent(e.getUuid(), e.getPos());
                Vec3d at = tubeOrigins.get(e.getUuid()).add(shift);
                e.refreshPositionAndAngles(at.x, at.y, at.z, e.getYaw(), e.getPitch());
            }
        }
    }

    private void restorePositions(Map<UUID, Vec3d> positions) {
        for (var entry : positions.entrySet()) {
            Entity e = g.world().getEntity(entry.getKey());
            if (e != null) {
                Vec3d at = entry.getValue();
                e.refreshPositionAndAngles(at.x, at.y, at.z, e.getYaw(), e.getPitch());
            }
        }
        positions.clear();
    }

    private void returnTube() {
        if (holder != null && g.world().getPlayerByUuid(holder) instanceof ServerPlayerEntity p) {
            for (int i = 0; i < p.getInventory().size(); i++)
                if (Items.mid(p.getInventory().getStack(i)).equals("phone_tube"))
                    p.getInventory().setStack(i, ItemStack.EMPTY);
        }
        holder = caller = null;
        stage = Stage.IDLE;
        remaining = 0;
        digits = "";
        moveTube(false);
        display();
    }

    private void repairWire(ServerPlayerEntity p) {
        if (!Items.mid(g.held(p)).equals("tape")) {
            g.notice(p, "Для починки провода нужна изолента", 3);
            return;
        }
        Entity wire = nearby("phone_wire_fix");
        Vec3d anchor = g.phoneSpawns.anchor();
        if (wire == null || anchor == null) { g.notice(p, "Дисплей провода не найден", 3); return; }
        wireOrigins.putIfAbsent(wire.getUuid(), wire.getPos());
        float yaw = g.phoneSpawns.anchorYaw();
        double a = Math.toRadians(yaw);
        Vec3d at = anchor.add(0.405 * Math.cos(a) - 0.47 * Math.sin(a), 0,
                0.405 * Math.sin(a) + 0.47 * Math.cos(a));
        wire.refreshPositionAndAngles(at.x, at.y, at.z, wire.getYaw(), wire.getPitch());
        g.consumeHeld(p);
        g.shop.reward(p, g.repairReward, "Починка");
        Ents.playAt(g.world(), anchor, "minecraft:block.amethyst_cluster.place", 1, 1);
        g.notice(p, "Провод телефона починен", 1);
    }

    public ActionResult use(ServerPlayerEntity p, Entity target) {
        Set<String> tags = target.getCommandTags();
        if (!tags.contains("phone_interaction")) return null;
        if (!enabled() || g.phoneSpawns.moving()) return ActionResult.FAIL;
        Game.PState s = g.st(p);
        if (s.role != Game.Role.PEACEFUL || s.stun > 0) return ActionResult.FAIL;
        Vec3d anchor = g.phoneSpawns.anchor();
        if (anchor == null || target.squaredDistanceTo(anchor) > 9) return ActionResult.FAIL;
        if (tags.contains("phone_wire_interaction")) {
            if (wireOrigins.isEmpty()) repairWire(p);
            return ActionResult.SUCCESS;
        }
        if (tags.contains("phone_tube_interaction")) {
            if (p.getUuid().equals(holder) && hasTube(p)) returnTube();
            else if (holder == null && g.phase == Game.Phase.RUNNING) {
                if (!p.getInventory().insertStack(Items.phoneTube())) {
                    g.notice(p, "Освободите место для трубки", 3); return ActionResult.SUCCESS;
                }
                holder = p.getUuid();
                moveTube(true);
                display();
                g.notice(p, "Трубка телефона взята", 1);
            } else g.notice(p, "Трубка уже снята", 0);
            return ActionResult.SUCCESS;
        }
        if (stage != Stage.IDLE) return ActionResult.SUCCESS;
        if (holder == null) {
            g.notice(p, "Сначала возьмите трубку телефона", 3); return ActionResult.SUCCESS;
        }
        if (!g.phonePowerReady()) {
            g.notice(p, "Телефон не работает. Почините электрощиток", 3); return ActionResult.SUCCESS;
        }
        if (wireOrigins.isEmpty()) {
            g.notice(p, "Нет связи. Почините провод изолентой", 3); return ActionResult.SUCCESS;
        }
        Ents.playAt(g.world(), target.getPos(), "minecraft:block.stone_button.click_off", 0.3f, 2);
        if (tags.contains("phone_num")) {
            if (digits.length() >= 6) digits = "";
            try {
                if (target.getPassengerList().isEmpty()) return ActionResult.FAIL;
                NbtCompound n = target.getPassengerList().getFirst().writeNbt(new NbtCompound()).getCompound("data");
                if (!n.contains("num")) return ActionResult.FAIL;
                int digit = n.getInt("num");
                if (digit < 0 || digit > 9) return ActionResult.FAIL;
                digits += digit;
                display();
            } catch (RuntimeException ignored) { return ActionResult.FAIL; }
        } else if (tags.contains("phone_Enter")) {
            if (digits.isEmpty()) display();
            else { stage = Stage.RING; remaining = 60; caller = holder; }
        }
        return ActionResult.SUCCESS;
    }

    public void tick() {
        if (!enabled() || g.phoneSpawns.moving()) return;
        if (g.currentTick() % 20 == 0) {
            display();
            // A dropped handset returns to the station. Clear leftovers after reconnects as well.
            List<Entity> dropped = new ArrayList<>();
            Vec3d at = g.phoneSpawns.anchor();
            if (at != null) for (Entity e : g.world().getOtherEntities(null, new Box(at, at).expand(8)))
                if (e instanceof ItemEntity item && Items.mid(item.getStack()).equals("phone_tube")) dropped.add(item);
            dropped.forEach(Entity::discard);
            for (ServerPlayerEntity other : g.online()) {
                if (other.getUuid().equals(holder)) continue;
                for (int i = 0; i < other.getInventory().size(); i++)
                    if (Items.mid(other.getInventory().getStack(i)).equals("phone_tube")) other.getInventory().setStack(i, ItemStack.EMPTY);
            }
        }
        if (holder == null) return;
        ServerPlayerEntity p = g.world().getPlayerByUuid(holder) instanceof ServerPlayerEntity sp ? sp : null;
        Vec3d anchor = g.phoneSpawns.anchor();
        if (p == null || anchor == null || p.squaredDistanceTo(anchor) > 4
                || g.role(p) != Game.Role.PEACEFUL || !hasTube(p)) { returnTube(); return; }
        if (stage == Stage.IDLE || !p.getUuid().equals(caller) || !Items.mid(g.held(p)).equals("phone_tube")) return;
        if (stage == Stage.RING) {
            p.sendMessage(Text.literal("Вызов...").formatted(Formatting.YELLOW), true);
            if (remaining == 50 || remaining == 30 || remaining == 10)
                Ents.play(p, "minecraft:block.note_block.pling", 1, 0.2f);
        } else if (stage == Stage.TALK) {
            String line = remaining >= 329 ? "Ало, капитан полиции Незич слушает"
                    : remaining >= 303 ? "Что у вас случилось?"
                    : remaining >= 235 ? "Пожалуйста помогите! Я заперт на заброшенном заводе"
                    : remaining >= 214 ? "И здесь маньяк..."
                    : remaining >= 181 ? "Он хочет-т... хочет меня убить"
                    : remaining >= 133 ? "Так, опишите место где вы находитесь?"
                    : remaining >= 85 ? "Это заброшенный завод на горе Сина"
                    : remaining >= 37 ? "Хорошо, скоро туда прибудет вертолёт"
                    : "Продержитесь до его прибытия";
            boolean own = remaining <= 302 && remaining >= 181 || remaining <= 132 && remaining >= 85;
            p.sendMessage(Text.literal(own ? "[" + p.getName().getString() + "] " : "[Полиция] ")
                    .formatted(own ? Formatting.GREEN : Formatting.BLUE)
                    .append(Text.literal(line).formatted(Formatting.YELLOW)), true);
        } else if (stage == Stage.ERROR) {
            p.sendMessage(Text.literal("Номер набран не верно...").formatted(Formatting.YELLOW), true);
        }
        if ((stage == Stage.ERROR || stage == Stage.COOLDOWN) && remaining % 10 == 0)
            Ents.play(p, "minecraft:block.note_block.pling", 1, 0.2f);
        if (--remaining > 0) return;
        switch (stage) {
            case RING -> {
                if (digits.equals("911")) { stage = Stage.TALK; remaining = 381; }
                else { stage = Stage.ERROR; remaining = 60; }
            }
            case TALK -> {
                p.sendMessage(Text.empty(), true);
                g.callHelicopterPolice();
                stage = Stage.COOLDOWN; remaining = 60;
            }
            case ERROR, COOLDOWN -> { stage = Stage.IDLE; digits = ""; caller = null; display(); }
            default -> {}
        }
    }

    private boolean hasTube(ServerPlayerEntity p) {
        for (int i = 0; i < p.getInventory().size(); i++)
            if (Items.mid(p.getInventory().getStack(i)).equals("phone_tube")) return true;
        return false;
    }

    private BlockPos door() {
        return "christmas_factory".equals(g.cfg.location)
                ? ChristmasFactory.HELICOPTER_ROOF_DOOR : Camp.HELICOPTER_ROOF_DOOR;
    }

    public void prepareDoor() {
        if (!g.cfg.escapeHelicopter) return;
        BlockPos pos = door();
        if (pos == null) return;
        ServerWorld w = g.world();
        BlockState state = w.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock d)) return;
        if (state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER) { pos = pos.down(); state = w.getBlockState(pos); }
        doorStates.putIfAbsent(pos.toImmutable(), state);
        doorStates.putIfAbsent(pos.up(), w.getBlockState(pos.up()));
        d.setOpen(null, w, state, pos, false);
    }

    public boolean blocksDoor(BlockPos pos) {
        BlockPos door = door();
        return enabled() && g.phase != Game.Phase.POLICE && door != null && (pos.equals(door) || pos.equals(door.up()));
    }

    public void openDoor() {
        BlockPos pos = door();
        if (pos == null) return;
        BlockState state = g.world().getBlockState(pos);
        if (state.getBlock() instanceof DoorBlock d) d.setOpen(null, g.world(), state, pos, true);
    }

    public boolean inEscapeZone(Box box) {
        if (!enabled() || g.phase != Game.Phase.POLICE) return false;
        Box zone = "christmas_factory".equals(g.cfg.location)
                ? ChristmasFactory.HELICOPTER_ESCAPE_ZONE : Camp.HELICOPTER_ESCAPE_ZONE;
        return zone != null && box.intersects(zone);
    }

    public double[] policeSpawn() {
        return "christmas_factory".equals(g.cfg.location)
                ? ChristmasFactory.HELICOPTER_POLICE_SPAWN : Camp.HELICOPTER_POLICE_SPAWN;
    }

    public void reset() {
        if (g.server == null) return;
        if (holder != null) returnTube();
        restorePositions(wireOrigins);
        restorePositions(tubeOrigins);
        doorStates.forEach((pos, state) -> g.world().setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE));
        doorStates.clear();
        screen = null;
        stage = Stage.IDLE; remaining = 0; digits = ""; caller = holder = null;
    }
}
