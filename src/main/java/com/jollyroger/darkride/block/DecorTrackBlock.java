package com.jollyroger.darkride.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Decorative track that riders see. It does nothing on its own: place it directly UNDER the
 * invisible path so the rails sit right below the cart. Its model sits in the top of the block.
 */
public class DecorTrackBlock extends HorizontalBlock {
	private static final VoxelShape FLAT = Block.box(0, 13, 0, 16, 16, 16);
	private final boolean slope;

	public DecorTrackBlock(boolean slope, Properties properties) {
		super(properties);
		this.slope = slope;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return slope ? Shapes.block() : FLAT;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return slope ? Shapes.empty() : FLAT;
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}
}
