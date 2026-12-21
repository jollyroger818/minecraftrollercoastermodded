package com.jollyroger.darkride.block;

import com.jollyroger.darkride.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Settings stored in a ride path block. Every path block has all of them, but each kind
 * only uses the ones it needs. Saved with the world, and copied along with the block.
 */
public class TrackBlockEntity extends BlockEntity {
	public static final String DEFAULT_CART = "darkride:cart/shell_pod";

	/** Speed / lift blocks: blocks per second. */
	public double speed = 4.0;
	/** Stop blocks: seconds to wait. Stations: boarding time before departure. */
	public double waitSeconds = 3.0;
	/** Rotation blocks. */
	public double rotateDegrees = 90.0;
	public double rotateSeconds = 1.0;
	/** relative, absolute or look. */
	public String rotateMode = "relative";
	public int lookX, lookY, lookZ;
	/** Trigger blocks: commands, separated by " && ". */
	public String command = "";
	/** Stations: the cart model (an item model id) and an optional onboard soundtrack. */
	public String cartModel = DEFAULT_CART;
	public String onboardSound = "";
	public boolean cameraFollow = true;
	public int seats = 2;
	/** Stations: seconds a parked empty car waits before disappearing (-1 = never). */
	public double despawnSeconds = 30;
	/** Stations: true = unload only (riders get off, the empty car continues to the next station). */
	public boolean unload = false;
	/** Loop blocks: radius in blocks, and how many blocks sideways the exit is (+ right, - left). */
	public double loopRadius = 4;
	public int loopShift = 1;
	/** Exit stations: true = the empty car carries on round to the entrance station; false = it disappears. */
	public boolean returnCar = true;
	/** Lap counters: the car is removed the Nth time it passes. */
	public int laps = 3;
	/** Stations: how many cars run on this ride (set from a Control Panel). */
	public int carts = 1;
	/** Stations: ride shut off (paused) from a Control Panel. */
	public boolean paused = false;

	public TrackBlockEntity(BlockPos pos, BlockState state) {
		super(ModBlockEntities.TRACK, pos, state);
		if (state.getBlock() instanceof TrackBlock track && track.kind() == TrackKind.LIFT) {
			speed = 3.0;
		}
	}

	/** Train track: keeps the displays that draw this piece in place. Runs every couple of seconds. */
	public static void tickVisuals(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
			net.minecraft.world.level.block.state.BlockState state, TrackBlockEntity be) {
		if (level instanceof net.minecraft.server.level.ServerLevel server && (level.getGameTime() + pos.hashCode()) % 40 == 0) {
			TrainTrackVisuals.ensure(server, pos, state);
		}
	}

	@Override
	public void preRemoveSideEffects(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
		super.preRemoveSideEffects(pos, state);
		if (level instanceof net.minecraft.server.level.ServerLevel server && TrainTrackVisuals.isTrain(state)) {
			TrainTrackVisuals.remove(server, pos, state);
		}
	}

	public void changed() {
		setChanged();
	}

	@Override
	protected void saveAdditional(ValueOutput out) {
		super.saveAdditional(out);
		out.putDouble("speed", speed);
		out.putDouble("wait", waitSeconds);
		out.putDouble("rotate_degrees", rotateDegrees);
		out.putDouble("rotate_seconds", rotateSeconds);
		out.putString("rotate_mode", rotateMode);
		out.putInt("look_x", lookX);
		out.putInt("look_y", lookY);
		out.putInt("look_z", lookZ);
		out.putString("command", command);
		out.putString("cart", cartModel);
		out.putString("onboard_sound", onboardSound);
		out.putBoolean("camera_follow", cameraFollow);
		out.putInt("seats", seats);
		out.putDouble("despawn", despawnSeconds);
		out.putBoolean("unload", unload);
		out.putDouble("loop_radius", loopRadius);
		out.putInt("loop_shift", loopShift);
		out.putBoolean("return_car", returnCar);
		out.putInt("laps", laps);
		out.putInt("carts", carts);
		out.putBoolean("paused", paused);
	}

