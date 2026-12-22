package com.jollyroger.darkride.vehicle;

import com.jollyroger.darkride.DarkRide;
import com.jollyroger.darkride.ModItems;
import com.jollyroger.darkride.ride.Cmd;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * An old-fashioned double-decker bus (dark green, yellow wheels) you drive around the park, with seats on both decks.
 * Like the maintenance cart it's made of vanilla entities: an item display base carrying the model, plus "anchor"
 * item displays that the bus keeps in place around itself each tick: one per seat (players ride those) and three
 * carrying click boxes along its length. The first seat is the driver's.
 * Right-click to get on (the first one on drives: W/S drive, A/D steer, jump rings the bell, sneak gets off).
 * Sneak + punch an empty bus to pick it up.
 */
public final class DoubleDeckerBus {
	public static final String BASE_TAG = "darkride_bus";
	private static final String MODEL_TAG = "darkride_bus_model";
	private static final String PART_TAG = "darkride_bus_part";
	private static final String HITBOX_TAG = "darkride_bus_hitbox";
	private static final String OF = "darkride_bus_of_";
	private static final String SLOT = "darkride_bus_slot_";
	private static final String MODEL_ID = "darkride:double_decker_bus";
	/** The model is drawn at a third of real size and shown at 3x; its ground line is 3.75 blocks below its centre. */
	private static final String TRANSFORM = "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
			+ "translation:[0f,3.75f,0f],scale:[3f,3f,3f]}";
	private static final double MAX_SPEED = 0.38;
	private static final double MAX_REVERSE = 0.12;
	/** Bus size: 2.9 wide, 8 long, 5 tall. */
	private static final double HALF_WIDTH = 1.4, HALF_LENGTH = 4.0, HEIGHT = 4.9;

	/** Seats as (right, up, forward) from the middle of the bus at ground level. Seat 0 is the driver's. */
	private static final double[][] SEATS;
	/** Click boxes along the bus, as forward offsets. */
	private static final double[] HITBOXES = {2.67, 0, -2.67};

	static {
		java.util.List<double[]> s = new java.util.ArrayList<>();
		s.add(new double[] {0.84, 0.85, 2.875});
		for (double fwd : new double[] {3.0, 1.5, 0.0}) {
			s.add(new double[] {-0.69, 0.85, fwd});
			s.add(new double[] {0.69, 0.85, fwd});
		}
		for (double fwd : new double[] {3.0, 1.375, -0.25, -1.875}) {
			s.add(new double[] {-0.69, 3.3, fwd});
			s.add(new double[] {0.69, 3.3, fwd});
		}
		SEATS = s.toArray(new double[0][]);
	}

	private static final int PARTS = SEATS.length + HITBOXES.length;

	private static final Set<Entity> BUSES = new HashSet<>();
	private static final Map<UUID, Double> SPEED = new HashMap<>();
	private static final Map<UUID, Entity[]> ANCHORS = new HashMap<>();
	private static final Map<UUID, Integer> SEEN = new HashMap<>();
	private static final Map<UUID, Integer> BELL = new HashMap<>();
	private static final Map<UUID, Integer> SECOND_DING = new HashMap<>();
	private static final String BELL_SOUND = "playsound minecraft:block.note_block.bell neutral @a ~ ~ ~ 1.2 1.2";

	private DoubleDeckerBus() {
	}

