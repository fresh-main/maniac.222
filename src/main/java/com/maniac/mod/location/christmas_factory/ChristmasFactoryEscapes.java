package com.maniac.mod.location.christmas_factory;

import com.maniac.mod.game.Ents;
import com.maniac.mod.game.Game;
import com.maniac.mod.game.Items;
import com.maniac.mod.location.camp.Camp;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class ChristmasFactoryEscapes {
    final Game g;

    public ChristmasFactoryEscapes(Game g) {
        this.g = g;
    }
    public void reset(ServerWorld w) {

    }
    public ActionResult onUseEntity(ServerPlayerEntity p, Game.PState s, Game.Obj o) {
        ServerWorld w = g.world();
        ItemStack h = g.held(p);
        String mid = Items.mid(h);
        boolean survivor = s.role == Game.Role.PEACEFUL || s.role == Game.Role.POLICE;

        return null;
    }
    public void spawn(ServerWorld w) {

    }
}
