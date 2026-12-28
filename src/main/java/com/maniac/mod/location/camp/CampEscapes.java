package com.maniac.mod.location.camp;

import org.joml.Quaternionf;
import net.minecraft.item.ModelTransformationMode;
import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game.Obj;
import com.maniac.mod.game.Game.PState;
import com.maniac.mod.game.Game.Role;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import java.util.*;
import net.minecraft.block.Blocks;
import net.minecraft.block.LeveledCauldronBlock;
import net.minecraft.entity.decoration.DisplayEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

/** Escape methods of the camp: truck, boat, radio (police call) and checkpoint. */
public final class CampEscapes {
    final Game g;
    int truckFuel, truckState, truckTick; UUID truckDisplay, truckCrowbar; boolean truckGateOpen;
    boolean boatMotor; int boatFuel; boolean boatGone;
    UUID boatDisplay, boatMotorDisplay, boatHitbox;
    int radioBatteries; boolean radioTaken, radioUsed; UUID radioDisplay;
    int genA, genB; boolean panelFixed, kppOpen;
    int motorStage; UUID motorDisplay;

    private static final Vec3d[] BOAT_SEATS = {
            new Vec3d(-0.75, 0, -0.75), new Vec3d(0.75, 0, -0.75),
            new Vec3d(-0.75, 0, 0.75), new Vec3d(0.75, 0, 0.75)
    };
    final UUID[] seatHits = new UUID[4], seatVehicles = new UUID[4], seatRiders = new UUID[4];

    private void spawnBoatSeats(ServerWorld w) {
        for (int i = 0; i < BOAT_SEATS.length; i++) {
            if (seatHits[i] != null) continue;
            var hit = Ents.interaction(w, Camp.BOAT.add(BOAT_SEATS[i]), 0.75f, 0.75f);
            if (hit == null) continue;
            seatHits[i] = hit.getUuid();
            g.objs.put(seatHits[i], new Obj("boat_seat_" + i, ItemStack.EMPTY, null, null));
        }
    }

    private void clearSeat(ServerWorld w, int i) {
        if (seatRiders[i] != null && w.getPlayerByUuid(seatRiders[i]) instanceof ServerPlayerEntity rider
                && rider.getVehicle() != null && rider.getVehicle().getUuid().equals(seatVehicles[i])) rider.stopRiding();
        seatVehicles[i] = seatRiders[i] = null;
    }

    private void tickBoatSeats(ServerWorld w) {
        for (int i = 0; i < seatRiders.length; i++) {
            if (seatRiders[i] == null) continue;
            var rider = w.getPlayerByUuid(seatRiders[i]);
            if (rider == null || rider.getVehicle() == null || !rider.getVehicle().getUuid().equals(seatVehicles[i])
                    || (g.role(rider) != Role.PEACEFUL && g.role(rider) != Role.POLICE)) clearSeat(w, i);
        }
    }

    private void boardBoat(ServerWorld w, ServerPlayerEntity p, int i) {
        if (boatGone || i < 0 || i >= 4) return;
        if (!boatMotor || boatFuel < 3) { g.notice(p, "Сначала установите мотор и заправьте лодку", 3); return; }
        tickBoatSeats(w);
        for (int n = 0; n < 4; n++) {
            if (p.getUuid().equals(seatRiders[n])) {
                g.notice(p, "Вы уже сидите в лодке. Нажмите Shift, чтобы выйти", 0);
                return;
            }
        }
        if (seatRiders[i] != null) { g.notice(p, "Место занято", 0); return; }
        var seat = seatHits[i] == null ? null : w.getEntity(seatHits[i]);
        if (seat == null || !p.startRiding(seat, true)) return;
        seatVehicles[i] = seat.getUuid();
        seatRiders[i] = p.getUuid();
        int count = 0;
        for (UUID rider : seatRiders) if (rider != null) count++;
        g.notice(p, "Вы заняли место. Для отплытия нажмите на мотор (" + count + "/4)", 1);
    }