	@Override
	protected void loadAdditional(ValueInput in) {
		super.loadAdditional(in);
		speed = in.getDoubleOr("speed", speed);
		waitSeconds = in.getDoubleOr("wait", waitSeconds);
		rotateDegrees = in.getDoubleOr("rotate_degrees", rotateDegrees);
		rotateSeconds = in.getDoubleOr("rotate_seconds", rotateSeconds);
		rotateMode = in.getStringOr("rotate_mode", rotateMode);
		lookX = in.getIntOr("look_x", lookX);
		lookY = in.getIntOr("look_y", lookY);
		lookZ = in.getIntOr("look_z", lookZ);
		command = in.getStringOr("command", command);
		cartModel = in.getStringOr("cart", cartModel);
		onboardSound = in.getStringOr("onboard_sound", onboardSound);
		cameraFollow = in.getBooleanOr("camera_follow", cameraFollow);
		seats = in.getIntOr("seats", seats);
		despawnSeconds = in.getDoubleOr("despawn", despawnSeconds);
		unload = in.getBooleanOr("unload", unload);
		loopRadius = in.getDoubleOr("loop_radius", loopRadius);
		loopShift = in.getIntOr("loop_shift", loopShift);
		returnCar = in.getBooleanOr("return_car", returnCar);
		laps = in.getIntOr("laps", laps);
		carts = in.getIntOr("carts", carts);
		paused = in.getBooleanOr("paused", paused);
	}

	/** A one-line summary shown when you sneak-click with the wrench. */
	public String describe(TrackKind kind) {
		return switch (kind) {
			case TRACK -> "Path block (" + Tracks.connection(getBlockState()).getSerializedName().replace('_', '-') + ")";
			case LAP -> "Lap counter: the car is removed on pass " + laps;
			case DIRECTION -> "Direction block (points " + getBlockState().getValue(FacingTrackBlock.FACING).getName() + ")";
			case SPEED -> "Speed block: " + fmt(speed) + " blocks/sec";
			case LIFT -> "Lift block: climbs at " + fmt(speed) + " blocks/sec";
			case GRAVITY -> "Gravity block: coaster physics on";
			case EXIT -> returnCar ? "Exit station: riders get off, the empty car rolls back to the entrance"
					: "Exit station: riders get off and the car disappears";
			case LOOP -> "Loop block: radius " + fmt(loopRadius) + ", exits " + Math.abs(loopShift) + " block(s) to the "
					+ (loopShift >= 0 ? "right" : "left");
			case STOP -> "Stop block: waits " + fmt(waitSeconds) + "s";
			case ROTATION -> rotateMode.equals("look")
					? "Rotation block: look at " + lookX + " " + lookY + " " + lookZ + " over " + fmt(rotateSeconds) + "s"
					: "Rotation block: " + rotateMode + " " + fmt(rotateDegrees) + "° over " + fmt(rotateSeconds) + "s";
			case STATION -> (unload ? "Unload station (riders exit, car moves on)" : "Entrance station")
					+ ": cart " + cartModel + ", " + seats + " seats, boards for " + fmt(waitSeconds) + "s"
					+ ", empty car despawns " + (despawnSeconds < 0 ? "never" : "after " + fmt(despawnSeconds) + "s")
					+ (onboardSound.isEmpty() ? "" : ", soundtrack " + onboardSound)
					+ (cameraFollow ? "" : ", camera follow off")
					+ (carts > 1 ? ", " + carts + " cars" : "") + (paused ? ", SHUT OFF" : "");
			case TRIGGER -> command.isEmpty() ? "Trigger block: no command yet (/dreamineer set command ...)" : "Trigger block: " + command;
		};
	}

	public static String fmt(double v) {
		return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(Math.round(v * 100) / 100.0);
	}
}
