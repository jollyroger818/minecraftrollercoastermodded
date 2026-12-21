package com.jollyroger.darkride.item;

import com.jollyroger.darkride.block.FacingTrackBlock;
import com.jollyroger.darkride.block.RideActivatorBlock;
import com.jollyroger.darkride.block.SpeakerBlockEntity;
import com.jollyroger.darkride.block.TrackBlock;
import com.jollyroger.darkride.block.TrackBlockEntity;
import com.jollyroger.darkride.block.TrackKind;
import com.jollyroger.darkride.ride.CartModels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Ride Wrench. While you hold it, the invisible ride blocks show up and can be clicked.
 * Right-click a ride block to cycle its most common setting. Sneak + right-click to read its settings.
 */
public class RideWrenchItem extends Item {
	private static final double[] SPEEDS = {1, 2, 3, 4, 6, 8, 12, 16, 24};
	private static final double[] WAITS = {1, 2, 3, 5, 8, 10, 15, 20};
	private static final double[] ANGLES = {0, 45, 90, 135, 180, -135, -90, -45};
	private static final double[] LAPS = {1, 2, 3, 4, 5, 10};
	private static final double[] LOOP_RADII = {3, 4, 5, 6, 8, 10};
	private static final double[] INTERVALS = {0, 2, 5, 10, 20, 30, 60};
	private static final Direction[] DIRECTIONS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP, Direction.DOWN};

	public RideWrenchItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		Level level = context.getLevel();
		Player player = context.getPlayer();
		BlockPos pos = context.getClickedPos();
		BlockState state = level.getBlockState(pos);
		if (level.isClientSide() || player == null) {
			return state.getBlock() instanceof TrackBlock || state.getBlock() instanceof RideActivatorBlock
					|| state.getBlock() instanceof com.jollyroger.darkride.block.AnimatedGateBlock || level.getBlockEntity(pos) instanceof SpeakerBlockEntity
					? InteractionResult.SUCCESS : InteractionResult.PASS;
		}
		boolean info = player.isSecondaryUseActive();

		if (state.getBlock() instanceof RideActivatorBlock) {
			BlockPos station = RideActivatorBlock.nearestStation(level, pos);
			tell(player, station == null ? "Ride Activator: no Station Block within 16 blocks"
					: "Ride Activator: starts the station at " + station.toShortString() + " on a redstone pulse");
			return InteractionResult.SUCCESS;
		}
		if (state.getBlock() instanceof com.jollyroger.darkride.block.AnimatedGateBlock) {
			var style = state.getValue(com.jollyroger.darkride.block.AnimatedGateBlock.STYLE);
			if (!info) {
				style = style.next();
				level.setBlock(pos, state.setValue(com.jollyroger.darkride.block.AnimatedGateBlock.STYLE, style), Block.UPDATE_ALL);
			}
			tell(player, "Animated Ride Gate: " + style.getSerializedName() + " style");
			return InteractionResult.SUCCESS;
		}
		if (level.getBlockEntity(pos) instanceof SpeakerBlockEntity speaker) {
			if (!info) {
				speaker.intervalSeconds = next(INTERVALS, speaker.intervalSeconds);
				speaker.changed();
			}
			tell(player, speaker.describe());
			return InteractionResult.SUCCESS;
		}
		if (!(state.getBlock() instanceof TrackBlock track) || !(level.getBlockEntity(pos) instanceof TrackBlockEntity be)) {
			return InteractionResult.PASS;
		}
		TrackKind kind = track.kind();
		if (!info) {
			switch (kind) {
				case DIRECTION -> {
					Direction cur = state.getValue(FacingTrackBlock.FACING);
					int i = indexOf(cur);
					Direction nd = DIRECTIONS[(i + 1) % DIRECTIONS.length];
					BlockState ns = state.setValue(FacingTrackBlock.FACING, nd);
					if (nd.getAxis().isHorizontal()) {
						ns = ns.setValue(TrackBlock.CONN, com.jollyroger.darkride.block.TrackConn.straight(nd));
					}
					level.setBlock(pos, ns, Block.UPDATE_ALL);
				}
				case TRACK, GRAVITY, TRIGGER -> {
					// Like rails: pick which two sides this block joins (straight or curve).
					if (com.jollyroger.darkride.block.Tracks.autoShaped(state)) {
						level.setBlock(pos, state.setValue(TrackBlock.CONN, state.getValue(TrackBlock.CONN).next()), Block.UPDATE_ALL);
					}
				}
				case EXIT -> be.returnCar = !be.returnCar;
				case LAP -> be.laps = (int) next(LAPS, be.laps);
				case SPEED, LIFT -> be.speed = next(SPEEDS, be.speed);
				case STOP -> be.waitSeconds = next(WAITS, be.waitSeconds);
				case ROTATION -> {
					be.rotateMode = "relative";
					be.rotateDegrees = next(ANGLES, be.rotateDegrees);
				}
				case STATION -> be.cartModel = CartModels.next(be.cartModel);
				case LOOP -> be.loopRadius = next(LOOP_RADII, be.loopRadius);
				default -> {
				}
			}
			be.changed();
		}
		tell(player, ((TrackBlockEntity) level.getBlockEntity(pos)).describe(kind));
		return InteractionResult.SUCCESS;
	}

	private static int indexOf(Direction d) {
		for (int i = 0; i < DIRECTIONS.length; i++) {
			if (DIRECTIONS[i] == d) {
				return i;
			}
		}
		return 0;
	}

	/** The value after `current` in the list (or the first one, if `current` isn't in it). */
	private static double next(double[] values, double current) {
		for (int i = 0; i < values.length; i++) {
			if (Math.abs(values[i] - current) < 1e-6) {
				return values[(i + 1) % values.length];
			}
		}
		return values[0];
	}

	private static void tell(Player player, String text) {
		player.sendOverlayMessage(Component.literal(text));
	}
}
