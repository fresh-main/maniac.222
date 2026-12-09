package com.maniac.mod.location.camp;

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
    int truckFuel, truckState, truckTick; UUID truckDisplay; boolean truckGateOpen;
    boolean boatMotor; int boatFuel; boolean boatGone;
    int radioBatteries; boolean radioTaken, radioUsed; UUID radioDisplay;
    int genA, genB; boolean panelFixed, kppOpen;
    int motorStage; UUID motorDisplay;

    public CampEscapes(Game g) {
        this.g = g;
    }

    public void reset(ServerWorld w) {
        truckFuel = truckState = truckTick = 0; truckDisplay = null; truckGateOpen = false;
        boatMotor = false; boatFuel = 0; boatGone = false;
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
            var truck = Ents.item(w, Camp.TRUCK, g.model("truck"), 4f, 90, new Vector3f(2, 2, 0));
            if (truck != null) { truck.setTeleportDuration(2); truckDisplay = truck.getUuid(); }
            g.obj(w, Camp.TRUCK_FUEL, 0.625f, 0.625f, "truck_fuel");
            g.obj(w, Camp.TRUCK_IGNITION, 0.625f, 0.625f, "truck_ignition");
        }
        if (g.cfg.escapeBoat) {
            Ents.item(w, Camp.BOAT, g.model("boat_custom"), 1.8f, 180, new Vector3f(0, 0.5f, -0.5f));
            g.obj(w, Camp.BOAT.add(0, 0, 1.5625), 0.8f, 0.8f, "boat_motor");
            var table = Ents.item(w, Camp.MOTOR_TABLE.add(-0.5, 0.5, 0), g.model("motor_table"), 2f, 180, null);
            g.obj(w, Camp.MOTOR_TABLE.add(-0.5, 0, 0), 1.2f, 1.2f, "motor_table");
            var part = Ents.item(w, Camp.MOTOR_TABLE.add(-0.5, 1.45, 0), ItemStack.EMPTY, 0.7f, 0, null);
            if (part != null) motorDisplay = part.getUuid();
        }
        if (g.cfg.escapeRadio) {
            var radio = Ents.item(w, Camp.RADIO, g.model("radio"), 1f, 180, null);
            if (radio != null) radioDisplay = radio.getUuid();
            g.obj(w, Camp.RADIO.add(0, -0.4, 0), 0.8f, 0.8f, "radio");
        }
        if (g.cfg.escapeCheckpoint) g.obj(w, Camp.PANEL.add(0, -0.5, 0), 0.8f, 1f, "panel");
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
                g.consumeHeld(p); truckFuel++;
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
                    g.notice(p, "Монтировка вставлена. Нажмите ещё раз, чтобы завести!", 1);
                } else {
                    truckState = 2; truckTick = 0;
                    Ents.playAt(w, Camp.TRUCK, "custom.sounds.truck_engine", 2f, 1f);
                    g.noticeAll("Грузовик заводится! Ворота откроются через 7 секунд", 4);
                }
            }
            case "boat_motor" -> {
                if (!survivor || boatGone) return ActionResult.FAIL;
                if (!boatMotor) {
                    if (!mid.equals("motor_full")) { g.notice(p, "Лодке нужен мотор — соберите его в мастерской", 3); break; }
                    g.consumeHeld(p); boatMotor = true;
                    Ents.item(w, Camp.BOAT.add(0, 0.6, 1.4), g.model("motor_full"), 0.9f, 180, null);
                    g.notice(p, "Мотор установлен", 1);
                    break;
                }
                if (boatFuel < 3) {
                    if (!mid.equals("fuel")) { g.notice(p, "Мотору нужно топливо (" + boatFuel + "/3)", 3); break; }
                    g.consumeHeld(p); boatFuel++;
                    g.notice(p, "Лодка заправлена: " + boatFuel + "/3", 1);
                    break;
                }
                boatGone = true;
                Ents.playAt(w, Camp.BOAT, "custom.sounds.truck_engine", 1.5f, 1.4f);
                for (ServerPlayerEntity q : g.withRole(Role.PEACEFUL)) if (q.squaredDistanceTo(Camp.BOAT) < 5 * 5) g.escape(q, "на лодке");
                g.noticeAll("Лодка отчалила!", 4);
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
                if (!g.cfg.escapeCheckpoint || panelFixed) { g.notice(p, "Щит в порядке", 0); break; }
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
            g.consumeHeld(p);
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

    public void appendObjectives(StringBuilder b) {
        if (g.cfg.escapeTruck) b.append(truckState >= 2 ? "✔" : "•").append(" Грузовик|топливо ").append(truckFuel).append("/3 · ")
                .append(truckState >= 1 ? "монтировка ✔" : "монтировка").append('\n');
        if (g.cfg.escapeBoat) b.append(boatGone ? "✔" : "•").append(" Лодка|мотор ").append(boatMotor ? "✔" : motorStage + "/4")
                .append(" · топливо ").append(boatFuel).append("/3").append('\n');
        if (g.cfg.escapeRadio) b.append(radioUsed ? "✔" : "•").append(" Рация|батарейки ").append(radioBatteries).append("/3")
                .append(radioTaken ? " · взята" : "").append('\n');
        if (g.cfg.escapeCheckpoint) b.append(kppOpen ? "✔" : "•").append(" КПП|ген. ").append(genA).append("/3 · ").append(genB)
                .append("/3 · щит ").append(panelFixed ? "✔" : "✘").append('\n');
    }

    public void appendManiacObjectives(StringBuilder b) {
        if (truckFuel > 0 || truckState > 0) b.append("! Грузовик|топливо ").append(truckFuel).append("/3\n");
        if (boatMotor || motorStage > 0) b.append("! Лодка|мотор ").append(boatMotor ? "установлен" : motorStage + "/4").append('\n');
        if (radioBatteries > 0) b.append("! Рация|").append(radioBatteries).append("/3").append('\n');
        if (genA + genB > 0 || panelFixed) b.append("! КПП|ген. ").append(genA).append("/3 · ").append(genB).append("/3\n");
    }
}
