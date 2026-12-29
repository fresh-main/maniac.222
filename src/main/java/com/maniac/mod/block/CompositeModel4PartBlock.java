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

/** Invisible collision cells linked to the base of the fourth model. */
public final class CompositeModel4PartBlock extends Block {
    public static final MapCodec<CompositeModel4PartBlock> CODEC = createCodec(CompositeModel4PartBlock::new);
    private static final IntProperty X = IntProperty.of("x_offset", 0, 4);
    private static final IntProperty Y = IntProperty.of("y_offset", 0, 2);
    private static final IntProperty Z = IntProperty.of("z_offset", 0, 4);
    public CompositeModel4PartBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(X, 2).with(Y, 0).with(Z, 2));
    }
    @Override protected MapCodec<? extends Block> getCodec() { return CODEC; }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(X, Y, Z); }
    @Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.INVISIBLE; }

    static BlockState stateFor(BlockPos offset) {
        return ModBlocks.COMPOSITE_MODEL_4_PART.getDefaultState().with(X, offset.getX()+2)
                .with(Y, offset.getY()).with(Z, offset.getZ()+2);
    }
    static BlockPos offset(BlockState state) {
        return new BlockPos(state.get(X)-2, state.get(Y), state.get(Z)-2);
    }
    private VoxelShape shape(BlockState state, BlockView world, BlockPos pos) {
        BlockPos offset = offset(state);
        BlockState base = world.getBlockState(pos.subtract(offset));
        if (!base.isOf(ModBlocks.COMPOSITE_MODEL_4)) return VoxelShapes.empty();
        return CompositeModel4Data.shapes(base.get(CompositeModel4Block.FACING)).getOrDefault(offset, VoxelShapes.empty());
    }
    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shape(state, world, pos);
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return shape(state, world, pos);
    }
    @Override public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient) {
            BlockPos base = pos.subtract(offset(state));
            if (world.getBlockState(base).isOf(ModBlocks.COMPOSITE_MODEL_4)) world.breakBlock(base, !player.isCreative(), player);
        }
        return super.onBreak(world, pos, state, player);
    }
}
