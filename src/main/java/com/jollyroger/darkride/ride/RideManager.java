package com.jollyroger.darkride.ride;

import com.jollyroger.darkride.ModItems;
import com.jollyroger.darkride.block.FacingTrackBlock;
import com.jollyroger.darkride.block.RideActivatorBlock;
import com.jollyroger.darkride.block.RideGateBlock;
import com.jollyroger.darkride.block.TrackBlock;
import com.jollyroger.darkride.block.TrackBlockEntity;
import com.jollyroger.darkride.block.TrackKind;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps track of every running ride car and moves them each server tick. */
public final class RideManager {
	private static final List<RideCar> CARS = new ArrayList<>();
	/** Tags of cars that exist right now; car entities without one are leftovers from a restart. */
	static final java.util.Set<String> LIVE_TAGS = new java.util.HashSet<>();
	private static final java.util.Map<java.util.UUID, Long> FINISHED_AT = new java.util.HashMap<>();
	private static final java.util.Map<java.util.UUID, Long> ON_STATION = new java.util.HashMap<>();
	private static final int MARKER_RADIUS = 12;
	private static int tickCount;

	private RideManager() {
	}

	public static void initialize() {
		ServerTickEvents.END_SERVER_TICK.register(RideManager::tick);
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> stopAll());
		// Cars don't survive a restart; clean up any leftover car entities when they load.
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.entityTags().contains(RideCar.CAR_TAG) || entity.entityTags().contains(RideCar.MODEL_TAG)) {
				boolean live = false;
				for (String tag : entity.entityTags()) {
					if (LIVE_TAGS.contains(tag)) {
						live = true;
						break;
					}
				}
				if (!live) {
					entity.discard();
				}
			}
		});
	}

	/** A player clicked a station: join a car that's boarding there, or start a new one. */
	public static void board(Level level, BlockPos station, Player player) {
		if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		if (carOf(serverPlayer) != null) {
			return;
		}
		for (RideCar car : CARS) {
			if (car.level == serverLevel && car.isBoardingAt(station) && car.addRider(serverPlayer)) {
				welcome(serverPlayer);
				return;
			}
		}
		RideCar car = callCar(serverLevel, station);
		if (car != null && car.addRider(serverPlayer)) {
			welcome(serverPlayer);
		}
	}

	private static void welcome(ServerPlayer player) {
		player.sendOverlayMessage(Component.literal("Keep your hands and feet inside the vehicle!"));
	}

	/** Brings an empty car to the station (or returns the one already waiting there). It waits up to 30s for riders. */
	public static RideCar callCar(ServerLevel level, BlockPos station) {
		for (RideCar car : CARS) {
			if (car.level == level && car.isBoardingAt(station)) {
				return car;
			}
		}
		if (!(level.getBlockEntity(station) instanceof TrackBlockEntity settings)) {
			return null;
		}
		BlockState state = level.getBlockState(station);
		Direction leave = state.hasProperty(FacingTrackBlock.FACING) ? state.getValue(FacingTrackBlock.FACING) : Direction.NORTH;
		RideCar car = new RideCar(level, station, settings, leave);
		if (car.finished()) {
			return null;
		}
		CARS.add(car);
		return car;
	}

	/**
	 * Ride Activator. If the player who stepped in (or anyone) is standing on the station, seat them and leave
	 * in a second. Otherwise just bring a car to the station; the Ride Gates open and riders board by stepping
	 * onto the station.
	 */
	public static void dispatch(ServerLevel level, BlockPos station, ServerPlayer stepper) {
		List<ServerPlayer> onStation = new ArrayList<>();
		for (ServerPlayer p : level.players()) {
			if (isOnStation(p, station) && p.getVehicle() == null && carOf(p) == null) {
				onStation.add(p);
			}
		}
		if (onStation.isEmpty()) {
			callCar(level, station);
			return;
		}
		for (ServerPlayer p : onStation) {
			board(level, station, p);
		}
		for (RideCar car : CARS) {
			if (car.level == level && car.station.equals(station)) {
				car.departSoon();
			}
		}
	}

	private static boolean isOnStation(ServerPlayer p, BlockPos station) {
		BlockPos at = p.blockPosition();
		return at.equals(station) || at.equals(station.above());
	}

	/** Opens or closes the Ride Gates around a station. */
	public static void setGates(ServerLevel level, BlockPos station, boolean open) {
		int r = RideActivatorBlock.SEARCH_RADIUS;
		for (BlockPos p : BlockPos.betweenClosed(station.offset(-r, -r, -r), station.offset(r, r, r))) {
			BlockState state = level.getBlockState(p);
			if (state.getBlock() instanceof RideGateBlock && state.getValue(RideGateBlock.OPEN) != open) {
				level.setBlock(p, state.setValue(RideGateBlock.OPEN, open), net.minecraft.world.level.block.Block.UPDATE_ALL);
			}
		}
	}

	/** True if this player's ride ended in the last 3 seconds (so an activator they're standing in doesn't restart it). */
	public static boolean justFinished(ServerPlayer player, long now) {
		Long t = FINISHED_AT.get(player.getUUID());
		return t != null && now - t < 60;
	}

	static void markFinished(ServerPlayer player) {
		FINISHED_AT.put(player.getUUID(), player.level().getGameTime());
	}

	public static RideCar carOf(ServerPlayer player) {
		for (RideCar car : CARS) {
			if (!car.finished() && car.hasRider(player)) {
				return car;
			}
		}
		return null;
	}

	public static int stopAll() {
		int n = CARS.size();
		for (RideCar car : CARS) {
			car.end();
		}
		CARS.clear();
		return n;
	}

	static String debugPos() {
		return CARS.isEmpty() ? "-" : CARS.get(0).position().toString();
	}

	public static int count() {
		return CARS.size();
	}

	private static void tick(MinecraftServer server) {
		for (RideCar car : List.copyOf(CARS)) {
			car.tick();
		}
		CARS.removeIf(RideCar::finished);

		// Anyone who steps onto a station while a car waits there gets on. Only stepping ON counts,
		// so riders who just got off at the station aren't put straight back on.
		for (RideCar car : List.copyOf(CARS)) {
			if (car.isBoarding() && !car.finished()) {
				long now = car.level.getGameTime();
				for (ServerPlayer p : car.level.players()) {
					if (!isOnStation(p, car.station)) {
						continue;
					}
					Long last = ON_STATION.put(p.getUUID(), now);
					boolean steppedOn = last == null || now - last > 5;
					if (steppedOn && p.getVehicle() == null && carOf(p) == null && !justFinished(p, now) && car.addRider(p)) {
						welcome(p);
					}
				}
			}
		}
		for (RideCar car : CARS) {
			for (ServerPlayer p : car.riders) {
				ON_STATION.put(p.getUUID(), car.level.getGameTime());
			}
		}

		if (++tickCount % 20 == 0) {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (player.getMainHandItem().is(ModItems.RIDE_WRENCH) || player.getOffhandItem().is(ModItems.RIDE_WRENCH)) {
					showMarkers(player);
				}
			}
		}
	}

	/** While holding the wrench, show the invisible ride blocks as floating icons (like barrier blocks). */
	private static void showMarkers(ServerPlayer player) {
		ServerLevel level = player.level();
		BlockPos center = player.blockPosition();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int x = -MARKER_RADIUS; x <= MARKER_RADIUS; x++) {
			for (int y = -MARKER_RADIUS; y <= MARKER_RADIUS; y++) {
				for (int z = -MARKER_RADIUS; z <= MARKER_RADIUS; z++) {
					p.set(center.getX() + x, center.getY() + y, center.getZ() + z);
					BlockState state = level.getBlockState(p);
					if (state.getBlock() instanceof RideActivatorBlock || state.getBlock() instanceof RideGateBlock) {
						level.sendParticles(player, new BlockParticleOption(ParticleTypes.BLOCK_MARKER, state), true, false,
								p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 1, 0, 0, 0, 0);
						continue;
					}
					if (!(state.getBlock() instanceof TrackBlock track) || track instanceof com.jollyroger.darkride.block.DecorTrackBlock) {
						continue;
					}
					double cx = p.getX() + 0.5, cy = p.getY() + 0.5, cz = p.getZ() + 0.5;
					level.sendParticles(player, new BlockParticleOption(ParticleTypes.BLOCK_MARKER, state), true, false,
							cx, cy, cz, 1, 0, 0, 0, 0);
					if (track.kind() == TrackKind.DIRECTION || track.kind() == TrackKind.STATION) {
						Direction d = state.getValue(FacingTrackBlock.FACING);
						for (int i = 1; i <= 3; i++) {
							double f = 0.2 * i;
							level.sendParticles(player, ParticleTypes.END_ROD, true, false,
									cx + d.getStepX() * f, cy + d.getStepY() * f, cz + d.getStepZ() * f, 1, 0, 0, 0, 0);
						}
					}
				}
			}
		}
	}
}
