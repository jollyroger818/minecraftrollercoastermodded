package com.jollyroger.darkride.block;

import com.jollyroger.darkride.ModItems;
import com.jollyroger.darkride.ride.RideManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Invisible block that starts a ride. Walk into it (or give it a redstone pulse) and it brings a car to the
 * nearest Station Block (within 16 blocks), seats you and everyone standing on that station, and sends the car off.
 * Easiest setup: place it right above the station, so stepping onto the station starts the ride.
 */
public class RideActivatorBlock extends Block {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	public static final int SEARCH_RADIUS = 16;

	public RideActivatorBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(POWERED);
	}

	@Override
	public BlockState getStateForPlacement(BlockPlaceContext context) {
		return defaultBlockState().setValue(POWERED, context.getLevel().hasNeighborSignal(context.getClickedPos()));
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Tracks.holding(context, ModItems.RIDE_WRENCH) ? Shapes.block() : Shapes.empty();
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	/** Players walk "into" the activator even though it has no collision. */
	@Override
	protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
		return Shapes.block();
	}

	/** Last game tick each player was inside an activator, so it only fires when you step in, not while you stand there. */
	private static final Map<UUID, Long> LAST_INSIDE = new HashMap<>();

	@Override
	protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier effects, boolean isPrecise) {
		if (level.isClientSide() || !(entity instanceof ServerPlayer player)) {
			return;
		}
		long now = level.getGameTime();
		Long last = LAST_INSIDE.put(player.getUUID(), now);
		boolean steppedIn = last == null || now - last > 5;
		if (!steppedIn || player.isPassenger() || RideManager.carOf(player) != null || RideManager.justFinished(player, now)) {
			return;
		}
		BlockPos station = nearestStation(level, pos);
		if (station != null) {
			RideManager.dispatch((ServerLevel) level, station, player);
		}
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean movedByPiston) {
		if (level.isClientSide()) {
			return;
		}
		boolean powered = level.hasNeighborSignal(pos);
		if (powered != state.getValue(POWERED)) {
			level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
			if (powered) {
				BlockPos station = nearestStation(level, pos);
				if (station != null) {
					RideManager.dispatch((ServerLevel) level, station, null);
				}
			}
		}
	}

	public static BlockPos nearestStation(Level level, BlockPos from) {
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (BlockPos p : BlockPos.betweenClosed(from.offset(-SEARCH_RADIUS, -SEARCH_RADIUS, -SEARCH_RADIUS),
				from.offset(SEARCH_RADIUS, SEARCH_RADIUS, SEARCH_RADIUS))) {
			if (level.getBlockState(p).getBlock() instanceof TrackBlock track && track.kind() == TrackKind.STATION) {
				double d = p.distSqr(from);
				if (d < bestDist) {
					bestDist = d;
					best = p.immutable();
				}
			}
		}
		return best;
	}
}