    private void departBoat(ServerWorld w, ServerPlayerEntity p) {
        tickBoatSeats(w);
        List<ServerPlayerEntity> passengers = new ArrayList<>();
        for (UUID id : seatRiders) {
            if (id == null) continue;
            var rider = w.getPlayerByUuid(id);
            if (rider instanceof ServerPlayerEntity serverPlayer) passengers.add(serverPlayer);
        }
        if (passengers.isEmpty()) { g.notice(p, "В лодке должен сидеть хотя бы один игрок", 3); return; }
        boatGone = true;
        for (int n = 0; n < 4; n++) {
            clearSeat(w, n);
            Ents.kill(w, seatHits[n]);
            if (seatHits[n] != null) g.objs.remove(seatHits[n]);
            seatHits[n] = null;
        }
        Ents.kill(w, boatDisplay);
        Ents.kill(w, boatMotorDisplay);
        Ents.kill(w, boatHitbox);
        if (boatHitbox != null) g.objs.remove(boatHitbox);
        boatDisplay = boatMotorDisplay = boatHitbox = null;
        Ents.playAt(w, Camp.BOAT, "custom.sounds.truck_engine", 1.5f, 1.4f);
        g.noticeAll("Лодка отчалила!", 4);
        for (ServerPlayerEntity rider : passengers) g.escape(rider, "на лодке");
    }

    public CampEscapes(Game g) {
        this.g = g;
    }

    public void reset(ServerWorld w) {
        truckFuel = truckState = truckTick = 0; truckDisplay = truckCrowbar = null; truckGateOpen = false;
        boatMotor = false; boatFuel = 0; boatGone = false;
        boatDisplay = boatMotorDisplay = boatHitbox = null;
        java.util.Arrays.fill(seatHits, null);
        java.util.Arrays.fill(seatVehicles, null);
        java.util.Arrays.fill(seatRiders, null);
        radioBatteries = 0; radioTaken = radioUsed = false;
        genA = genB = 0; panelFixed = kppOpen = false;
        motorStage = 0;
        if (w.getBlockState(Camp.GEN_A).isOf(Blocks.WATER_CAULDRON)) w.setBlockState(Camp.GEN_A, Blocks.CAULDRON.getDefaultState());
        if (w.getBlockState(Camp.GEN_B).isOf(Blocks.WATER_CAULDRON)) w.setBlockState(Camp.GEN_B, Blocks.CAULDRON.getDefaultState());
        w.setBlockState(Camp.KPP_GATE, Blocks.AIR.getDefaultState());
        for (BlockPos p : BlockPos.iterate(Camp.TRUCK_BARS_MIN, Camp.TRUCK_BARS_MAX))
            if (w.getBlockState(p).isAir()) w.setBlockState(p, Blocks.IRON_BARS.getDefaultState());
    }

    public void spawn(ServerWorld w) {
        if (g.cfg.escapeTruck) {
            var truck = Ents.display(w, Camp.TRUCK, g.model("truck"), ModelTransformationMode.GROUND, 0, new Vector3f(2, 2, 0),
                    new Quaternionf(0, 0.7071068f, 0, 0.7071068f), new Vector3f(4));
            if (truck != null) { truck.setTeleportDuration(2); truckDisplay = truck.getUuid(); }
            g.obj(w, Camp.TRUCK_FUEL, 0.625f, 0.625f, "truck_fuel");
            g.obj(w, Camp.TRUCK_IGNITION, 0.625f, 0.625f, "truck_ignition");
        }
        if (g.cfg.escapeBoat) {
            var boat = Ents.display(w, Camp.BOAT, g.model("boat_custom"), ModelTransformationMode.GROUND, 0, new Vector3f(0, 0.5f, -0.5f),
                    new Quaternionf(0, 1, 0, 0), new Vector3f(1.8f));
            if (boat != null) boatDisplay = boat.getUuid();
            var hit = Ents.interaction(w, Camp.BOAT.add(0, 0, 1.5625), 0.8f, 0.8f);
            if (hit != null) {
                boatHitbox = hit.getUuid();
                g.objs.put(boatHitbox, new Obj("boat_motor", ItemStack.EMPTY, null, null));
            }
            spawnBoatSeats(w);
            Vec3d table = Camp.MOTOR_TABLE.add(-0.5, 0.5, 0);
            Ents.display(w, table, g.model("motor_table"), ModelTransformationMode.GROUND, 0, null, new Quaternionf(0, 1, 0, 0), new Vector3f(2));
            g.obj(w, table, 2f, 1.6f, "motor_table");
            var part = Ents.display(w, table.add(0, 0.5625, 0), ItemStack.EMPTY, ModelTransformationMode.GROUND, 0, null,
                    new Quaternionf(0, 0, -0.67559016f, 0.7372774f), new Vector3f(1.0000001f, 1.0000001f, 1f));
            if (part != null) motorDisplay = part.getUuid();
        }
        if (g.cfg.escapeRadio || g.cfg.escapeHelicopter) {
            var radio = Ents.display(w, Camp.RADIO, g.model("radio"), ModelTransformationMode.GROUND, 0, null, new Quaternionf(0, 1, 0, 0), new Vector3f(1));
            if (radio != null) radioDisplay = radio.getUuid();
            g.obj(w, Camp.RADIO, 0.8f, 1f, "radio");
        }
        if (g.cfg.escapeCheckpoint || g.cfg.escapeHelicopter) g.obj(w, Camp.PANEL.add(0, -0.5, 0), 0.8f, 1f, "panel");
    }

