package com.maniac.mod.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Invisible upper two cells of the composite block. */
public final class CompositeModelPartBlock extends Block {
    public static final MapCodec<CompositeModelPartBlock> CODEC = createCodec(CompositeModelPartBlock::new);
    public static final IntProperty LEVEL = IntProperty.of("level", 1, 2);

    public CompositeModelPartBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(LEVEL, 1));
    }

    @Override protected MapCodec<? extends Block> getCodec() { return CODEC; }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(LEVEL); }
    @Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.INVISIBLE; }

    private VoxelShape shape(BlockState state, BlockView world, BlockPos pos) {
        int level = state.get(LEVEL);
        BlockState base = world.getBlockState(pos.down(level));
        return base.isOf(ModBlocks.COMPOSITE_MODEL)
                ? CompositeModelData.shape(base.get(CompositeModelBlock.FACING), level) : VoxelShapes.empty();
    }

    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shape(state, world, pos);
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shape(state, world, pos);
    }

    @Override public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient) {
            BlockPos base = pos.down(state.get(LEVEL));
            if (world.getBlockState(base).isOf(ModBlocks.COMPOSITE_MODEL))
                world.breakBlock(base, !player.isCreative(), player);
        }
        return super.onBreak(world, pos, state, player);
    }
}
