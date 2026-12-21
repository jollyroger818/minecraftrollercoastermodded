package com.jollyroger.darkride.block;

import com.jollyroger.darkride.ModItems;
import com.jollyroger.darkride.ride.RideManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A ride path block. Normally invisible with no collision; you can only see and click it while holding the
 * Ride Wrench (or a track piece). Click it with a track piece to draw that visible track on it ("skin").
 */
public class TrackBlock extends Block implements EntityBlock {
	public static final EnumProperty<TrackSkin> SKIN = EnumProperty.create("skin", TrackSkin.class);
	public static final EnumProperty<TrackShape> SHAPE = EnumProperty.create("shape", TrackShape.class);
	/** Rail-style connection of plain path blocks (picked automatically when placed). */
	public static final EnumProperty<TrackConn> CONN = EnumProperty.create("conn", TrackConn.class);
	public static final EnumProperty<Direction> SKIN_FACING = EnumProperty.create("skin_facing", Direction.class,
			Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

	protected static final VoxelShape FLAT = Block.box(0, 0, 0, 16, 3, 16);
	protected static final VoxelShape SLOPE_SHAPE = Block.box(0, 0, 0, 16, 8, 16);
	/** Stations stay clickable without the wrench (a thin pad at the bottom) so riders can board. */
	private static final VoxelShape STATION_PAD = Block.box(0, 0, 0, 16, 2, 16);

	private final TrackKind kind;

	public TrackBlock(TrackKind kind, Properties properties) {
		super(properties);
		this.kind = kind;
		if (defaultBlockState().hasProperty(SKIN)) {
			registerDefaultState(defaultBlockState().setValue(SKIN, TrackSkin.NONE).setValue(SHAPE, TrackShape.STRAIGHT)
					.setValue(SKIN_FACING, Direction.NORTH).setValue(CONN, TrackConn.NORTH_SOUTH));
		}
	}

	public TrackKind kind() {
		return kind;
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(SKIN, SHAPE, SKIN_FACING, CONN);
	}

	@Override
	public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext context) {
		BlockState state = defaultBlockState();
		if (state.hasProperty(CONN)) {
			state = state.setValue(CONN, Tracks.autoConnect(context.getLevel(), context.getClickedPos(), context.getHorizontalDirection()));
		}
		return state;
	}

	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
		super.onPlace(state, level, pos, oldState, movedByPiston);
		if (!level.isClientSide() && oldState.getBlock() != state.getBlock()) {
			Tracks.settle(level, pos, state);
		}
	}

	/** True if this block shows sloped track, so the car rides half a block higher in its middle. */
	public static boolean isSlope(BlockState state) {
		if (state.getBlock() instanceof DecorTrackBlock decor) {
			return decor.shape() == TrackShape.SLOPE;
		}
		return state.hasProperty(SKIN) && state.getValue(SKIN) != TrackSkin.NONE && state.getValue(SHAPE) == TrackShape.SLOPE;
	}

	protected static boolean skinned(BlockState state) {
		return state.hasProperty(SKIN) && state.getValue(SKIN) != TrackSkin.NONE;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TrackBlockEntity(pos, state);
	}

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(Level level, BlockState state,
			net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
		if (level.isClientSide() || !TrainTrackVisuals.isTrain(state) || type != com.jollyroger.darkride.ModBlockEntities.TRACK) {
			return null;
		}
		return (l, p, s, be) -> TrackBlockEntity.tickVisuals(l, p, s, (TrackBlockEntity) be);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return skinned(state) ? RenderShape.MODEL : RenderShape.INVISIBLE;
	}

	private static boolean holdingRideTool(CollisionContext context) {
		if (Tracks.holding(context, ModItems.RIDE_WRENCH)) {
			return true;
		}
		for (Block b : com.jollyroger.darkride.ModBlocks.DECOR_TRACKS) {
			if (Tracks.holding(context, b.asItem())) {
				return true;
			}
		}
		return false;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (holdingRideTool(context)) {
			return Shapes.block();
		}
		if (skinned(state)) {
			return state.getValue(SHAPE) == TrackShape.SLOPE ? SLOPE_SHAPE : FLAT;
		}
		return kind == TrackKind.STATION ? STATION_PAD : Shapes.empty();
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return skinned(state) && state.getValue(SHAPE) != TrackShape.SLOPE ? FLAT : Shapes.empty();
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		// Let the wrench do its own thing instead of boarding.
		if (stack.is(ModItems.RIDE_WRENCH)) {
			return InteractionResult.PASS;
		}
		// Clicking with a track piece draws that track on this block (click again with the same piece to remove it).
		if (state.hasProperty(SKIN) && stack.getItem() instanceof BlockItem bi && bi.getBlock() instanceof DecorTrackBlock decor
				&& decor.skin() != TrackSkin.TRAIN) {
			if (!level.isClientSide()) {
				Direction facing = player.getDirection();
				boolean same = state.getValue(SKIN) == decor.skin() && state.getValue(SHAPE) == decor.shape()
						&& state.getValue(SKIN_FACING) == facing;
				BlockState next = same ? state.setValue(SKIN, TrackSkin.NONE)
						: state.setValue(SKIN, decor.skin()).setValue(SHAPE, decor.shape()).setValue(SKIN_FACING, facing);
				level.setBlock(pos, next, Block.UPDATE_ALL);
				player.sendOverlayMessage(Component.literal(same ? "Track removed from this ride block"
						: "Track added to this ride block (click again with the same piece to remove)"));
			}
			return InteractionResult.SUCCESS;
		}
		return super.useItemOn(stack, state, level, pos, player, hand, hit);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		// Clicking a station (with anything but the wrench) boards the ride.
		if (kind == TrackKind.STATION) {
			if (!level.isClientSide()) {
				RideManager.board(level, pos, player);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}
}