    public ActionResult onUseEntity(ServerPlayerEntity p, PState s, Obj o) {
        ServerWorld w = g.world();
        ItemStack h = g.held(p);
        String mid = Items.mid(h);
        boolean survivor = s.role == Role.PEACEFUL || s.role == Role.POLICE;
        switch (o.kind()) {
            case "truck_fuel" -> {
                if (!survivor) return ActionResult.FAIL;
                if (truckFuel >= 3) { g.notice(p, "Бак полон", 0); break; }
                if (!mid.equals("fuel")) { g.notice(p, "Нужна канистра топлива (" + truckFuel + "/3)", 3); break; }
                if (!g.pourFuel(p, "truck", "Заправка грузовика")) break;
                truckFuel++;
                Ents.playAt(w, Camp.TRUCK_FUEL, "minecraft:item.bucket.empty", 1, 0.8f);
                g.notice(p, "Грузовик заправлен: " + truckFuel + "/3", 1);
            }
            case "truck_ignition" -> {
                if (!survivor) return ActionResult.FAIL;
                if (truckState >= 2) break;
                if (truckFuel < 3) { g.notice(p, "Сначала заправьте грузовик (" + truckFuel + "/3)", 3); break; }
                if (truckState == 0) {
                    if (!(mid.equals("key") && Items.data(h).getString("key").equals("crowbar"))) {
                        g.notice(p, "Замок зажигания сломан — вставьте монтировку", 3); break;
                    }
                    g.consumeHeld(p); truckState = 1;
                    var inserted = Ents.display(w, new Vec3d(-35.5, 8.625, -38.5), g.model("kluch_16"), ModelTransformationMode.FIXED, 0, null,
                            new Quaternionf(0.7071068f, 0, 0, 0.7071068f), new Vector3f(1));
                    if (inserted != null) truckCrowbar = inserted.getUuid();
                    g.notice(p, "Монтировка вставлена. Нажмите ещё раз, чтобы завести!", 1);
                } else {
                    truckState = 2; truckTick = 0;
                    Ents.kill(w, truckCrowbar);
                    truckCrowbar = null;
                    Ents.playAt(w, Camp.TRUCK, "custom.sounds.truck_engine", 2f, 1f);
                    g.noticeAll("Грузовик заводится! Ворота откроются через 7 секунд", 4);
                }
            }
            case "boat_motor" -> {
                if (s.role != Role.PEACEFUL || boatGone) return ActionResult.FAIL;
                if (!boatMotor) {
                    if (!mid.equals("motor_full")) { g.notice(p, "Лодке нужен мотор — соберите его в мастерской", 3); break; }
                    g.consumeHeld(p); boatMotor = true;
                    var motor = Ents.display(w, Camp.BOAT.add(0, 0, 1.5625), g.model("motor_full"), ModelTransformationMode.FIXED, 0, null, new Quaternionf(), new Vector3f(2));
                    if (motor != null) boatMotorDisplay = motor.getUuid();
                    g.notice(p, "Мотор установлен", 1);
                    break;
                }
                if (boatFuel < 3) {
                    if (!mid.equals("fuel")) { g.notice(p, "Мотору нужно топливо (" + boatFuel + "/3)", 3); break; }
                    if (!g.pourFuel(p, "boat", "Заправка лодки")) break;
                    boatFuel++;
                    g.notice(p, "Лодка заправлена: " + boatFuel + "/3", 1);
                    break;
                }
                if (s.role == Role.PEACEFUL && !g.stillPouring(p, "boat")) departBoat(w, p);
            }
            case "boat_seat_0", "boat_seat_1", "boat_seat_2", "boat_seat_3" -> {
                if (s.role != Role.PEACEFUL) return ActionResult.FAIL;
                boardBoat(w, p, Integer.parseInt(o.kind().substring("boat_seat_".length())));
            }
            case "motor_table" -> {
                if (!survivor) return ActionResult.FAIL;
                String need = switch (motorStage) { case 0 -> "motor_body"; case 1 -> "motor_part_1"; case 2 -> "motor_part_2"; case 3 -> "motor_part_3"; default -> ""; };
                if (motorStage == 4) {
                    p.getInventory().offerOrDrop(Items.motorFull()); motorStage = 5; updateMotorDisplay(w);
                    g.notice(p, "Вы забрали собранный мотор", 1); break;
                }
                if (motorStage >= 5) { g.notice(p, "Мотор уже собран", 0); break; }
                if (!mid.equals(need)) {
                    String[] names = {"корпус мотора", "деталь I", "деталь II", "деталь III"};
                    g.notice(p, "Верстак: нужен " + names[motorStage] + " (" + motorStage + "/4)", 3); break;
                }
                g.consumeHeld(p); motorStage++; updateMotorDisplay(w);
                Ents.playAt(w, Camp.MOTOR_TABLE, "minecraft:block.anvil.use", 0.6f, 1.4f);
                g.notice(p, motorStage == 4 ? "Мотор собран! Заберите его пустой рукой" : "Сборка мотора: " + motorStage + "/4", 1);
            }
            case "radio" -> {
                if (!survivor) return ActionResult.FAIL;
                if (radioTaken) { g.notice(p, "Рацию уже забрали", 0); break; }
                if (radioBatteries < 3) {
                    if (!mid.equals("battery")) { g.notice(p, "Рации нужны батарейки (" + radioBatteries + "/3)", 3); break; }
                    g.consumeHeld(p); radioBatteries++;
                    Ents.playAt(w, Camp.RADIO, "minecraft:block.note_block.bit", 1, 1.5f);
                    g.notice(p, "Батарейки: " + radioBatteries + "/3", 1);
                    break;
                }
                radioTaken = true;
                Ents.kill(w, radioDisplay);
                p.getInventory().offerOrDrop(Items.radio());
                g.notice(p, "Рация заряжена. Удерживайте ПКМ, чтобы вызвать полицию", 1);
            }
            case "panel" -> {
                if (!survivor) return ActionResult.FAIL;
                if ((!g.cfg.escapeCheckpoint && !g.cfg.escapeHelicopter) || panelFixed) { g.notice(p, "Щит в порядке", 0); break; }
                if (!mid.equals("screwdriver")) { g.notice(p, "Электрощит сломан — нужна отвёртка", 3); break; }
                g.hold(p, s, "panel", 60, "Ремонт электрощита");
            }
            default -> { return null; }
        }
        return ActionResult.SUCCESS;
    }

