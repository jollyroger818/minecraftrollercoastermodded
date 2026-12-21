package com.jollyroger.darkride.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A visible, one-block-tall double swing gate. Like the Ride Gate it opens while a car waits at the nearest
 * station and closes when the car leaves, but it swings open and shut. Click it with the wrench to change its look.
 */
public class AnimatedGateBlock extends HorizontalBlock {
	public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
	public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 4);
	public static final EnumProperty<GateStyle> STYLE = EnumProperty.create("style", GateStyle.class);
	private static final int STEP_TICKS = 2;

	private static final VoxelShape OUTLINE_NS = Block.box(0, 0, 6, 16, 16, 10);
	private static final VoxelShape OUTLINE_EW = Block.box(6, 0, 0, 10, 16, 16);
	private static final VoxelShape CLOSED_NS = Block.box(0, 0, 6, 16, 24, 10);
	private static final VoxelShape CLOSED_EW = Block.box(6, 0, 0, 10, 24, 16);
	private static final VoxelShape POSTS_NS = Shapes.or(Block.box(0, 0, 6, 1.5, 24, 10), Block.box(14.5, 0, 6, 16, 24, 10));
	private static final VoxelShape POSTS_EW = Shapes.or(Block.box(6, 0, 0, 10, 24, 1.5), Block.box(6, 0, 14.5, 10, 24, 16));

	public AnimatedGateBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(STAGE, 0).setValue(STYLE, GateStyle.IRON));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(OPEN, STAGE, STYLE);
	}

	private static boolean alongX(BlockState state) {
		return state.getValue(FACING).getAxis() == Direction.Axis.Z;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return alongX(state) ? OUTLINE_NS : OUTLINE_EW;
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		boolean closed = state.getValue(STAGE) <= 1;
		return alongX(state) ? (closed ? CLOSED_NS : POSTS_NS) : (closed ? CLOSED_EW : POSTS_EW);
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	/** Called by the ride when the gate should open or close: it then swings one step every 2 ticks. */
	public static void setOpen(ServerLevel level, BlockPos pos, BlockState state, boolean open) {
		if (state.getValue(OPEN) == open) {
			return;
		}
		level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_CLIENTS);
		level.scheduleTick(pos, state.getBlock(), STEP_TICKS);
		level.playSound(null, pos, open ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.7f, 1.1f);
	}

	@Override
	protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
		int stage = state.getValue(STAGE);
		int target = state.getValue(OPEN) ? 4 : 0;
		if (stage == target) {
			return;
		}
		stage += stage < target ? 1 : -1;
		level.setBlock(pos, state.setValue(STAGE, stage), Block.UPDATE_CLIENTS);
		if (stage != target) {
			level.scheduleTick(pos, this, STEP_TICKS);
		}
	}
}
