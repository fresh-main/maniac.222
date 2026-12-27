package com.maniac.mod.location.christmas_factory;

import java.util.Collections;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import com.maniac.mod.location.Location;
import com.maniac.mod.location.camp.Camp;
import com.maniac.mod.location.camp.CampEscapes;
import com.maniac.mod.location.camp.CampItems;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChristmasFactoryLocation implements Location {
    final Game g;
    final ChristmasFactoryItems items;
    final ChristmasFactoryEscapes escapes;
    final List<ChristmasFactory.Lock> locks = new ArrayList<>();
    final Map<BlockPos, Integer> maniacDoors = new HashMap<>();
    final FactoryElevator elevator;
    final FactoryBlower blower;
    final FactoryLiftModel liftModel;
    private boolean policeCalled;
    private static final String CROWBAR = "crowbar";
    private static final int RANDOM_LOCKED_DOORS = 5;
    public ChristmasFactoryLocation(Game g) {
        this.g = g;
        this.items = new ChristmasFactoryItems(g);
        this.escapes = new ChristmasFactoryEscapes(g);
        this.elevator = new FactoryElevator(g);
        this.blower = new FactoryBlower(g);
        this.liftModel = new FactoryLiftModel(g);
    }

    @Override
    public void reset(ServerWorld w) {
        policeCalled = false;
        locks.clear(); locks.addAll(ChristmasFactory.locks());
        maniacDoors.clear();
        escapes.reset(w);
        blower.reset(w);
        liftModel.reset(w);
        elevator.reset(w);
        lockRandomDoors(w);
        for (ChristmasFactory.Lock l : locks) for (BlockPos p : l.doors()) closeDoor(w, p);
        for (int[] d : ChristmasFactory.PLAIN_DOORS) closeDoor(w, new BlockPos(d[0], d[1], d[2]));
    }

    private void lockRandomDoors(ServerWorld w) {
        List<List<BlockPos>> doors = new ArrayList<>();
        for (int[] d : ChristmasFactory.PLAIN_DOORS) {
            BlockPos p = new BlockPos(d[0], d[1], d[2]);
            if (!(w.getBlockState(p).getBlock() instanceof DoorBlock)) continue;
            doors.stream().filter(leaves -> leaves.stream().anyMatch(q -> q.getManhattanDistance(p) == 1))
                    .findFirst().ifPresentOrElse(leaves -> leaves.add(p),
                            () -> doors.add(new ArrayList<>(List.of(p))));
        }
        Collections.shuffle(doors, g.rnd);
        doors.stream().limit(RANDOM_LOCKED_DOORS).forEach(leaves -> locks.add(new ChristmasFactory.Lock(CROWBAR, leaves)));
    }

    @Override
    public void generateItems(ServerWorld w) {
        items.generate(w);
    }

    @Override
    public void spawnEscapes(ServerWorld w) {
        escapes.spawn(w);
        for (ChristmasFactory.Lock l : locks) if (l.key().equals(CROWBAR))
            for (BlockPos p : l.doors()) com.maniac.mod.game.BoardedDoors.spawn(w, p);
        blower.spawn(w);
        liftModel.spawn(w);
        elevator.spawnButtons(w);
    }

    @Override
    public ActionResult onUseEntity(ServerPlayerEntity p, Game.PState s, Game.Obj o) {
        ActionResult r = liftModel.use(p, s, o);
        if (r != null) return r;
        r = blower.use(p, o);
        if (r != null) return r;
        r = elevator.onUseEntity(p, o);
        if (r != null) return r;
        r = escapes.onUseEntity(p, s, o);
        if (r != null) return r;
        return null;
    }

    public ActionResult onUseBlock(ServerPlayerEntity p, BlockPos pos, Game.PState s){
        ActionResult r = escapes.onUseBlock(p, pos, s);
        if (r != null) return r;
        r = elevator.onUseBlock(p, pos, s);
        if (r != null) return r;
        ServerWorld w = g.world();
        BlockState state = w.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock door)) return null;
        BlockPos lower = state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? pos.down() : pos;
        ChristmasFactory.Lock lock = locks.stream().filter(l -> l.doors().stream()
                .anyMatch(d -> d.equals(lower) || d.equals(lower.up()) || d.equals(lower.down())))
                .findFirst().orElse(null);
        if (lock == null) return null;
        if (s.role == Game.Role.MANIAC) {
            BlockState bottom = w.getBlockState(lower);
            if (!maniacDoors.containsKey(lower)) {
                door.setOpen(p, w, bottom, lower, true);
                maniacDoors.put(lower, 40);
            }
            return ActionResult.SUCCESS;
        }
        var held = g.held(p);
        NbtCompound data = Items.data(held);
        if (Items.mid(held).equals("key") && data.getString("key").equals(lock.key())) {
            locks.remove(lock);
            for (BlockPos d : lock.doors()) {
                maniacDoors.remove(d);
                maniacDoors.remove(d.down());
            }
            if (lock.key().equals(CROWBAR)) {
                g.spendCrowbar(p, held, 2);
                for (BlockPos d : lock.doors()) com.maniac.mod.game.BoardedDoors.remove(w, d);
                w.playSound(null, pos, net.minecraft.sound.SoundEvents.ENTITY_ZOMBIE_BREAK_WOODEN_DOOR,
                        net.minecraft.sound.SoundCategory.BLOCKS, 0.8f, 1.3f);
            } else {
                int uses = data.getInt("uses") - 1;
                if (uses <= 0) g.consumeHeld(p);
                else { data.putInt("uses", uses); Items.setData(held, data); }
            }
            door.setOpen(p, w, w.getBlockState(lower), lower, true);
            g.notice(p, lock.key().equals(CROWBAR) ? "Дверь вскрыта" : "Дверь отперта", 1);
            return ActionResult.SUCCESS;
        }
        var key = Items.KEYS.get(lock.key());
        g.notice(p, lock.key().equals(CROWBAR) ? "Заколочено — нужна монтировка"
                : "Заперто — нужен ключ от " + (key == null ? lock.key() : key.label()), 3);
        return ActionResult.FAIL;
    }

    public void unlockSecret() {
        elevator.unlockSecret(g.world());
    }

    public void submitCode(ServerPlayerEntity p, String code) {
        escapes.submitCode(p, code);
    }

    public void onHoldComplete(ServerPlayerEntity p, String key) {
        escapes.onHoldComplete(p, key);
        liftModel.onHoldComplete(p, key);
    }

    public void forkAction(ServerPlayerEntity p, boolean charging) {
        blower.forkAction(p, charging);
    }

    public void tick(ServerWorld w) {
        elevator.tick(w);
        blower.tick(w);
        var it = maniacDoors.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            com.maniac.mod.game.LockedDoorGuard.tick(g, w, entry.getKey());
            if (entry.getValue() <= 1) {
                closeDoor(w, entry.getKey());
                it.remove();
            } else entry.setValue(entry.getValue() - 1);
        }
    }

    public String escapeAt(Box box, boolean policeArrived) {
        return null;
    }

    public boolean policeCalled() {
        return policeCalled;
    }

    public void markPoliceCalled() {
        policeCalled = true;
    }

    @Override
    public boolean phonePowerReady() { return escapes.phonePowerReady(); }

    public void openRoof() {

    }
    void closeDoor(ServerWorld w, BlockPos p) {
        for (BlockPos q : new BlockPos[]{p, p.down()}) {
            BlockState s = w.getBlockState(q);
            if (s.getBlock() instanceof DoorBlock door && s.get(DoorBlock.HALF) == DoubleBlockHalf.LOWER) {
                door.setOpen(null, w, s, q, false);
                return;
            }
        }
    }
}
