package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.game.Game;
import com.maniac.mod.location.Location;
import com.maniac.mod.location.camp.CampEscapes;
import com.maniac.mod.location.camp.CampItems;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

public class ChristmasFactoryLocation implements Location {
    final Game g;
    final CampItems items;
    final CampEscapes escapes;
    public ChristmasFactoryLocation(Game g) {
        this.g = g;
        this.items = new CampItems(g);
        this.escapes = new CampEscapes(g);
    }
    public void reset(ServerWorld w){

    }

    public void generateItems(ServerWorld w) {

    }

    public void spawnEscapes(ServerWorld w) {

    }

    public ActionResult onUseEntity(ServerPlayerEntity p, Game.PState s, Game.Obj o) {
        return null;
    }

    public ActionResult onUseBlock(ServerPlayerEntity p, BlockPos pos, Game.PState s){
        return null;
    }

    public void onHoldComplete(ServerPlayerEntity p, String key) {

    }

    public void tick(ServerWorld w) {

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
}
