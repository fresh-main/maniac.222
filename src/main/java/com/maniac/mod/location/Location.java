package com.maniac.mod.location;

import com.maniac.mod.game.Game.Obj;
import com.maniac.mod.game.Game.PState;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

public interface Location {
    void reset(ServerWorld w);

    void generateItems(ServerWorld w);

    void spawnEscapes(ServerWorld w);

    ActionResult onUseEntity(ServerPlayerEntity p, PState s, Obj o);

    ActionResult onUseBlock(ServerPlayerEntity p, BlockPos pos, PState s);

    void onHoldComplete(ServerPlayerEntity p, String key);

    void tick(ServerWorld w);

    String escapeAt(Box box, boolean policeArrived);

    boolean policeCalled();

    void markPoliceCalled();

    void openRoof();

    void appendObjectives(StringBuilder b);

    void appendManiacObjectives(StringBuilder b);
}
