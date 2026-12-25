package com.maniac.mod.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

public final class CompositeModel2BlockEntity extends BlockEntity {
    public CompositeModel2BlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.COMPOSITE_MODEL_2_ENTITY, pos, state);
    }
}
