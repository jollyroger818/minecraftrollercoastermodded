package com.jollyroger.darkride.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Visible track. It sits on the block below it and works as ride path, so cars ride right on top of it.
 * Slope pieces rise toward the way you face when placing them (place them going uphill).
 */
public class DecorTrackBlock extends TrackBlock {
	public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
	private final TrackSkin skin;
	private final TrackShape shape;
	private final boolean slope;

	public DecorTrackBlock(TrackSkin skin, TrackShape shape, Properties properties) {
		super(TrackKind.TRACK, properties);
		this.skin = skin;
		this.shape = shape;
		this.slope = shape == TrackShape.SLOPE;
		registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH));
	}

	public TrackSkin skin() {
		return skin;
	}

	public TrackShape shape() {
		return shape;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(FACING);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
	}

	@Override
	protected BlockState rotate(BlockState state, Rotation rotation) {
		return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
	}

	@Override
	protected BlockState mirror(BlockState state, Mirror mirror) {
		return state.rotate(mirror.getRotation(state.getValue(FACING)));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		// train track is drawn by its displays (it's too wide for a block model)
		return skin == TrackSkin.TRAIN ? RenderShape.INVISIBLE : RenderShape.MODEL;
	}

	@Override
	public void setPlacedBy(net.minecraft.world.level.Level level, BlockPos pos, BlockState state,
			net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
		super.setPlacedBy(level, pos, state, placer, stack);
		if (level.isClientSide() || !TrainTrackVisuals.isCurve(state)) {
			return;
		}
		// A big train curve ends several blocks away: put a straight piece there so the line carries on from it.
		BlockPos end = TrainTrackVisuals.curveEnd(pos, state);
		Block straight = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(
				net.minecraft.resources.Identifier.fromNamespaceAndPath("darkride", "train_track_straight"));
		if (level.getBlockState(end).canBeReplaced() && straight instanceof DecorTrackBlock) {
			level.setBlockAndUpdate(end, straight.defaultBlockState().setValue(FACING, TrainTrackVisuals.curveSide(state)));
		}
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return slope ? SLOPE_SHAPE : FLAT;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return slope ? Shapes.empty() : FLAT;
	}
}
