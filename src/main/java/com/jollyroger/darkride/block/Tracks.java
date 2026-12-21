package com.jollyroger.darkride.block;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;

/**
 * Rail-style track connections. Every path block connects exactly two sides, like a vanilla rail:
 * visible track pieces (and control blocks with track drawn on them) use the piece's own shape; plain
 * path blocks pick their shape automatically from their neighbours when placed (and can be cycled with the wrench).
 */
public final class Tracks {
	private Tracks() {
	}

	public static boolean isTrack(BlockState state) {
		return state.getBlock() instanceof TrackBlock;
	}

	/** True if the player holds this item in either hand. */
	public static boolean holding(CollisionContext context, Item item) {
		if (context.isHoldingItem(item)) {
			return true;
		}
		return context instanceof EntityCollisionContext ec && ec.getEntity() instanceof LivingEntity le && le.isHolding(item);
	}

	/** The two sides this block connects. */
	public static TrackConn connection(BlockState state) {
		if (state.getBlock() instanceof DecorTrackBlock decor) {
			if (decor.skin() == TrackSkin.TRAIN) {
				// train curves are big sweeps the car follows on its own; to the track around them they're straight
				return TrackConn.straight(state.getValue(DecorTrackBlock.FACING));
			}
			return fromPiece(decor.shape(), state.getValue(DecorTrackBlock.FACING));
		}
		if (state.hasProperty(TrackBlock.SKIN) && state.getValue(TrackBlock.SKIN) != TrackSkin.NONE) {
			return fromPiece(state.getValue(TrackBlock.SHAPE), state.getValue(TrackBlock.SKIN_FACING));
		}
		if (state.getBlock() instanceof FacingTrackBlock && state.getValue(FacingTrackBlock.FACING).getAxis().isHorizontal()) {
			return TrackConn.straight(state.getValue(FacingTrackBlock.FACING));
		}
		if (state.hasProperty(TrackBlock.CONN)) {
			return state.getValue(TrackBlock.CONN);
		}
		return TrackConn.NORTH_SOUTH;
	}

	/** The side a sloped piece rises toward, or null. */
	public static Direction ascending(BlockState state) {
		if (state.getBlock() instanceof DecorTrackBlock decor) {
			return decor.shape() == TrackShape.SLOPE ? state.getValue(DecorTrackBlock.FACING) : null;
		}
		if (state.hasProperty(TrackBlock.SKIN) && state.getValue(TrackBlock.SKIN) != TrackSkin.NONE
				&& state.getValue(TrackBlock.SHAPE) == TrackShape.SLOPE) {
			return state.getValue(TrackBlock.SKIN_FACING);
		}
		return null;
	}

	/** Curve pieces facing F run from the side behind you (F's opposite) round to your right (F clockwise). */
	private static TrackConn fromPiece(TrackShape shape, Direction facing) {
		return shape == TrackShape.CURVE ? TrackConn.of(facing.getOpposite(), facing.getClockWise()) : TrackConn.straight(facing);
	}

	/** The path block on side d of pos: level with it, one up, or one down. */
	public static BlockPos neighbour(BlockGetter level, BlockPos pos, Direction d, boolean preferUp) {
		BlockPos side = pos.relative(d);
		BlockPos[] order = preferUp
				? new BlockPos[] {side.above(), side, side.below()}
				: new BlockPos[] {side, side.above(), side.below()};
		for (BlockPos p : order) {
			if (isTrack(level.getBlockState(p))) {
				return p;
			}
		}
		return null;
	}

	/** True if both sides this block connects actually lead to path. */
	public static boolean fullyConnected(BlockGetter level, BlockPos pos, BlockState state) {
		TrackConn c = connection(state);
		return neighbour(level, pos, c.a, false) != null && neighbour(level, pos, c.b, false) != null;
	}

	/** Picks a rail-style shape for a plain path block from the path around it. */
	public static TrackConn autoConnect(BlockGetter level, BlockPos pos, Direction placeFacing) {
		List<Direction> wanted = new ArrayList<>();
		List<Direction> free = new ArrayList<>();
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos n = neighbour(level, pos, d, false);
			if (n == null) {
				continue;
			}
			BlockState ns = level.getBlockState(n);
			if (connection(ns).has(d.getOpposite())) {
				wanted.add(d);
			} else if (!fullyConnected(level, n, ns) && autoShaped(ns)) {
				free.add(d);
			}
		}
		List<Direction> all = new ArrayList<>(wanted);
		all.addAll(free);
		if (all.isEmpty()) {
			return TrackConn.straight(placeFacing);
		}
		Direction first = all.get(0);
		if (all.size() == 1) {
			return TrackConn.straight(first);
		}
		if (all.contains(first.getOpposite())) {
			return TrackConn.straight(first);
		}
		return TrackConn.of(first, all.get(1));
	}

	/** Plain path blocks pick their own shape; track pieces and skinned blocks keep theirs. */
	public static boolean autoShaped(BlockState state) {
		return state.hasProperty(TrackBlock.CONN) && !(state.getBlock() instanceof FacingTrackBlock)
				&& !(state.hasProperty(TrackBlock.SKIN) && state.getValue(TrackBlock.SKIN) != TrackSkin.NONE);
	}

	/** After a path block is placed: neighbours with a loose end turn to join it, like rails do. */
	/** Called when any path block appears (placed by hand, /fill, /setblock or a building tool). */
	public static void settle(Level level, BlockPos pos, BlockState state) {
		if (autoShaped(state) && !fullyConnected(level, pos, state)) {
			TrackConn c = autoConnect(level, pos, Direction.NORTH);
			if (c != state.getValue(TrackBlock.CONN)) {
				level.setBlock(pos, state.setValue(TrackBlock.CONN, c), Block.UPDATE_CLIENTS);
			}
		}
		updateNeighbours(level, pos);
	}

	public static void updateNeighbours(Level level, BlockPos pos) {
		for (Direction d : Direction.Plane.HORIZONTAL) {
			BlockPos n = neighbour(level, pos, d, false);
			if (n == null) {
				continue;
			}
			BlockState ns = level.getBlockState(n);
			if (autoShaped(ns) && !connection(ns).has(d.getOpposite()) && !fullyConnected(level, n, ns)) {
				TrackConn c = autoConnect(level, n, d.getOpposite());
				if (c != ns.getValue(TrackBlock.CONN)) {
					level.setBlock(n, ns.setValue(TrackBlock.CONN, c), Block.UPDATE_CLIENTS);
				}
			}
		}
	}
}
