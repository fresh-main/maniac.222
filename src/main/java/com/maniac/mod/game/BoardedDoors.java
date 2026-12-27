package com.maniac.mod.game;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.AffineTransformation;
import net.minecraft.util.math.BlockPos;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class BoardedDoors {
    private BoardedDoors() {}

    private record Part(Block block, float qx, float qy, float qz, float qw,
                        float sx, float sy, float sz, float tx, float ty, float tz) {}

    private static final Part[] PARTS = {
            new Part(Blocks.GRAY_CONCRETE, 0.1167062f, 0.6974092f, -0.1167062f, 0.6974092f, 0.04084001f, 0.03640816f, 0.040520344f, -0.5799701f, -0.10300382f, 0.03446907f),
            new Part(Blocks.GRAY_CONCRETE, -0.1409744f, 0.6929114f, 0.1409744f, 0.6929114f, 0.040840007f, 0.036408152f, 0.040520336f, 0.5949296f, 0.08771709f, 0.03446907f),
            new Part(Blocks.GRAY_CONCRETE, 0.2476339f, 0.6623273f, -0.2476339f, 0.6623273f, 0.040840022f, 0.03640813f, 0.04052031f, -0.57632494f, -0.4407428f, 0.034469076f),
            new Part(Blocks.GRAY_CONCRETE, -0.00617062f, 0.7070799f, 0.00617062f, 0.7070799f, 0.04084001f, 0.036408152f, 0.04052034f, 0.5844681f, -0.70403445f, 0.034469076f),
            new Part(Blocks.SPRUCE_SLAB, 0.4449967f, -0.5495252f, 0.5495252f, -0.4449967f, 0.18749969f, 0.12499993f, 1.4374989f, -0.6835518f, -0.32136226f, 0.062499985f),
            new Part(Blocks.GRAY_CONCRETE, 0.2476340f, 0.6623273f, -0.2476340f, 0.6623273f, 0.040839992f, 0.036408134f, 0.04052032f, -0.5763248f, 0.7467571f, 0.03446907f),
            new Part(Blocks.GRAY_CONCRETE, -0.00617062f, 0.7070798f, 0.00617062f, 0.7070798f, 0.040839992f, 0.03640815f, 0.04052034f, 0.5844686f, 0.48346534f, 0.03446907f),
            new Part(Blocks.SPRUCE_SLAB, 0.4449967f, -0.5495252f, 0.5495252f, -0.4449967f, 0.18749984f, 0.12499998f, 1.4374992f, -0.68355167f, 0.8661376f, 0.062499985f),
            new Part(Blocks.SPRUCE_SLAB, 0.5416752f, -0.4545195f, 0.4545195f, -0.5416752f, 0.18749982f, 0.12499996f, 1.4374994f, -0.7241098f, -0.032484025f, 0.062499985f)
    };

    public static void spawn(ServerWorld w, BlockPos door) {
        BlockState state = w.getBlockState(door);
        if (!(state.getBlock() instanceof DoorBlock)) return;
        BlockPos lower = lower(state, door);
        float yaw = switch (state.get(DoorBlock.FACING)) {
            case WEST -> 90;
            case NORTH -> 180;
            case EAST -> 270;
            default -> 0;
        };
        for (Part p : PARTS) {
            var e = EntityType.BLOCK_DISPLAY.create(w, SpawnReason.COMMAND);
            if (e == null) continue;
            e.refreshPositionAndAngles(lower.getX() + 0.5, lower.getY() + 1, lower.getZ() + 0.5, yaw, 0);
            e.setBlockState(p.block.getDefaultState());
            e.setTransformation(new AffineTransformation(new Vector3f(p.tx, p.ty, p.tz),
                    new Quaternionf(p.qx, p.qy, p.qz, p.qw), new Vector3f(p.sx, p.sy, p.sz), new Quaternionf()));
            e.addCommandTag(Ents.TAG);
            e.addCommandTag(tag(lower));
            w.spawnEntity(e);
        }
    }

    public static void remove(ServerWorld w, BlockPos door) {
        String tag = tag(lower(w.getBlockState(door), door));
        List<Entity> list = new ArrayList<>();
        for (Entity e : w.iterateEntities()) if (e != null && e.getCommandTags().contains(tag)) list.add(e);
        list.forEach(Entity::discard);
    }

    private static BlockPos lower(BlockState state, BlockPos pos) {
        return state.getBlock() instanceof DoorBlock && state.get(DoorBlock.HALF) == DoubleBlockHalf.UPPER
                ? pos.down() : pos;
    }

    private static String tag(BlockPos pos) {
        return "maniac_board_" + pos.asLong();
    }
}
