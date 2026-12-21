package com.jollyroger.darkride.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * A path block with a direction. Direction blocks can point any of the 6 ways;
 * stations only point horizontally (the way the car leaves).
 */
public class FacingTrackBlock extends TrackBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;

	private final boolean horizontalOnly;

	public FacingTrackBlock(TrackKind kind, boolean horizontalOnly, Properties properties) {
		super(kind, properties);
		this.horizontalOnly = horizontalOnly;
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
	}

	public boolean horizontalOnly() {
		return horizontalOnly;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		Direction dir = horizontalOnly ? context.getHorizontalDirection() : context.getNearestLookingDirection();
		BlockState state = super.getStateForPlacement(context);
		if (dir.getAxis().isHorizontal()) {
			state = state.setValue(CONN, TrackConn.straight(dir));
		}
		return state.setValue(FACING, dir);
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}
}