    public ActionResult onUseBlock(ServerPlayerEntity p, BlockPos pos, PState s) {
        ServerWorld w = g.world();
        ItemStack h = g.held(p);
        // generators
        if (pos.equals(Camp.GEN_A) || pos.equals(Camp.GEN_B)) {
            if (!g.cfg.escapeCheckpoint || s.role == Role.MANIAC) return ActionResult.FAIL;
            boolean a = pos.equals(Camp.GEN_A);
            int lvl = a ? genA : genB;
            if (lvl >= 3) { g.notice(p, "Генератор заправлен", 0); return ActionResult.FAIL; }
            if (!Items.mid(h).equals("fuel")) { g.notice(p, "Генератору нужно топливо (" + lvl + "/3)", 3); return ActionResult.FAIL; }
            if (!g.pourFuel(p, a ? "genA" : "genB", "Заправка генератора")) return ActionResult.SUCCESS;
            lvl++;
            if (a) genA = lvl; else genB = lvl;
            w.setBlockState(pos, Blocks.WATER_CAULDRON.getDefaultState().with(LeveledCauldronBlock.LEVEL, lvl));
            Ents.playAt(w, Vec3d.ofCenter(pos), lvl == 3 ? "custom.sounds.generator" : "minecraft:item.bucket.empty", 1, 1);
            g.notice(p, "Генератор " + (a ? "А" : "Б") + ": " + lvl + "/3", 1);
            checkKpp();
            return ActionResult.SUCCESS;
        }
        return null;
    }

