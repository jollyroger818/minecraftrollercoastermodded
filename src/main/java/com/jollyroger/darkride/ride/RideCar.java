package com.jollyroger.darkride.ride;

import com.jollyroger.darkride.DarkRide;
import com.jollyroger.darkride.block.FacingTrackBlock;
import com.jollyroger.darkride.block.TrackBlock;
import com.jollyroger.darkride.block.TrackBlockEntity;
import com.jollyroger.darkride.block.TrackKind;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * One ride car moving along the invisible path.
 *
 * The car is an invisible marker armor stand (riders sit on it) carrying an item_display that
 * shows the cart model. Both are vanilla entities, so the mod needs no rendering code.
 * Every tick the car moves from block center to block center along the path.
 */
public class RideCar {
	public static final String CAR_TAG = "darkride_car";
	public static final String MODEL_TAG = "darkride_model";

	/** Height of the seat above the bottom of the path block. */
	private static final double SEAT_HEIGHT = 0.6;
	/** How fast speed changes on speed blocks, in blocks/sec per tick (about 4 blocks/sec²). */
	private static final double ACCEL = 0.2;
	/** Gravity on slopes, blocks/sec per tick at a 45° slope. */
	private static final double GRAVITY = 0.6;
	private static final double MIN_GRAVITY_SPEED = 1.5;
	private static final double MAX_SPEED = 40;
	/** Degrees per tick the cart turns to follow the track at corners. */
	private static final float FOLLOW_TURN_RATE = 9f;

	final UUID id = UUID.randomUUID();
	final ServerLevel level;
	/** The station the car is parked at, or last left from. */
	BlockPos station;
	final String tag;
	private Entity vehicle;
	private Entity model;
	final List<ServerPlayer> riders = new ArrayList<>();
	/** Logs every block the car reaches (for testing). */
	public static boolean debug;
	int seats;

	// Path state: the car is between `from` and `to`, `t` of the way along.
	private BlockPos from;
	private BlockPos to;
	private double t;
	private final Deque<BlockPos> recent = new ArrayDeque<>();
	private int stepsTaken;

	// Motion
	private double speed;
	private double targetSpeed;
	private boolean gravity;
	private boolean onLift;
	private int waitTicks;
	private boolean boarding = true;
	private int boardTicks;
	/** How long a parked, empty car waits before it disappears. -1 = never. */
	private int despawnTicks;
	private int idleTicks;
	private boolean finished;
	private int liftSoundTimer;

	// Facing (independent of travel direction)
	private float yaw;
	private float pitch;
	private String rotateMode = "relative";
	private float rotateOffset;
	private Vec3 lookAt;
	private float turnRate = FOLLOW_TURN_RATE;
	private boolean rotating;
	private boolean cameraFollow;
	private String onboardSound = "";

	RideCar(ServerLevel level, BlockPos station, TrackBlockEntity settings, Direction leaveDirection) {
		this.level = level;
		this.station = station.immutable();
		this.tag = "darkride_" + id.toString().substring(0, 8);
		this.from = this.station;
		this.to = this.station;
		applyStation(settings);
		this.waitTicks = boardTicks;
		this.targetSpeed = 4;
		this.yaw = leaveDirection.toYRot();
		this.lastStep = leaveDirection.getUnitVec3i();
		RideManager.LIVE_TAGS.add(tag);
		spawnEntities(settings.cartModel);
		RideManager.setGates(level, this.station, true);
	}

	private net.minecraft.core.Vec3i lastStep;

	/** Takes seats, boarding time, despawn time, soundtrack and camera setting from a station. */
	private void applyStation(TrackBlockEntity settings) {
		this.seats = Math.max(1, settings.seats);
		this.boardTicks = (int) Math.round(settings.waitSeconds * 20);
		this.despawnTicks = settings.despawnSeconds < 0 ? -1 : (int) Math.round(settings.despawnSeconds * 20);
		this.cameraFollow = settings.cameraFollow;
		this.onboardSound = settings.onboardSound;
	}

	// ---------------------------------------------------------------- entities

