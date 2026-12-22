package com.jollyroger.darkride.ride;

import com.jollyroger.darkride.DarkRide;
import com.jollyroger.darkride.block.DecorTrackBlock;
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
	private static final float FOLLOW_TURN_RATE = 20f;
	/** Seat names the client reads: turn the rider's camera with the car, or not. */
	public static final String CAMERA_NAME = "darkride_cam";
	public static final String SEAT_NAME = "darkride_seat";

	final UUID id = UUID.randomUUID();
	final ServerLevel level;
	/** The station the car is parked at, or last left from. */
	BlockPos station;
	/** The station this car was first sent to (its ride). */
	final BlockPos home;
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
	private float sentTilt;

	// Vertical loop in progress
	private boolean looping;
	private double loopTheta;
	private double loopRadius;
	private int loopShift;
	private BlockPos loopCell;
	private Vec3 loopForward;
	private Vec3 loopSide;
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
		this.home = this.station;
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
		if (lead != null && !finished) {
			pullForward();
		}
		RideManager.setGates(level, this.station, true);
	}

	/** Set while the car moves without setting off any blocks (a train pulling up so its coach is at the station). */
	private boolean quiet;
	/** Train: the station or exit the locomotive passed; it's handled once the coach gets there. */
	private BlockPos pendingBlock;
	private BlockState pendingState;
	private double overrunLeft;

	/** Train: move the locomotive ahead along the track so the riders' coach sits at the station. */
	private void pullForward() {
		BlockPos first = chooseNext(station, lastStep);
		if (first == null) {
			return;
		}
		setNext(first);
		t = 0;
		quiet = true;
		double left = leadGap;
		while (left > 1e-6 && !finished) {
			double step = Math.min(0.25, left);
			advance(step);
			moveEntities();
			left -= step;
		}
		quiet = false;
		trail.clear();
		moveEntities();
		applyRotation();
	}

	/** Moves the car `dist` blocks along the path, arriving at blocks as it passes them. */
	private void advance(double dist) {
		int guard = 0;
		while (dist > 1e-9 && !finished && !looping && guard++ < 64) {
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
	}

	/** Train: the coach has reached the station or exit the locomotive passed earlier. */
	private void completePending() {
		BlockPos here = pendingBlock;
		BlockState st = pendingState;
		pendingBlock = null;
		pendingState = null;
		if (!(st.getBlock() instanceof TrackBlock track) || !(level.getBlockEntity(here) instanceof TrackBlockEntity be)) {
			return;
		}
		unloadRiders();
		if (track.kind() == TrackKind.EXIT) {
			if (!be.returnCar) {
				end();
			}
			return;
		}
		if (!be.unload) {
			parkAt(here, st, be);
		}
	}

	private net.minecraft.core.Vec3i lastStep;
	/** How many times this car has passed each Lap Counter. */
	private final java.util.Map<BlockPos, Integer> laps = new java.util.HashMap<>();

	/** Which way the car is heading, for keeping cars apart. */
	Vec3 heading() {
		Vec3 d = segmentVector();
		if (d.lengthSqr() < 1e-6) {
			d = new Vec3(lastStep.getX(), lastStep.getY(), lastStep.getZ());
		}
		return d.lengthSqr() < 1e-6 ? Vec3.ZERO : d.normalize();
	}

	/** Takes seats, boarding time, despawn time, soundtrack and camera setting from a station. */
	private void applyStation(TrackBlockEntity settings) {
		this.seats = Math.max(1, settings.seats);
		this.boardTicks = (int) Math.round(settings.waitSeconds * 20);
		this.despawnTicks = settings.despawnSeconds < 0 ? -1 : (int) Math.round(settings.despawnSeconds * 20);
		this.cameraFollow = settings.cameraFollow;
		if (vehicle != null) {
			vehicle.setCustomName(Component.literal(cameraFollow ? CAMERA_NAME : SEAT_NAME));
		}
		this.onboardSound = settings.onboardSound;
	}

	// ---------------------------------------------------------------- entities

	/** Train: the locomotive display that runs ahead, and the path it has travelled (for the coach to follow). */
	private Entity lead;
	private final Deque<Vec3> history = new ArrayDeque<>();
	private double leadGap;
	private float modelScale = 1f;
	private double seatLift;
	private double modelDrop = 0.5;
	private float coachYaw = Float.NaN;

	private void spawnEntities(String cartModel) {
		modelScale = CartModels.scale(cartModel);
		seatLift = CartModels.seatLift(cartModel);
		leadGap = CartModels.leadGap(cartModel);
		modelDrop = CartModels.drop(cartModel);
		String leadModel = CartModels.lead(cartModel);
		Vec3 p = seatPos(station);
		if (leadModel != null) {
			// The locomotive sits on the station; the riders' coach starts behind it.
			Vec3 back = new Vec3(-lastStep.getX(), 0, -lastStep.getZ());
			if (back.lengthSqr() > 0) {
				back = back.normalize();
			}
			for (double d = leadGap + 1; d > 0.01; d -= 0.25) {
				history.addLast(p.add(back.scale(d)));
			}
			history.addLast(p);
			UUID leadId = UUID.randomUUID();
			Cmd.run(level, null, p, "summon minecraft:item_display " + p.x + " " + p.y + " " + p.z
					+ " {UUID:" + uuidNbt(leadId) + ",Tags:[\"" + MODEL_TAG + "\",\"" + tag + "\"],item_display:\"none\",teleport_duration:2,"
					+ "item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"" + leadModel + "\"}},"
					+ "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
					+ "translation:[0f," + (float) -modelDrop + "f,0f],scale:[" + modelScale + "f," + modelScale + "f," + modelScale + "f]}}");
			lead = level.getEntity(leadId);
			p = coachPoint();
		}
		// Give both entities known UUIDs so we can find them right after the summon command.
		UUID vehicleId = UUID.randomUUID();
		UUID modelId = UUID.randomUUID();
		boolean hasModel = !cartModel.isEmpty() && !cartModel.equals("darkride:cart/none");
		String modelNbt = !hasModel ? "" :
				",Passengers:[{id:\"minecraft:item_display\",UUID:" + uuidNbt(modelId) + ",Tags:[\"" + MODEL_TAG + "\",\"" + tag + "\"],"
						+ "item_display:\"none\",teleport_duration:1,"
						+ "item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"" + cartModel + "\"}},"
						+ "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
						+ "translation:[0f," + (float) -modelDrop + "f,0f],scale:[" + modelScale + "f," + modelScale + "f," + modelScale + "f]}}]";
		// The seat is an empty item display: displays send their position every tick and glide between updates
		// (teleport_duration), so riders move smoothly. Its name tells the client mod whether to turn the camera with it.
		Cmd.run(level, null, p, "summon minecraft:item_display " + p.x + " " + p.y + " " + p.z
				+ " {UUID:" + uuidNbt(vehicleId) + ",teleport_duration:1,Tags:[\"" + CAR_TAG + "\",\"" + tag + "\"],"
				+ "CustomName:\"" + (cameraFollow ? CAMERA_NAME : SEAT_NAME) + "\""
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
		if (RideManager.isPaused(level, station)) {
			// Ride shut off from a Control Panel: everything holds where it is.
			updateFacing();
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
			RideManager.departed(this);
			if (lead != null) {
				// All aboard: steam whistle.
				Cmd.run(level, null, lead.position(), "playsound minecraft:item.goat_horn.sound.1 neutral @a ~ ~ ~ 2 1.5");
			}
			// a train is already pulled forward and on its way; anything else starts from the station
			boolean underway = !from.equals(to);
			BlockPos first = underway ? to : chooseNext(from, lastStep);
			if (first == null) {
				for (ServerPlayer p : riders) {
					p.sendOverlayMessage(Component.literal("No ride path leads out of this station."));
				}
				end();
				return;
			}
			if (!underway) {
				setNext(first);
				t = 0;
			}
			speed = 0;
		}

		if (!looping && RideManager.blocked(this)) {
			// Another car is just ahead: hold back until it moves on.
			speed = 0;
			updateFacing();
			return;
		}

		if (looping) {
			tickLoop();
			if (finished) {
				return;
			}
			moveEntities();
			updateFacing();
			return;
		}

		updateSpeed();
		if (pendingBlock != null) {
			// train pulling into a station: ease to a stop with the coach at the platform
			speed = Math.min(speed, Math.max(0.6, overrunLeft * 1.2));
		}
		double dist = speed / 20.0;
		if (pendingBlock != null) {
			dist = Math.min(dist, overrunLeft);
			overrunLeft -= dist;
		}
		int guard = 0;
		while (dist > 1e-9 && !finished && !boarding && !looping && waitTicks == 0 && guard++ < 64) {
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
		if (pendingBlock != null && overrunLeft <= 1e-6 && !finished) {
			completePending();
		}
		if (finished) {
			return;
		}
		moveEntities();
		updateFacing();
		steamEffects();
	}

	private int chuffTimer;

	/** Steam train: chuffs that speed up with the train, a hiss now and then, and smoke from the stack. */
	private void steamEffects() {
		if (lead == null || speed < 0.2) {
			return;
		}
		int interval = (int) Math.max(3, Math.round(30 / speed));
		if (++chuffTimer < interval) {
			return;
		}
		chuffTimer = 0;
		double r = Math.toRadians(yaw);
		Vec3 fwd = new Vec3(-Math.sin(r), 0, Math.cos(r));
		Vec3 stack = lead.position().add(fwd.scale(1.8 * CartModels.TRAIN_SIZE)).add(0, 2.95 * CartModels.TRAIN_SIZE - modelDrop, 0);
		Cmd.run(level, null, stack, "playsound minecraft:block.fire.extinguish neutral @a ~ ~ ~ 0.35 " + (1.4 + level.getRandom().nextFloat() * 0.3)
				+ " && particle minecraft:campfire_cosy_smoke ~ ~ ~ 0.1 0.2 0.1 0.01 2 force");
		if (level.getRandom().nextInt(12) == 0) {
			Cmd.run(level, null, lead.position(), "playsound minecraft:block.lava.extinguish neutral @a ~ ~ ~ 0.3 0.7");
		}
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
		if (to.equals(from) && (quiet || pendingBlock != null)) {
			return; // ran out of track while pulling forward: stay put
		}
		BlockPos here = to;
		lastStep = new net.minecraft.core.Vec3i(here.getX() - from.getX(), here.getY() - from.getY(), here.getZ() - from.getZ());
		recent.addFirst(from);
		while (recent.size() > 3) {
			recent.removeLast();
		}
		Curve came = curve(from, here);
		if (came != null) {
			// off the end of a big train curve: carry on the way the curve finished
			lastStep = came.reverse ? came.state.getValue(com.jollyroger.darkride.block.DecorTrackBlock.FACING).getOpposite().getUnitVec3i()
					: com.jollyroger.darkride.block.TrainTrackVisuals.curveSide(came.state).getUnitVec3i();
		}
		from = here;
		noCornerIn = false;
		t = 0;
		stepsTaken++;

		BlockState state = level.getBlockState(here);
		if (debug) {
			DarkRide.LOGGER.info("[ride {}] reached {} ({}) speed={} yaw={} gravity={} lift={}", tag, here.toShortString(),
					state.getBlock().getDescriptionId(), String.format("%.2f", speed), String.format("%.1f", yaw), gravity, onLift);
		}
		net.minecraft.core.Vec3i preferred = lastStep;
		Direction forced = null;
		if (!quiet && pendingBlock == null && lead != null && state.getBlock() instanceof TrackBlock tb
				&& (tb.kind() == TrackKind.EXIT || tb.kind() == TrackKind.STATION && stepsTaken > 1)) {
			// Train: the locomotive is at the station; carry on until the coach is there, then stop / unload.
			pendingBlock = here.immutable();
			pendingState = state;
			overrunLeft = leadGap;
			if (tb.kind() == TrackKind.STATION) {
				forced = state.getValue(FacingTrackBlock.FACING);
			}
		} else if (!quiet && pendingBlock == null && state.getBlock() instanceof TrackBlock track
				&& level.getBlockEntity(here) instanceof TrackBlockEntity be) {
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
				case DIRECTION -> {
					Direction f = state.getValue(FacingTrackBlock.FACING);
					preferred = f.getUnitVec3i();
					forced = f;
				}
				case LOOP -> {
					startLoop(here, be);
					if (looping) {
						to = here;
						return;
					}
				}
				case EXIT -> {
					// Exit station: riders get off. The empty car either rolls back round to the entrance or disappears.
					unloadRiders();
					if (!be.returnCar) {
						end();
						return;
					}
				}
				case LAP -> {
					int n = laps.merge(here.immutable(), 1, Integer::sum);
					if (n >= Math.max(1, be.laps)) {
						end();
						return;
					}
				}
				case STATION -> {
					if (stepsTaken > 1) {
						unloadRiders();
						if (!be.unload) {
							parkAt(here, state, be);
							return;
						}
						// Unload station: riders got off; the empty car rolls on to the next (boarding) station.
						forced = state.getValue(FacingTrackBlock.FACING);
					}
				}
				default -> {
				}
			}
		}

		BlockPos next = forced != null && forced.getAxis().isHorizontal() ? railNeighbour(here, forced) : null;
		if (next == null) {
			next = chooseNext(here, preferred);
		}
		if (next == null) {
			if (quiet || pendingBlock != null) {
				to = here; // pulling forward and the track ends: stop here
				t = 0;
				return;
			}
			// End of the line.
			end();
			return;
		}
		setNext(next);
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
		BlockPos big = curveNext(here, pref);
		if (big != null) {
			return big;
		}
		BlockPos rail = railNext(here, pref);
		if (rail != null) {
			return rail;
		}
		return looseNext(here, pref);
	}

	/**
	 * Rail rules: each path block joins exactly two sides (its straight or curve shape), so the car
	 * leaves through the side it didn't come in from and never hops onto track running beside it.
	 */
	private BlockPos railNext(BlockPos here, net.minecraft.core.Vec3i pref) {
		BlockState state = level.getBlockState(here);
		if (!(state.getBlock() instanceof TrackBlock)) {
			return null;
		}
		if (pref.getX() == 0 && pref.getZ() == 0) {
			return null; // climbing straight up or down: no rail shape applies
		}
		Direction travel = Math.abs(pref.getX()) >= Math.abs(pref.getZ())
				? (pref.getX() > 0 ? Direction.EAST : Direction.WEST)
				: (pref.getZ() > 0 ? Direction.SOUTH : Direction.NORTH);
		com.jollyroger.darkride.block.TrackConn conn = com.jollyroger.darkride.block.Tracks.connection(state);
		Direction exit;
		if (conn.has(travel.getOpposite())) {
			exit = conn.a == travel.getOpposite() ? conn.b : conn.a;
		} else if (conn.has(travel)) {
			exit = travel;
		} else {
			return lenientNext(here, travel);
		}
		BlockPos next = railNeighbour(here, exit);
		return next != null ? next : lenientNext(here, travel);
	}

	/**
	 * This block's shape doesn't lead anywhere (e.g. it was placed by /fill or a building tool and never shaped):
	 * go straight on if there's track, else turn onto track that points back at us or has a loose end.
	 * Track that's already joined up on both sides (a parallel line) is never jumped onto.
	 */
	private BlockPos lenientNext(BlockPos here, Direction travel) {
		BlockPos ahead = railNeighbour(here, travel);
		if (ahead != null) {
			return ahead;
		}
		Direction[] sides = {travel.getClockWise(), travel.getCounterClockWise()};
		for (Direction side : sides) {
			BlockPos n = railNeighbour(here, side);
			if (n != null && com.jollyroger.darkride.block.Tracks.connection(level.getBlockState(n)).has(side.getOpposite())) {
				return n;
			}
		}
		for (Direction side : sides) {
			BlockPos n = railNeighbour(here, side);
			if (n != null && !com.jollyroger.darkride.block.Tracks.fullyConnected(level, n, level.getBlockState(n))) {
				return n;
			}
		}
		return null;
	}

	/** The next path block out of side `exit`: level, one up or one down. */
	private BlockPos railNeighbour(BlockPos here, Direction exit) {
		Direction up = com.jollyroger.darkride.block.Tracks.ascending(level.getBlockState(here));
		boolean preferUp = exit == up || lastStep.getY() > 0;
		BlockPos side = here.relative(exit);
		BlockPos[] order = preferUp
				? new BlockPos[] {side.above(), side, side.below()}
				: lastStep.getY() < 0 ? new BlockPos[] {side.below(), side, side.above()} : new BlockPos[] {side, side.above(), side.below()};
		for (BlockPos c : order) {
			if (!recent.contains(c) && level.getBlockState(c).getBlock() instanceof TrackBlock) {
				return c;
			}
		}
		return null;
	}

	/** Old free-form search, used only where rail rules find nothing (vertical track, track ends). Only straight on or up/down. */
	private BlockPos looseNext(BlockPos here, net.minecraft.core.Vec3i pref) {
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
					if (hl > 0 && dot < 0.5 && ol > 0) {
						continue; // never go backwards or jump sideways onto other track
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

	// ---------------------------------------------------------------- big train curves

	/** A big train curve between two path blocks: the curve block and the block past its end. */
	private record Curve(BlockPos pos, BlockState state, boolean reverse) {
	}

	private BlockPos curveA, curveB;
	private Curve curveCached;

	/** The big train curve that joins a and b, or null if they aren't the two ends of one. */
	private Curve curve(BlockPos a, BlockPos b) {
		if (a == null || b == null || a.equals(b) || a.distManhattan(b) < 4) {
			return null;
		}
		if (a.equals(curveA) && b.equals(curveB)) {
			return curveCached;
		}
		Curve c = null;
		BlockState sa = level.getBlockState(a), sb = level.getBlockState(b);
		if (com.jollyroger.darkride.block.TrainTrackVisuals.isCurve(sa) && com.jollyroger.darkride.block.TrainTrackVisuals.curveEnd(a, sa).equals(b)) {
			c = new Curve(a.immutable(), sa, false);
		} else if (com.jollyroger.darkride.block.TrainTrackVisuals.isCurve(sb) && com.jollyroger.darkride.block.TrainTrackVisuals.curveEnd(b, sb).equals(a)) {
			c = new Curve(b.immutable(), sb, true);
		}
		curveA = a.immutable();
		curveB = b.immutable();
		curveCached = c;
		return c;
	}

	/**
	 * Big train curves: from a curve block heading into it, the next path block is the one past the curve's end;
	 * heading back into a curve's end block (with no track straight on), it's the curve block.
	 */
	private BlockPos curveNext(BlockPos here, net.minecraft.core.Vec3i pref) {
		if (pref.getX() == 0 && pref.getZ() == 0) {
			return null;
		}
		Direction travel = Math.abs(pref.getX()) >= Math.abs(pref.getZ())
				? (pref.getX() > 0 ? Direction.EAST : Direction.WEST)
				: (pref.getZ() > 0 ? Direction.SOUTH : Direction.NORTH);
		BlockState st = level.getBlockState(here);
		if (com.jollyroger.darkride.block.TrainTrackVisuals.isCurve(st) && travel == st.getValue(com.jollyroger.darkride.block.DecorTrackBlock.FACING)) {
			BlockPos end = com.jollyroger.darkride.block.TrainTrackVisuals.curveEnd(here, st);
			return !recent.contains(end) && level.getBlockState(end).getBlock() instanceof TrackBlock ? end : null;
		}
		BlockPos ahead = here.relative(travel);
		for (BlockPos c : new BlockPos[] {ahead, ahead.above(), ahead.below()}) {
			if (level.getBlockState(c).getBlock() instanceof TrackBlock) {
				return null; // track carries straight on: not a curve's end
			}
		}
		Direction side = travel.getOpposite();
		for (Direction f : new Direction[] {side.getClockWise(), side.getCounterClockWise()}) {
			BlockPos b = here.relative(f, -6).relative(side, -7);
			BlockState bs = level.getBlockState(b);
			if (com.jollyroger.darkride.block.TrainTrackVisuals.isCurve(bs) && bs.getValue(com.jollyroger.darkride.block.DecorTrackBlock.FACING) == f
					&& com.jollyroger.darkride.block.TrainTrackVisuals.curveSide(bs) == side && !recent.contains(b)) {
				return b;
			}
		}
		return null;
	}

	// ---------------------------------------------------------------- motion helpers

	private Vec3 segmentVector() {
		return new Vec3(to.getX() - from.getX(), to.getY() - from.getY(), to.getZ() - from.getZ());
	}

	private double segmentLength() {
		if (curve(from, to) != null) {
			return com.jollyroger.darkride.block.TrainTrackVisuals.curveLength();
		}
		double l = segmentVector().length();
		return l == 0 ? 1 : l;
	}

	/** Where the seat is when the car is at the center of a path block. Sloped track lifts it half a block. */
	private Vec3 seatPos(BlockPos p) {
		double lift = TrackBlock.isSlope(level.getBlockState(p)) ? 0.5 : 0;
		return new Vec3(p.getX() + 0.5, p.getY() + SEAT_HEIGHT + lift + seatLift, p.getZ() + 0.5);
	}

	/** Recent path positions. Averaging them rounds off corners and turns stair-step diagonals into smooth lines. */
	private final Deque<Vec3> trail = new ArrayDeque<>();
	private static final int TRAIL = 3;

	private void moveEntities() {
		if (looping) {
			Vec3 p = loopSeat(loopTheta);
			resetTrail(p);
			vehicle.setPos(p.x, p.y, p.z);
			if (lead != null) {
				lead.setPos(p.x, p.y, p.z);
			}
			return;
		}
		Vec3 raw = pathPoint();
		trail.addLast(raw);
		while (trail.size() > TRAIL) {
			trail.removeFirst();
		}
		double x = 0, y = 0, z = 0;
		for (Vec3 v : trail) {
			x += v.x;
			y += v.y;
			z += v.z;
		}
		int n = trail.size();
		Vec3 head = new Vec3(x / n, y / n, z / n);
		if (lead == null) {
			vehicle.setPos(head.x, head.y, head.z);
			return;
		}
		lead.setPos(head.x, head.y, head.z);
		if (history.isEmpty() || history.peekLast().distanceToSqr(head) > 0.0025) {
			history.addLast(head);
		}
		Vec3 coach = coachPoint();
		// trim history we no longer need
		double total = 0;
		Vec3 prev = null;
		int keep = 0;
		for (java.util.Iterator<Vec3> it = history.descendingIterator(); it.hasNext(); ) {
			Vec3 v = it.next();
			if (prev != null) {
				total += prev.distanceTo(v);
			}
			prev = v;
			keep++;
			if (total > leadGap + 2) {
				break;
			}
		}
		while (history.size() > keep + 1) {
			history.removeFirst();
		}
		Vec3 d = head.subtract(coach);
		if (d.x * d.x + d.z * d.z > 1e-4) {
			coachYaw = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
		}
		vehicle.setPos(coach.x, coach.y, coach.z);
	}

	/** The point leadGap blocks back along the path the locomotive has taken. */
	private Vec3 coachPoint() {
		double need = leadGap;
		Vec3 prev = null;
		for (java.util.Iterator<Vec3> it = history.descendingIterator(); it.hasNext(); ) {
			Vec3 v = it.next();
			if (prev != null) {
				double seg = prev.distanceTo(v);
				if (seg >= need) {
					return prev.lerp(v, need / seg);
				}
				need -= seg;
			}
			prev = v;
		}
		return prev != null ? prev : position();
	}

	private void resetTrail(Vec3 p) {
		trail.clear();
		trail.addLast(p);
	}

	/** Direction of travel, averaged over the last few ticks so zig-zag diagonals don't make the cart wobble. */
	private Vec3 smoothedDirection() {
		if (trail.size() >= 2) {
			Vec3 d = trail.peekLast().subtract(trail.peekFirst());
			if (d.x * d.x + d.z * d.z > 0.04 || Math.abs(d.y) > 0.2) {
				return d;
			}
		}
		return seatPos(to).subtract(seatPos(from));
	}

	private float travelYaw() {
		Vec3 d = smoothedDirection();
		if (Math.abs(d.x) < 1e-6 && Math.abs(d.z) < 1e-6) {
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

		if (looping) {
			pitch = (float) (-loopTheta * Mth.RAD_TO_DEG);
		} else {
			Vec3 d = smoothedDirection();
			double h = Math.sqrt(d.x * d.x + d.z * d.z);
			float targetPitch = boarding || d.lengthSqr() == 0 ? 0 : (float) (-Mth.atan2(d.y, h == 0 ? 1e-6 : h) * Mth.RAD_TO_DEG);
			pitch += Math.clamp(Mth.wrapDegrees(targetPitch - pitch), -8f, 8f);
		}

		applyRotation();
	}

	// ---------------------------------------------------------------- smooth path through corners

	/** The block after `to`, guessed ahead of time so corners can be rounded off before the car gets there. */
	private BlockPos after;
	/** Just came out of a loop: there's no corner to round at the start of this block. */
	private boolean noCornerIn;

	/** The block after `after`, for spotting stair-step diagonals. */
	private BlockPos after2;

	private void setNext(BlockPos next) {
		to = next;
		after = null;
		after2 = null;
		if (next == null || next.equals(from)) {
			return;
		}
		after = predict(from, next);
		if (after != null) {
			after2 = predict(next, after);
		}
	}

	/** Guesses where the car goes after `next` when it came from `prev` (no side effects). */
	private BlockPos predict(BlockPos prev, BlockPos next) {
		BlockState st = level.getBlockState(next);
		if (st.getBlock() instanceof TrackBlock tb && tb.kind() == TrackKind.DIRECTION
				&& st.getValue(FacingTrackBlock.FACING).getAxis().isHorizontal()) {
			return railNeighbour(next, st.getValue(FacingTrackBlock.FACING));
		}
		recent.addFirst(prev);
		boolean addedFrom = !prev.equals(from);
		if (addedFrom) {
			recent.addFirst(from);
		}
		try {
			return chooseNext(next, new net.minecraft.core.Vec3i(next.getX() - prev.getX(), next.getY() - prev.getY(), next.getZ() - prev.getZ()));
		} finally {
			recent.removeFirst();
			if (addedFrom) {
				recent.removeFirst();
			}
		}
	}

	/**
	 * Where the seat is now. Instead of running centre to centre with a sharp turn in each corner block, the car
	 * follows a curve from the middle of the block edge it came in by to the middle of the edge it leaves by.
	 * On stair-step diagonals (left, right, left...) it runs straight from edge middle to edge middle, which is a
	 * straight diagonal line.
	 */
	private Vec3 pathPoint() {
		Vec3 b = seatPos(from), c = seatPos(to);
		if (from.equals(to)) {
			return b;
		}
		Curve big = curve(from, to);
		if (big != null) {
			double len = com.jollyroger.darkride.block.TrainTrackVisuals.curveLength();
			return com.jollyroger.darkride.block.TrainTrackVisuals.curvePoint(big.pos, big.state, big.reverse ? (1 - t) * len : t * len).add(0, SEAT_HEIGHT + seatLift, 0);
		}
		if (t < 0.5) {
			BlockPos a = recent.peekFirst();
			if (a != null && !noCornerIn && turn(a, from, to) != 0) {
				Vec3 p0 = seatPos(a).lerp(b, 0.5), p2 = b.lerp(c, 0.5);
				boolean zig = after != null && turn(from, to, after) == -turn(a, from, to);
				BlockPos a2 = recent.size() > 1 ? java.util.List.copyOf(recent).get(1) : null;
				zig |= a2 != null && turn(a2, a, from) == -turn(a, from, to);
				return zig ? p0.lerp(p2, 0.5 + t) : bezier(p0, b, p2, 0.5 + t);
			}
		} else if (after != null && turn(from, to, after) != 0) {
			Vec3 p0 = b.lerp(c, 0.5), p2 = c.lerp(seatPos(after), 0.5);
			BlockPos a = recent.peekFirst();
			boolean zig = after2 != null && turn(to, after, after2) == -turn(from, to, after);
			zig |= a != null && !noCornerIn && turn(a, from, to) == -turn(from, to, after);
			return zig ? p0.lerp(p2, t - 0.5) : bezier(p0, c, p2, t - 0.5);
		}
		return b.lerp(c, t);
	}

	/** 0 if a, b, c run straight (or aren't one flat step each); +1 / -1 for a left / right 90-degree turn at b. */
	private static int turn(BlockPos a, BlockPos b, BlockPos c) {
		int x1 = b.getX() - a.getX(), z1 = b.getZ() - a.getZ(), x2 = c.getX() - b.getX(), z2 = c.getZ() - b.getZ();
		if (x1 * x1 + z1 * z1 != 1 || x2 * x2 + z2 * z2 != 1) {
			return 0;
		}
		return Integer.signum(x1 * z2 - z1 * x2);
	}

	private static Vec3 bezier(Vec3 p0, Vec3 p1, Vec3 p2, double u) {
		double v = 1 - u;
		return p0.scale(v * v).add(p1.scale(2 * v * u)).add(p2.scale(u * u));
	}

	private void applyRotation() {
		float bodyYaw = lead != null && !Float.isNaN(coachYaw) ? coachYaw : yaw;
		if (vehicle != null) {
			vehicle.setYRot(bodyYaw);
			vehicle.setXRot(Math.clamp(pitch, -89f, 89f));
		}
		if (lead != null) {
			lead.setYRot(yaw);
		}
		if (model != null) {
			model.setYRot(bodyYaw);
			// Tilt (hills and loops) goes through the display's transformation, which allows going upside down.
			float tilt = pitch;
			if (Math.abs(Mth.wrapDegrees(tilt - sentTilt)) > 0.5f) {
				sentTilt = tilt;
				double a = Math.toRadians(tilt);
				float qx = (float) Math.sin(a / 2), qw = (float) Math.cos(a / 2);
				double pivot = modelDrop;
				float ty = (float) (-pivot * Math.cos(a)), tz = (float) (-pivot * Math.sin(a));
				String nbt = " {start_interpolation:0,interpolation_duration:1,transformation:{left_rotation:[" + qx + "f,0f,0f," + qw
						+ "f],right_rotation:[0f,0f,0f,1f],translation:[0f," + ty + "f," + tz + "f],scale:[" + modelScale + "f," + modelScale + "f," + modelScale + "f]}}";
				Cmd.run(level, null, model.position(), "data merge entity " + model.getUUID() + nbt);
				if (lead != null) {
					Cmd.run(level, null, lead.position(), "data merge entity " + lead.getUUID() + nbt);
				}
			}
		}
	}

	// ---------------------------------------------------------------- loops

	/** Seat position partway round the loop (theta 0..2π). */
	private Vec3 loopSeat(double theta) {
		double r = loopRadius;
		Vec3 base = new Vec3(loopCell.getX() + 0.5, loopCell.getY(), loopCell.getZ() + 0.5);
		Vec3 up = new Vec3(0, 1, 0);
		Vec3 track = base.add(loopForward.scale(r * Math.sin(theta)))
				.add(up.scale(r * (1 - Math.cos(theta))))
				.add(loopSide.scale(loopShift * theta / (2 * Math.PI)));
		Vec3 inward = loopForward.scale(-Math.sin(theta)).add(up.scale(Math.cos(theta)));
		return track.add(inward.scale(SEAT_HEIGHT));
	}

	private void startLoop(BlockPos here, TrackBlockEntity be) {
		double fx = lastStep.getX(), fz = lastStep.getZ();
		double l = Math.sqrt(fx * fx + fz * fz);
		if (l == 0) {
			return;
		}
		loopForward = new Vec3(fx / l, 0, fz / l);
		loopSide = new Vec3(-loopForward.z, 0, loopForward.x); // to the right of travel
		loopRadius = Math.max(1.5, be.loopRadius);
		loopShift = be.loopShift;
		loopCell = here.immutable();
		loopTheta = 0;
		looping = true;
	}

	/** Advances the loop; when it's done, carries on from the block beside the loop entrance. */
	private void tickLoop() {
		if (gravity) {
			speed += -Math.sin(loopTheta) * GRAVITY * 1.414;
			speed = Math.clamp(speed * 0.998, MIN_GRAVITY_SPEED, MAX_SPEED);
		} else {
			speed = approach(speed, targetSpeed, ACCEL);
		}
		loopTheta += (speed / 20.0) / loopRadius;
		if (loopTheta < 2 * Math.PI) {
			return;
		}
		looping = false;
		BlockPos exit = loopCell.offset((int) Math.round(loopSide.x * loopShift), 0, (int) Math.round(loopSide.z * loopShift));
		recent.addFirst(loopCell);
		noCornerIn = true;
		from = exit;
		to = exit;
		t = 0;
		BlockPos next = chooseNext(exit, lastStep);
		if (next == null) {
			end();
			return;
		}
		setNext(next);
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
		if (lead == null) {
			from = station;
			to = station;
			t = 0;
		}
		speed = 0;
		gravity = false;
		onLift = false;
		rotateMode = "relative";
		rotateOffset = 0;
		rotating = false;
		recent.clear();
		laps.clear();
		stepsTaken = 0;
		idleTicks = 0;
		waitTicks = 0;
		boarding = true;
		if (lead == null && state.hasProperty(FacingTrackBlock.FACING)) {
			lastStep = state.getValue(FacingTrackBlock.FACING).getUnitVec3i();
			yaw = state.getValue(FacingTrackBlock.FACING).toYRot();
		}
		trail.clear();
		moveEntities();
		RideManager.setGates(level, station, true);
		if (lead != null) {
			Cmd.run(level, null, lead.position(), "playsound minecraft:block.bell.use neutral @a ~ ~ ~ 1 1.2");
		}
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
		if (lead != null) {
			lead.discard();
		}
		if (vehicle != null) {
			vehicle.ejectPassengers();
			vehicle.discard();
		}
	}

	/** Swaps the cart model on a running car (Control Panel). "none" takes effect on the next car. */
	void setCartModel(String cartModel) {
		if (model == null || model.isRemoved() || cartModel.isEmpty() || cartModel.equals("darkride:cart/none")) {
			return;
		}
		Cmd.run(level, null, model.position(), "data merge entity " + model.getStringUUID()
				+ " {item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"" + cartModel + "\"}}}");
	}

		String debugState() {
		Vec3 p = position();
		return String.format("pos=(%.2f, %.2f, %.2f) yaw=%.1f pitch=%.1f", p.x, p.y, p.z, yaw, pitch);
	}

	public Vec3 position() {
		return vehicle != null ? vehicle.position() : net.minecraft.world.phys.Vec3.atCenterOf(station);
	}
}