    void updateMotorDisplay(ServerWorld w) {
        if (w.getEntity(motorDisplay) instanceof DisplayEntity.ItemDisplayEntity d) {
            String m = switch (motorStage) { case 1 -> "motor_body"; case 2 -> "motor_1"; case 3 -> "motor_2"; case 4 -> "motor_full"; default -> null; };
            d.setItemStack(m == null ? ItemStack.EMPTY : g.model(m));
        }
    }

    public void onHoldComplete(ServerPlayerEntity p, String key) {
        ServerWorld w = g.world();
        switch (key) {
            case "panel" -> {
                if (!Items.mid(g.held(p)).equals("screwdriver")) return;
                g.consumeHeld(p); panelFixed = true;
                g.panelVisual.repair(w);
                g.shop.reward(p,g.repairReward,"Починка");
                Ents.playAt(w, Camp.PANEL, "custom.sounds.power_up", 1, 1);
                g.notice(p, "Электрощит починен", 1);
                checkKpp();
            }
            default -> {}
        }
    }

    void checkKpp() {
        if (kppOpen || genA < 3 || genB < 3 || !panelFixed) return;
        kppOpen = true;
        g.world().setBlockState(Camp.KPP_GATE, Blocks.REDSTONE_BLOCK.getDefaultState());
        Ents.playAt(g.world(), Vec3d.ofCenter(Camp.KPP_GATE), "custom.sounds.alarm", 2, 1);
        g.noticeAll("Ворота КПП открыты!", 4);
    }

    public void tick(ServerWorld w) {
        tickBoatSeats(w);
        if (truckState != 2) return;
        truckTick++;
        if (truckTick > 40 && truckTick <= 440 && w.getEntity(truckDisplay) instanceof DisplayEntity d) {
            d.requestTeleport(d.getX() - 0.0925, d.getY(), d.getZ());
            // carry players standing in the truck bed
            for (ServerPlayerEntity p : g.withRole(Role.PEACEFUL))
                if (p.getBoundingBox().intersects(new Box(d.getX() - 4, d.getY(), d.getZ() - 2, d.getX() + 4, d.getY() + 4, d.getZ() + 2)) && p.isOnGround()) {
                    p.requestTeleport(p.getX() - 0.0925, p.getY(), p.getZ());
                }
        }
        if (truckTick == 140) {
            for (BlockPos p : BlockPos.iterate(Camp.TRUCK_BARS_MIN, Camp.TRUCK_BARS_MAX)) w.setBlockState(p, Blocks.AIR.getDefaultState());
            truckGateOpen = true;
            g.noticeAll("Ворота выбиты! Бегите к выезду", 4);
        }
    }

    public String escapeAt(Box box, boolean policeArrived) {
        if (truckGateOpen && box.intersects(Camp.ESCAPE_TRUCK)) return "на грузовике";
        if (kppOpen && box.intersects(Camp.ESCAPE_KPP)) return "через КПП";
        if (policeArrived && box.intersects(Camp.ESCAPE_ROOF)) return "с полицией";
        return null;
    }

    public boolean policeCalled() {
        return radioUsed;
    }

    public void markPoliceCalled() {
        radioUsed = true;
    }
}
