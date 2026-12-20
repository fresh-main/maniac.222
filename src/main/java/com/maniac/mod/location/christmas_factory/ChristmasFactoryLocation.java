package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.game.Game;
import com.maniac.mod.location.Location;
import com.maniac.mod.location.camp.Camp;
import com.maniac.mod.location.camp.CampEscapes;
import com.maniac.mod.location.camp.CampItems;
import net.minecraft.block.BlockState;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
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
    public ChristmasFactoryLocation(Game g) {
        this.g = g;
        this.items = new ChristmasFactoryItems(g);
        this.escapes = new ChristmasFactoryEscapes(g);
        this.elevator = new FactoryElevator(g);
    }

    @Override
    public void reset(ServerWorld w) {
        locks.clear(); locks.addAll(ChristmasFactory.locks());
        maniacDoors.clear();
        escapes.reset(w);
        elevator.reset(w);
        for (ChristmasFactory.Lock l : locks) for (BlockPos p : l.doors()) closeDoor(w, p);
        for (int[] d : ChristmasFactory.PLAIN_DOORS) closeDoor(w, new BlockPos(d[0], d[1], d[2]));
    }

    @Override
    public void generateItems(ServerWorld w) {
        items.generate(w);
    }

    @Override
    public void spawnEscapes(ServerWorld w) {
        escapes.spawn(w);
    }

    @Override
    public ActionResult onUseEntity(ServerPlayerEntity p, Game.PState s, Game.Obj o) {
        ActionResult r = elevator.onUseEntity(p, o);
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
        return null;
    }

    public void submitCode(ServerPlayerEntity p, String code) {
        escapes.submitCode(p, code);
    }

    public void onHoldComplete(ServerPlayerEntity p, String key) {
        escapes.onHoldComplete(p, key);
    }

    public void tick(ServerWorld w) {
        elevator.tick(w);
    }

    public String escapeAt(Box box, boolean policeArrived) {
        return null;
    }

    public boolean policeCalled() {
        return false;
    }

    public void markPoliceCalled() {

    }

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