	private void spawnEntities(String cartModel) {
		Vec3 p = seatPos(station);
		// Give both entities known UUIDs so we can find them right after the summon command.
		UUID vehicleId = UUID.randomUUID();
		UUID modelId = UUID.randomUUID();
		boolean hasModel = !cartModel.isEmpty() && !cartModel.equals("darkride:cart/none");
		String modelNbt = !hasModel ? "" :
				",Passengers:[{id:\"minecraft:item_display\",UUID:" + uuidNbt(modelId) + ",Tags:[\"" + MODEL_TAG + "\",\"" + tag + "\"],"
						+ "item_display:\"none\",teleport_duration:1,"
						+ "item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"" + cartModel + "\"}},"
						+ "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
						+ "translation:[0f,-0.5f,0f],scale:[1f,1f,1f]}}]";
		Cmd.run(level, null, p, "summon minecraft:armor_stand " + p.x + " " + p.y + " " + p.z
				+ " {UUID:" + uuidNbt(vehicleId) + ",Marker:1b,Invisible:1b,NoGravity:1b,Invulnerable:1b,Silent:1b,Tags:[\"" + CAR_TAG + "\",\"" + tag + "\"]"
				+ modelNbt + "}");
		vehicle = level.getEntity(vehicleId);
		model = hasModel ? level.getEntity(modelId) : null;
		if (vehicle == null) {
			DarkRide.LOGGER.error("Could not spawn ride car at {}", station);
			finished = true;
		}
		applyRotation();
	}

	private static String uuidNbt(UUID u) {
		long m = u.getMostSignificantBits();
		long l = u.getLeastSignificantBits();
		return "[I;" + (int) (m >> 32) + "," + (int) m + "," + (int) (l >> 32) + "," + (int) l + "]";
	}

	boolean addRider(ServerPlayer player) {
		if (!boarding || riders.size() >= seats || vehicle == null || riders.contains(player)) {
			return false;
		}
		if (riders.isEmpty()) {
			waitTicks = boardTicks; // boarding time starts when the first rider gets on
		}
		riders.add(player);
		player.startRiding(vehicle, true, true);
		if (!onboardSound.isEmpty()) {
			Cmd.run(level, player, player.position(), "playsound " + onboardSound + " record @s ~ ~ ~ 1 1 1");
		}
		return true;
	}

	/** Leave the station in one second (used by the Ride Activator). */
	void departSoon() {
		if (boarding) {
			waitTicks = Math.min(waitTicks, 20);
		}
	}

	boolean isBoarding() {
		return boarding;
	}

	boolean isBoardingAt(BlockPos pos) {
		return boarding && station.equals(pos) && riders.size() < seats;
	}

	boolean hasRider(ServerPlayer player) {
		return riders.contains(player);
	}

	boolean finished() {
		return finished;
	}

	// ---------------------------------------------------------------- control from commands

	public void setTargetSpeed(double blocksPerSecond) {
		gravity = false;
		onLift = false;
		targetSpeed = Math.clamp(blocksPerSecond, 0.0, MAX_SPEED);
	}

	public void pause(double seconds) {
		waitTicks = Math.max(waitTicks, (int) Math.round(seconds * 20));
	}

	public void face(String mode, float degrees, double seconds, Vec3 look) {
		rotateMode = mode;
		rotateOffset = degrees;
		lookAt = look;
		float delta = Math.abs(Mth.wrapDegrees(targetYaw() - yaw));
		turnRate = seconds <= 0 ? 360f : (float) Math.max(0.25, delta / (seconds * 20));
		rotating = true;
	}

	// ---------------------------------------------------------------- tick

	void tick() {
		if (finished) {
			return;
		}
		if (vehicle == null || vehicle.isRemoved()) {
			end();
			return;
		}
		keepRidersSeated();
		if (finished) {
			return;
		}

		if (boarding && riders.isEmpty()) {
			// A parked car waits at the station for riders, then disappears after the station's despawn time.
			if (despawnTicks >= 0 && ++idleTicks > despawnTicks) {
				end();
			}
			updateFacing();
			return;
		}
		if (waitTicks > 0) {
			waitTicks--;
			updateFacing();
			return;
		}
		if (boarding) {
			boarding = false;
			RideManager.setGates(level, station, false);
			BlockPos first = chooseNext(station, lastStep);
			if (first == null) {
				for (ServerPlayer p : riders) {
					p.sendOverlayMessage(Component.literal("No ride path leads out of this station."));
				}
				end();
				return;
			}
			to = first;
			t = 0;
			speed = 0;
		}

		updateSpeed();
		double dist = speed / 20.0;
		int guard = 0;
		while (dist > 1e-9 && !finished && !boarding && waitTicks == 0 && guard++ < 64) {
			double len = segmentLength();
			double remain = (1 - t) * len;
			if (dist < remain) {
				t += dist / len;
				dist = 0;
			} else {
				dist -= remain;
				t = 1;
				arrive();
			}
		}
		if (finished) {
			return;
		}
		moveEntities();
		updateFacing();
	}

	private void keepRidersSeated() {
		riders.removeIf(p -> {
			if (p.isRemoved() || p.hasDisconnected() || !p.isAlive() || p.level() != level || p.distanceToSqr(vehicle) > 16 * 16) {
				return true;
			}
			if (p.getVehicle() != vehicle) {
				// Lap bar is down: put them back in their seat.
				p.startRiding(vehicle, true, true);
			}
			return false;
		});

	}