	public static void initialize() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.entityTags().contains(BASE_TAG)) {
				BUSES.add(entity);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (entity.entityTags().contains(BASE_TAG)) {
				UUID id = entity.getUUID();
				BUSES.remove(entity);
				SPEED.remove(id);
				ANCHORS.remove(id);
				SEEN.remove(id);
				SECOND_DING.remove(id);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(DoubleDeckerBus::tick);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() || !(entity instanceof Interaction) || !entity.entityTags().contains(HITBOX_TAG)
					|| !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			Entity base = baseOf((ServerLevel) level, entity);
			if (base == null || sp.getVehicle() != null) {
				return InteractionResult.SUCCESS;
			}
			Entity[] anchors = anchors(base);
			for (int i = 0; i < SEATS.length; i++) {
				Entity seat = anchors[i];
				if (seat != null && !seat.isRemoved() && seat.getPassengers().isEmpty()) {
					sp.startRiding(seat, true, true);
					sp.sendOverlayMessage(Component.literal(i == 0
							? "W/S drive · A/D steer · Jump rings the bell · Sneak to get off"
							: i <= 6 ? "Downstairs seat · Sneak to get off" : "Upstairs seat · Sneak to get off"));
					return InteractionResult.SUCCESS;
				}
			}
			sp.sendOverlayMessage(Component.literal("The bus is full."));
			return InteractionResult.SUCCESS;
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() || !(entity instanceof Interaction) || !entity.entityTags().contains(HITBOX_TAG)) {
				return InteractionResult.PASS;
			}
			Entity base = baseOf((ServerLevel) level, entity);
			if (base != null && player.isShiftKeyDown() && riders(base) == 0) {
				remove(base);
				if (!player.getAbilities().instabuild) {
					player.getInventory().placeItemBackInInventory(new ItemStack(ModItems.DOUBLE_DECKER_BUS),
							net.minecraft.util.Prediction.SERVER_ONLY);
				}
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** Puts a new bus in the world (from the item). */
	public static void spawn(ServerLevel level, Vec3 ground, float yaw) {
		UUID id = UUID.randomUUID();
		Cmd.run(level, null, ground, "summon minecraft:item_display " + ground.x + " " + ground.y + " " + ground.z
				+ " {UUID:" + uuidNbt(id) + ",teleport_duration:1,Rotation:[" + yaw + "f,0f],Tags:[\"" + BASE_TAG + "\"],Passengers:["
				+ "{id:\"minecraft:item_display\",Tags:[\"" + MODEL_TAG + "\"],item_display:\"none\",teleport_duration:1,"
				+ "Rotation:[" + yaw + "f,0f],view_range:3f,"
				+ "item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"" + MODEL_ID + "\"}},"
				+ TRANSFORM + "}]}");
		Entity base = level.getEntity(id);
		if (base == null) {
			DarkRide.LOGGER.error("Could not spawn double-decker bus");
			return;
		}
		BUSES.add(base);
		Entity[] anchors = new Entity[PARTS];
		for (int i = 0; i < PARTS; i++) {
			anchors[i] = spawnAnchor(level, base, i);
		}
		ANCHORS.put(id, anchors);
	}

	private static Entity spawnAnchor(ServerLevel level, Entity base, int slot) {
		UUID id = UUID.randomUUID();
		Vec3 p = anchorPos(base.position(), base.getYRot(), slot);
		String tags = "Tags:[\"" + PART_TAG + "\",\"" + OF + base.getStringUUID() + "\",\"" + SLOT + slot + "\"]";
		String passenger = slot < SEATS.length ? "" : ",Passengers:[{id:\"minecraft:interaction\",Tags:[\"" + HITBOX_TAG + "\",\""
				+ OF + base.getStringUUID() + "\"],width:2.9f,height:" + (float) HEIGHT + "f,response:1b}]";
		Cmd.run(level, null, p, "summon minecraft:item_display " + p.x + " " + p.y + " " + p.z
				+ " {UUID:" + uuidNbt(id) + ",teleport_duration:1,Rotation:[" + base.getYRot() + "f,0f]," + tags + passenger + "}");
		return level.getEntity(id);
	}

	private static Vec3 anchorPos(Vec3 base, float yaw, int slot) {
		double r = Math.toRadians(yaw);
		Vec3 fwd = new Vec3(-Math.sin(r), 0, Math.cos(r));
		Vec3 right = new Vec3(-Math.cos(r), 0, -Math.sin(r));
		if (slot < SEATS.length) {
			double[] s = SEATS[slot];
			return base.add(right.scale(s[0])).add(0, s[1], 0).add(fwd.scale(s[2]));
		}
		return base.add(fwd.scale(HITBOXES[slot - SEATS.length]));
	}

	private static Entity baseOf(ServerLevel level, Entity part) {
		for (String t : part.entityTags()) {
			if (t.startsWith(OF)) {
				try {
					return level.getEntity(UUID.fromString(t.substring(OF.length())));
				} catch (IllegalArgumentException e) {
					return null;
				}
			}
		}
		return null;
	}

	/** The bus's anchors by slot, found again after a reload; missing ones are put back once their chunk is loaded. */
	private static Entity[] anchors(Entity base) {
		ServerLevel level = (ServerLevel) base.level();
		Entity[] a = ANCHORS.computeIfAbsent(base.getUUID(), k -> new Entity[PARTS]);
		boolean missing = false;
		for (Entity e : a) {
			missing |= e == null || e.isRemoved();
		}
		if (!missing) {
			return a;
		}
		String of = OF + base.getStringUUID();
		for (Display.ItemDisplay e : level.getEntitiesOfClass(Display.ItemDisplay.class, base.getBoundingBox().inflate(8),
				d -> d.entityTags().contains(of) && d.entityTags().contains(PART_TAG))) {
			for (String t : e.entityTags()) {
				if (t.startsWith(SLOT)) {
					int i = Integer.parseInt(t.substring(SLOT.length()));
					if (i >= 0 && i < PARTS && (a[i] == null || a[i].isRemoved())) {
						a[i] = e;
					} else if (i >= 0 && i < PARTS && a[i] != e) {
						discardWithPassengers(e); // a duplicate
					}
				}
			}
		}
		int now = (int) level.getGameTime();
		int seen = SEEN.computeIfAbsent(base.getUUID(), k -> now);
		if (now - seen > 40) {
			for (int i = 0; i < PARTS; i++) {
				Vec3 p = anchorPos(base.position(), base.getYRot(), i);
				if ((a[i] == null || a[i].isRemoved()) && level.areEntitiesLoaded(ChunkPos.pack(BlockPos.containing(p)))) {
					a[i] = spawnAnchor(level, base, i);
				}
			}
		}
		return a;
	}

	private static void discardWithPassengers(Entity e) {
		for (Entity p : List.copyOf(e.getPassengers())) {
			if (p instanceof ServerPlayer) {
				p.stopRiding();
			} else {
				p.discard();
			}
		}
		e.discard();
	}

	private static void remove(Entity base) {
		for (Entity e : anchors(base)) {
			if (e != null) {
				discardWithPassengers(e);
			}
		}
		discardWithPassengers(base);
		BUSES.remove(base);
		ANCHORS.remove(base.getUUID());
	}

	private static int riders(Entity base) {
		int n = 0;
		for (Entity e : anchors(base)) {
			if (e != null) {
				for (Entity p : e.getPassengers()) {
					if (p instanceof ServerPlayer) {
						n++;
					}
				}
			}
		}
		return n;
	}

	private static String uuidNbt(UUID u) {
		long m = u.getMostSignificantBits();
		long l = u.getLeastSignificantBits();
		return "[I;" + (int) (m >> 32) + "," + (int) m + "," + (int) (l >> 32) + "," + (int) l + "]";
	}

	// ------------------------------------------------------------------ driving

	private static void tick(MinecraftServer server) {
		for (Entity base : List.copyOf(BUSES)) {
			if (base.isRemoved()) {
				BUSES.remove(base);
				continue;
			}
			drive(base);
		}
	}

	private static void drive(Entity base) {
		ServerLevel level = (ServerLevel) base.level();
		UUID id = base.getUUID();
		Entity[] anchors = anchors(base);
		ServerPlayer driver = null;
		if (anchors[0] != null) {
			for (Entity p : anchors[0].getPassengers()) {
				if (p instanceof ServerPlayer sp) {
					driver = sp;
				}
			}
		}
		double speed = SPEED.getOrDefault(id, 0.0);
		float yaw = base.getYRot();
		Input in = driver == null ? Input.EMPTY : driver.getLastClientInput();
		if (in.forward()) {
			speed = Math.min(MAX_SPEED, speed + 0.015);
		} else if (in.backward()) {
			speed = Math.max(-MAX_REVERSE, speed - 0.025);
		} else {
			speed *= 0.88;
			if (Math.abs(speed) < 0.005) {
				speed = 0;
			}
		}
		float turn = 0;
		if (in.left()) {
			turn -= 3;
		}
		if (in.right()) {
			turn += 3;
		}
		if (speed < 0) {
			turn = -turn;
		}
		float newYaw = Mth.wrapDegrees(yaw + turn * (float) Math.min(1, 0.2 + Math.abs(speed) * 3));
		int now = (int) level.getGameTime();
		if (in.jump() && driver != null && now - BELL.getOrDefault(id, -100) > 20) {
			// "ding ding": the conductor's bell
			BELL.put(id, now);
			SECOND_DING.put(id, now + 5);
			Cmd.run(level, null, base.position().add(0, 2, 0), BELL_SOUND);
		}
		Integer second = SECOND_DING.get(id);
		if (second != null && now >= second) {
			SECOND_DING.remove(id);
			Cmd.run(level, null, base.position().add(0, 2, 0), BELL_SOUND);
		}

		Vec3 pos = base.position();
		if (newYaw != yaw && !free(level, pos.x, pos.y, pos.z, newYaw)) {
			newYaw = yaw; // no room to swing round
		}
		double rad = Math.toRadians(newYaw);
		double nx = pos.x - Math.sin(rad) * speed;
		double nz = pos.z + Math.cos(rad) * speed;
		if (speed != 0) {
			if (free(level, nx, pos.y, nz, newYaw)) {
				pos = new Vec3(nx, pos.y, nz);
			} else if (free(level, nx, pos.y + 1, nz, newYaw) && free(level, pos.x, pos.y + 1, pos.z, newYaw)) {
				pos = new Vec3(nx, pos.y + 1, nz); // up a one-block step
			} else {
				speed = 0;
			}
		}
		double fall = 0;
		while (fall < 0.5 && free(level, pos.x, pos.y - fall - 0.0625, pos.z, newYaw)) {
			fall += 0.0625;
		}
		if (fall > 0) {
			pos = pos.add(0, -fall, 0);
		}
		SPEED.put(id, speed);
		boolean moved = !pos.equals(base.position()) || newYaw != yaw;
		if (!pos.equals(base.position())) {
			base.setPos(pos.x, pos.y, pos.z);
		}
		if (newYaw != yaw) {
			base.setYRot(newYaw);
			for (Entity e : base.getPassengers()) {
				e.setYRot(newYaw);
			}
		}
		for (int i = 0; i < PARTS; i++) {
			Entity a = anchors[i];
			if (a == null || a.isRemoved()) {
				continue;
			}
			Vec3 p = anchorPos(pos, newYaw, i);
			if (moved || a.position().distanceToSqr(p) > 1e-4) {
				a.setPos(p.x, p.y, p.z);
				a.setYRot(newYaw);
			}
		}
	}

	/** True if the bus fits here: three boxes along its length, from just above the ground to the roof. */
	private static boolean free(ServerLevel level, double x, double groundY, double z, float yaw) {
		double r = Math.toRadians(yaw);
		double fx = -Math.sin(r), fz = Math.cos(r);
		for (double d : new double[] {-(HALF_LENGTH - HALF_WIDTH), 0, HALF_LENGTH - HALF_WIDTH}) {
			double cx = x + fx * d, cz = z + fz * d;
			if (!level.noCollision(new AABB(cx - HALF_WIDTH, groundY + 0.01, cz - HALF_WIDTH, cx + HALF_WIDTH, groundY + HEIGHT, cz + HALF_WIDTH))) {
				return false;
			}
		}
		return true;
	}
}
