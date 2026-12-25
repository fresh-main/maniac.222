package com.maniac.mod.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.EnumProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public final class CompositeModelBlock extends BlockWithEntity {
    public static final MapCodec<CompositeModelBlock> CODEC = createCodec(CompositeModelBlock::new);
    public static final EnumProperty<Direction> FACING = Properties.HORIZONTAL_FACING;

    public CompositeModelBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends BlockWithEntity> getCodec() { return CODEC; }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new CompositeModelBlockEntity(pos, state);
    }

    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        BlockPos pos = context.getBlockPos();
        World world = context.getWorld();
        for (int level = 1; level <= 2; level++) {
            BlockPos above = pos.up(level);
            if (world.isOutOfHeightLimit(above) || !world.getBlockState(above).canReplace(context)) return null;
        }
        return getDefaultState().with(FACING, context.getHorizontalPlayerFacing().getOpposite());
    }

    @Override public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (world.isClient) return;
        for (int level = 1; level <= 2; level++)
            world.setBlockState(pos.up(level), ModBlocks.COMPOSITE_MODEL_PART.getDefaultState()
                    .with(CompositeModelPartBlock.LEVEL, level), Block.NOTIFY_ALL);
    }

    @Override protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!world.isClient && state.getBlock() != newState.getBlock()) {
            for (int level = 1; level <= 2; level++) {
                BlockPos above = pos.up(level);
                BlockState part = world.getBlockState(above);
                if (part.isOf(ModBlocks.COMPOSITE_MODEL_PART) && part.get(CompositeModelPartBlock.LEVEL) == level)
                    world.removeBlock(above, false);
            }
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return CompositeModelData.shape(state.get(FACING), 0);
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return CompositeModelData.shape(state.get(FACING), 0);
    }
}