	private void updateSpeed() {
		if (onLift) {
			speed = approach(speed, targetSpeed, ACCEL);
			if (++liftSoundTimer % 6 == 0) {
				Cmd.run(level, null, vehicle.position(), "playsound minecraft:block.chain.step block @a ~ ~ ~ 0.6 0.8");
			}
		} else if (gravity) {
			Vec3 d = segmentVector();
			double len = d.length();
			double slope = len == 0 ? 0 : d.y / len;
			speed += -slope * GRAVITY * 1.414;
			speed *= 0.998;
			speed = Math.clamp(speed, MIN_GRAVITY_SPEED, MAX_SPEED);
		} else {
			speed = approach(speed, targetSpeed, ACCEL);
		}
	}

	private static double approach(double v, double target, double step) {
		return v < target ? Math.min(target, v + step) : Math.max(target, v - step);
	}

	/** The car reached the center of block `to`. Apply that block, then pick the next one. */
	private void arrive() {
		BlockPos here = to;
		lastStep = new net.minecraft.core.Vec3i(here.getX() - from.getX(), here.getY() - from.getY(), here.getZ() - from.getZ());
		recent.addFirst(from);
		while (recent.size() > 3) {
			recent.removeLast();
		}
		from = here;
		t = 0;
		stepsTaken++;

		BlockState state = level.getBlockState(here);
		if (debug) {
			DarkRide.LOGGER.info("[ride {}] reached {} ({}) speed={} yaw={} gravity={} lift={}", tag, here.toShortString(),
					state.getBlock().getDescriptionId(), String.format("%.2f", speed), String.format("%.1f", yaw), gravity, onLift);
		}
		net.minecraft.core.Vec3i preferred = lastStep;
		if (state.getBlock() instanceof TrackBlock track && level.getBlockEntity(here) instanceof TrackBlockEntity be) {
			TrackKind kind = track.kind();
			switch (kind) {
				case SPEED -> setTargetSpeed(be.speed);
				case LIFT -> {
					onLift = true;
					targetSpeed = be.speed;
				}
				case GRAVITY -> {
					gravity = true;
					onLift = false;
					speed = Math.max(speed, MIN_GRAVITY_SPEED);
				}
				case STOP -> {
					waitTicks = (int) Math.round(be.waitSeconds * 20);
					speed = 0;
				}
				case ROTATION -> {
					Vec3 look = new Vec3(be.lookX + 0.5, be.lookY + 0.5, be.lookZ + 0.5);
					face(be.rotateMode, (float) be.rotateDegrees, be.rotateSeconds, look);
				}
				case TRIGGER -> {
					Entity as = firstRider();
					Cmd.run(level, as != null ? as : vehicle, net.minecraft.world.phys.Vec3.atCenterOf(here), be.command);
				}
				case DIRECTION -> preferred = state.getValue(FacingTrackBlock.FACING).getUnitVec3i();
				case STATION -> {
					if (stepsTaken > 1) {
						unloadRiders();
						if (!be.unload) {
							parkAt(here, state, be);
							return;
						}
						// Unload station: riders got off; the empty car rolls on to the next (boarding) station.
					}
				}
				default -> {
				}
			}
		}

		BlockPos next = chooseNext(here, preferred);
		if (next == null) {
			// End of the line.
			end();
			return;
		}
		to = next;
		if (onLift && to.getY() < from.getY()) {
			// Over the crest of the lift hill: let gravity take over.
			onLift = false;
			gravity = true;
		}
	}

	/**
	 * Picks the next path block among the 26 neighbours: keep going the same way if possible,
	 * then continue up/down slopes, then diagonals, then 90° turns. Never reverses.
	 */
	private BlockPos chooseNext(BlockPos here, net.minecraft.core.Vec3i pref) {
		double phx = pref.getX(), phz = pref.getZ();
		double hl = Math.sqrt(phx * phx + phz * phz);
		if (hl > 0) {
			phx /= hl;
			phz /= hl;
		}
		int py = Integer.signum(pref.getY());
		BlockPos best = null;
		double bestScore = -1e9;
		for (int dx = -1; dx <= 1; dx++) {
			for (int dy = -1; dy <= 1; dy++) {
				for (int dz = -1; dz <= 1; dz++) {
					if (dx == 0 && dy == 0 && dz == 0) {
						continue;
					}
					BlockPos c = here.offset(dx, dy, dz);
					if (recent.contains(c) || !(level.getBlockState(c).getBlock() instanceof TrackBlock)) {
						continue;
					}
					double ol = Math.sqrt(dx * dx + dz * dz);
					double dot = ol == 0 ? 0 : (dx * phx + dz * phz) / ol;
					if (hl > 0 && dot < -0.1) {
						continue; // never go backwards
					}
					double score = dot * 4 + dy * py * 1.0 - Math.abs(dy) * 0.5;
					if (hl == 0 && ol == 0) {
						score += 0.25; // vertical track keeps going vertical
					}
					if (score > bestScore) {
						bestScore = score;
						best = c;
					}
				}
			}
		}
		return best;
	}

