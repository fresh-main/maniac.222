package com.maniac.mod.block;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;

public final class CompositeModelBlockEntity extends BlockEntity {
    public CompositeModelBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.COMPOSITE_MODEL_ENTITY, pos, state);
    }
}
