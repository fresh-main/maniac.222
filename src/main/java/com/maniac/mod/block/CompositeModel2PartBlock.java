package com.maniac.mod.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/** Invisible collision cells linked to the base of the second model. */
public final class CompositeModel2PartBlock extends Block {
    public static final MapCodec<CompositeModel2PartBlock> CODEC = createCodec(CompositeModel2PartBlock::new);
    private static final IntProperty X = IntProperty.of("x_offset", 0, 8);
    private static final IntProperty Y = IntProperty.of("y_offset", 0, 2);
    private static final BooleanProperty BELOW = BooleanProperty.of("below");
    private static final IntProperty Z = IntProperty.of("z_offset", 0, 8);
    public CompositeModel2PartBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(X, 4).with(Y, 0).with(Z, 4).with(BELOW, false));
    }
    @Override protected MapCodec<? extends Block> getCodec() { return CODEC; }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(X, Y, Z, BELOW); }
    @Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.INVISIBLE; }

    static BlockState stateFor(BlockPos offset) {
        return ModBlocks.COMPOSITE_MODEL_2_PART.getDefaultState().with(X, offset.getX()+4)
                .with(Y, Math.max(0, offset.getY())).with(BELOW, offset.getY() < 0).with(Z, offset.getZ()+4);
    }
    static BlockPos offset(BlockState state) {
        return new BlockPos(state.get(X)-4, state.get(BELOW) ? -1 : state.get(Y), state.get(Z)-4);
    }
    private VoxelShape shape(BlockState state, BlockView world, BlockPos pos) {
        BlockPos offset = offset(state);
        BlockState base = world.getBlockState(pos.subtract(offset));
        if (!base.isOf(ModBlocks.COMPOSITE_MODEL_2)) return VoxelShapes.empty();
        return CompositeModel2Data.shapes(base.get(CompositeModel2Block.FACING)).getOrDefault(offset, VoxelShapes.empty());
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
            if (world.getBlockState(base).isOf(ModBlocks.COMPOSITE_MODEL_2)) world.breakBlock(base, !player.isCreative(), player);
        }
        return super.onBreak(world, pos, state, player);
    }
}