	// ---------------------------------------------------------------- motion helpers

	private Vec3 segmentVector() {
		return new Vec3(to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ());
	}

	private double segmentLength() {
		double l = segmentVector().length();
		return l == 0 ? 1 : l;
	}

	private static Vec3 seatPos(BlockPos p) {
		return new Vec3(p.getX() + 0.5, p.getY() + SEAT_HEIGHT, p.getZ() + 0.5);
	}

	private void moveEntities() {
		Vec3 a = seatPos(from);
		Vec3 b = seatPos(to);
		Vec3 p = a.lerp(b, t);
		vehicle.setPos(p.x, p.y, p.z);
	}

	private float travelYaw() {
		Vec3 d = segmentVector();
		if (d.x == 0 && d.z == 0) {
			return yaw;
		}
		return (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
	}

	private float targetYaw() {
		return switch (rotateMode) {
			case "absolute" -> rotateOffset;
			case "look" -> {
				if (lookAt == null || vehicle == null) {
					yield yaw;
				}
				Vec3 d = lookAt.subtract(vehicle.position());
				yield (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
			}
			default -> travelYaw() + rotateOffset;
		};
	}

	private void updateFacing() {
		float target = targetYaw();
		float diff = Mth.wrapDegrees(target - yaw);
		float rate = rotating ? turnRate : FOLLOW_TURN_RATE;
		float step = Math.clamp(diff, -rate, rate);
		if (Math.abs(diff) < 0.01f) {
			step = diff;
			rotating = false;
		}
		yaw = Mth.wrapDegrees(yaw + step);

		Vec3 d = segmentVector();
		double h = Math.sqrt(d.x * d.x + d.z * d.z);
		float targetPitch = boarding ? 0 : (float) (-Mth.atan2(d.y, h == 0 ? 1e-6 : h) * Mth.RAD_TO_DEG);
		pitch += Math.clamp(targetPitch - pitch, -6f, 6f);

		applyRotation();
		if (cameraFollow && Math.abs(step) > 0.001f) {
			for (ServerPlayer p : riders) {
				p.forceSetRotation(step, true, 0, true);
			}
		}
	}

	private void applyRotation() {
		if (vehicle != null) {
			vehicle.setYRot(yaw);
		}
		if (model != null) {
			// Cart models are built facing north, so turn them around to face the way the car faces.
			model.setYRot(yaw + 180f);
			model.setXRot(-pitch);
		}
	}

	private Entity firstRider() {
		return riders.isEmpty() ? null : riders.get(0);
	}

	/** Riders get off here; their soundtrack stops. */
	private void unloadRiders() {
		for (ServerPlayer p : riders) {
			RideManager.markFinished(p);
			p.stopRiding();
			if (!onboardSound.isEmpty()) {
				Cmd.run(level, p, p.position(), "stopsound @s record " + onboardSound);
			}
		}
		riders.clear();
	}

	/** Stops at a boarding station and waits for the next riders. */
	private void parkAt(BlockPos here, BlockState state, TrackBlockEntity settings) {
		station = here.immutable();
		applyStation(settings);
		from = station;
		to = station;
		t = 0;
		speed = 0;
		gravity = false;
		onLift = false;
		rotateMode = "relative";
		rotateOffset = 0;
		rotating = false;
		recent.clear();
		stepsTaken = 0;
		idleTicks = 0;
		waitTicks = 0;
		boarding = true;
		if (state.hasProperty(FacingTrackBlock.FACING)) {
			lastStep = state.getValue(FacingTrackBlock.FACING).getUnitVec3i();
		}
		moveEntities();
		RideManager.setGates(level, station, true);
		if (debug) {
			DarkRide.LOGGER.info("[ride {}] parked at {}", tag, station.toShortString());
		}
	}

	/** Ends the ride: riders get off, the soundtrack stops, the car disappears. */
	void end() {
		if (finished) {
			return;
		}
		finished = true;
		RideManager.LIVE_TAGS.remove(tag);
		if (boarding) {
			RideManager.setGates(level, station, false);
		}
		if (debug) {
			DarkRide.LOGGER.info("[ride {}] ended at {}", tag, from.toShortString());
		}
		unloadRiders();
		if (model != null) {
			model.discard();
		}
		if (vehicle != null) {
			vehicle.ejectPassengers();
			vehicle.discard();
		}
	}

	public Vec3 position() {
		return vehicle != null ? vehicle.position() : net.minecraft.world.phys.Vec3.atCenterOf(station);
	}
}
