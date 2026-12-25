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

public final class CompositeModel2Block extends BlockWithEntity {
    public static final MapCodec<CompositeModel2Block> CODEC = createCodec(CompositeModel2Block::new);
    public static final EnumProperty<Direction> FACING = Properties.HORIZONTAL_FACING;

    public CompositeModel2Block(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }
    @Override protected MapCodec<? extends BlockWithEntity> getCodec() { return CODEC; }
    @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(FACING); }
    @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new CompositeModel2BlockEntity(pos, state);
    }
    @Override public BlockState getPlacementState(ItemPlacementContext context) {
        Direction facing = context.getHorizontalPlayerFacing().getOpposite();
        BlockPos base = context.getBlockPos();
        World world = context.getWorld();
        for (BlockPos offset : CompositeModel2Data.shapes(facing).keySet()) {
            BlockPos pos = base.add(offset);
            // The lowered model may touch the supporting floor. Leave that floor intact.
            if (offset.getY() < 0) continue;
            if (world.isOutOfHeightLimit(pos) || !world.getBlockState(pos).canReplace(context)) return null;
        }
        return getDefaultState().with(FACING, facing);
    }
    @Override public void onPlaced(World world, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.onPlaced(world, pos, state, placer, stack);
        if (world.isClient) return;
        for (BlockPos offset : CompositeModel2Data.shapes(state.get(FACING)).keySet()) {
            if (offset.equals(BlockPos.ORIGIN)) continue;
            if (offset.getY() < 0 && (world.isOutOfHeightLimit(pos.add(offset))
                    || !world.getBlockState(pos.add(offset)).isReplaceable())) continue;
            world.setBlockState(pos.add(offset), CompositeModel2PartBlock.stateFor(offset),
                    Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
        }
    }
    @Override protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState replacement, boolean moved) {
        if (!world.isClient && state.getBlock() != replacement.getBlock()) {
            // Include cells from the previous, higher version of the model as well.
            for (BlockPos offset : BlockPos.iterate(-4, -1, -4, 4, 2, 4)) {
                if (offset.equals(BlockPos.ORIGIN)) continue;
                BlockPos cell = pos.add(offset);
                BlockState part = world.getBlockState(cell);
                if (part.isOf(ModBlocks.COMPOSITE_MODEL_2_PART) && CompositeModel2PartBlock.offset(part).equals(offset))
                    world.removeBlock(cell, false);
            }
        }
        super.onStateReplaced(state, world, pos, replacement, moved);
    }
    @Override protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return CompositeModel2Data.shapes(state.get(FACING)).get(BlockPos.ORIGIN);
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return CompositeModel2Data.shapes(state.get(FACING)).get(BlockPos.ORIGIN);
    }
}
