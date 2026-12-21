package com.jollyroger.darkride.vehicle;

import com.jollyroger.darkride.DarkRide;
import com.jollyroger.darkride.ModItems;
import com.jollyroger.darkride.ride.Cmd;
import java.util.ArrayList;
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
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Dreamineer Team maintenance cart: a little utility vehicle you drive around the park.
 * Built from vanilla entities (an invisible armor stand you sit on, an item display showing the model, and an
 * interaction box you click), so it needs no client code and saves with the world.
 * Right-click to get in (W/S drive, A/D steer, jump honks, sneak gets out). Sneak + right-click opens the
 * 27-slot cargo bed. Sneak + punch picks the cart back up as an item, cargo included.
 */
public final class MaintenanceCart {
	public static final String BASE_TAG = "darkride_maint";
	public static final String MODEL_TAG = "darkride_maint_model";
	public static final String HITBOX_TAG = "darkride_maint_hitbox";
	private static final String MODEL_ID = "darkride:maintenance_cart";
	/** Model size: 1.6x, so the cart is about 1.6 blocks wide and 3.4 long, with the roof 2.3 blocks up. */
	private static final float SCALE = 1.6f;
	/** Seat height above the ground (where the driver sits). */
	private static final double SEAT = 0.85;
	private static final String SIZE_TAG = "darkride_maint_v2";
	private static final String TRANSFORM = "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],"
			+ "translation:[0f," + (float) -SEAT + "f,0f],scale:[" + SCALE + "f," + SCALE + "f," + SCALE + "f]}";
	private static final double MAX_SPEED = 0.42;
	private static final double MAX_REVERSE = 0.15;

	private static final Set<Entity> CARTS = new HashSet<>();
	private static final Map<UUID, Double> SPEED = new HashMap<>();
	private static final Map<UUID, Integer> HORN = new HashMap<>();
	private static final Map<UUID, Integer> SECOND_BEEP = new HashMap<>();
	private static final String HORN_SOUND = "playsound minecraft:block.note_block.didgeridoo neutral @a ~ ~ ~ 1 1.6";
	private static final Map<UUID, CargoContainer> OPEN = new HashMap<>();

	private MaintenanceCart() {
	}

	public static void initialize() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity.entityTags().contains(BASE_TAG)) {
				CARTS.add(entity);
			}
		});
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
			if (entity.entityTags().contains(BASE_TAG)) {
				CARTS.remove(entity);
				SPEED.remove(entity.getUUID());
				SECOND_BEEP.remove(entity.getUUID());
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(MaintenanceCart::tick);
		UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() || !(entity instanceof Interaction) || !entity.entityTags().contains(HITBOX_TAG)
					|| !(player instanceof ServerPlayer sp)) {
				return InteractionResult.PASS;
			}
			Entity base = entity.getVehicle();
			if (base == null) {
				return InteractionResult.PASS;
			}
			if (sp.isShiftKeyDown()) {
				openCargo(sp, base);
			} else if (sp.getVehicle() == null && riders(base) < 2) {
				sp.startRiding(base, true, true);
				sp.sendOverlayMessage(Component.literal(riders(base) == 1
						? "W/S drive · A/D steer · Jump honks · Sneak to get out" : "Riding along"));
			}
			return InteractionResult.SUCCESS;
		});
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() || !(entity instanceof Interaction) || !entity.entityTags().contains(HITBOX_TAG)) {
				return InteractionResult.PASS;
			}
			Entity base = entity.getVehicle();
			if (base != null && player.isShiftKeyDown() && riders(base) == 0) {
				ItemStack item = new ItemStack(ModItems.MAINTENANCE_CART);
				Display.ItemDisplay model = model(base);
				if (model != null) {
					ItemContainerContents cargo = model.getSlot(0).get().get(DataComponents.CONTAINER);
					if (cargo != null) {
						item.set(DataComponents.CONTAINER, cargo);
					}
				}
				OPEN.remove(base.getUUID());
				base.getPassengers().forEach(Entity::discard);
				base.discard();
				CARTS.remove(base);
				if (!player.getAbilities().instabuild || item.has(DataComponents.CONTAINER)) {
					player.getInventory().placeItemBackInInventory(item, net.minecraft.util.Prediction.SERVER_ONLY);
				}
			}
			return InteractionResult.SUCCESS;
		});
	}

	/** Carts placed before 0.8.1 were smaller: grow them to the new size. */
	private static void resize(Entity base) {
		base.addTag(SIZE_TAG);
		base.setPos(base.getX(), base.getY() - 0.55 + SEAT, base.getZ());
		for (Entity e : base.getPassengers()) {
			if (e.entityTags().contains(MODEL_TAG)) {
				Cmd.run((ServerLevel) base.level(), null, e.position(), "data merge entity " + e.getStringUUID() + " {" + TRANSFORM + "}");
			} else if (e.entityTags().contains(HITBOX_TAG)) {
				Cmd.run((ServerLevel) base.level(), null, e.position(), "data merge entity " + e.getStringUUID() + " {width:2.4f,height:1.6f}");
			}
		}
	}

	/** Puts a new cart in the world (from the item). */
	public static void spawn(ServerLevel level, Vec3 ground, float yaw, ItemContainerContents cargo) {
		UUID id = UUID.randomUUID();
		Vec3 p = ground.add(0, SEAT, 0);
		// The base is an empty item display: it sends its position every tick and glides between updates, so
		// driving looks smooth.
		Cmd.run(level, null, p, "summon minecraft:item_display " + p.x + " " + p.y + " " + p.z
				+ " {UUID:" + uuidNbt(id) + ",teleport_duration:1,Rotation:[" + yaw + "f,0f],"
				+ "Tags:[\"" + BASE_TAG + "\",\"" + SIZE_TAG + "\"],Passengers:["
				+ "{id:\"minecraft:item_display\",Tags:[\"" + MODEL_TAG + "\"],item_display:\"none\",teleport_duration:1,Rotation:[" + yaw + "f,0f],"
				+ "item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"" + MODEL_ID + "\"}},"
				+ TRANSFORM + "},"
				+ "{id:\"minecraft:interaction\",Tags:[\"" + HITBOX_TAG + "\"],width:2.4f,height:1.6f,response:1b}"
				+ "]}");
		Entity base = level.getEntity(id);
		if (base == null) {
			DarkRide.LOGGER.error("Could not spawn maintenance cart");
			return;
		}
		CARTS.add(base);
		Display.ItemDisplay model = model(base);
		if (model != null && cargo != null) {
			ItemStack shown = model.getSlot(0).get().copy();
			shown.set(DataComponents.CONTAINER, cargo);
			model.getSlot(0).set(shown);
		}
	}

	private static String uuidNbt(UUID u) {
		long m = u.getMostSignificantBits();
		long l = u.getLeastSignificantBits();
		return "[I;" + (int) (m >> 32) + "," + (int) m + "," + (int) (l >> 32) + "," + (int) l + "]";
	}

	private static Display.ItemDisplay model(Entity base) {
		for (Entity e : base.getPassengers()) {
			if (e instanceof Display.ItemDisplay d && e.entityTags().contains(MODEL_TAG)) {
				return d;
			}
		}
		return null;
	}

	private static int riders(Entity base) {
		int n = 0;
		for (Entity e : base.getPassengers()) {
			if (e instanceof ServerPlayer) {
				n++;
			}
		}
		return n;
	}

	private static ServerPlayer driver(Entity base) {
		for (Entity e : base.getPassengers()) {
			if (e instanceof ServerPlayer p) {
				return p;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ cargo

	private static final class CargoContainer extends SimpleContainer {
		private final Entity base;

		CargoContainer(Entity base) {
			super(27);
			this.base = base;
			Display.ItemDisplay model = model(base);
			ItemContainerContents cargo = model == null ? null : model.getSlot(0).get().get(DataComponents.CONTAINER);
			if (cargo != null) {
				NonNullList<ItemStack> list = NonNullList.withSize(27, ItemStack.EMPTY);
				cargo.copyInto(list);
				for (int i = 0; i < 27; i++) {
					setItem(i, list.get(i));
				}
			}
		}

		@Override
		public void setChanged() {
			super.setChanged();
			Display.ItemDisplay model = model(base);
			if (model == null) {
				return;
			}
			List<ItemStack> items = new ArrayList<>();
			for (int i = 0; i < getContainerSize(); i++) {
				items.add(getItem(i).copy());
			}
			ItemStack shown = model.getSlot(0).get().copy();
			shown.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
			model.getSlot(0).set(shown);
		}

		@Override
		public boolean stillValid(net.minecraft.world.entity.player.Player player) {
			return !base.isRemoved() && player.distanceToSqr(base) < 64;
		}
	}

	private static void openCargo(ServerPlayer player, Entity base) {
		CargoContainer cargo = OPEN.computeIfAbsent(base.getUUID(), k -> new CargoContainer(base));
		player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, cargo),
				Component.literal("Dreamineer Team Cargo")));
	}

	// ------------------------------------------------------------------ driving

	private static void tick(MinecraftServer server) {
		for (Entity base : List.copyOf(CARTS)) {
			if (base.isRemoved()) {
				CARTS.remove(base);
				continue;
			}
			drive(base);
		}
	}

	private static void drive(Entity base) {
		if (!base.entityTags().contains(SIZE_TAG)) {
			resize(base);
		}
		ServerLevel level = (ServerLevel) base.level();
		UUID id = base.getUUID();
		double speed = SPEED.getOrDefault(id, 0.0);
		float yaw = base.getYRot();
		ServerPlayer driver = driver(base);
		Input in = driver == null ? Input.EMPTY : driver.getLastClientInput();
		if (in.forward()) {
			speed = Math.min(MAX_SPEED, speed + 0.02);
		} else if (in.backward()) {
			speed = Math.max(-MAX_REVERSE, speed - 0.03);
		} else {
			speed *= 0.85;
			if (Math.abs(speed) < 0.005) {
				speed = 0;
			}
		}
		float turn = 0;
		if (in.left()) {
			turn -= 4;
		}
		if (in.right()) {
			turn += 4;
		}
		if (speed < 0) {
			turn = -turn;
		}
		yaw = Mth.wrapDegrees(yaw + turn * (float) Math.min(1, 0.3 + Math.abs(speed) * 3));
		int now = server(level);
		if (in.jump() && driver != null) {
			int last = HORN.getOrDefault(id, 0);
			if (now - last > 16) {
				// "beep beep": one honk now, the second a moment later
				HORN.put(id, now);
				SECOND_BEEP.put(id, now + 4);
				Cmd.run(level, null, base.position(), HORN_SOUND);
			}
		}
		Integer second = SECOND_BEEP.get(id);
		if (second != null && now >= second) {
			SECOND_BEEP.remove(id);
			Cmd.run(level, null, base.position(), HORN_SOUND);
		}

		Vec3 pos = base.position();
		double groundY = pos.y - SEAT;
		double rad = Math.toRadians(yaw);
		double nx = pos.x - Math.sin(rad) * speed;
		double nz = pos.z + Math.cos(rad) * speed;
		if (speed != 0) {
			if (free(level, nx, groundY, nz)) {
				pos = new Vec3(nx, pos.y, nz);
			} else if (free(level, nx, groundY + 1, nz) && free(level, pos.x, groundY + 1, pos.z)) {
				pos = new Vec3(nx, pos.y + 1, nz); // drive up a one-block step
			} else {
				speed = 0;
			}
		}
		// Fall onto the ground below (up to half a block per tick).
		double fall = 0;
		while (fall < 0.5 && free(level, pos.x, pos.y - SEAT - fall - 0.0625, pos.z)) {
			fall += 0.0625;
		}
		if (fall > 0) {
			pos = pos.add(0, -fall, 0);
		}
		SPEED.put(id, speed);
		if (!pos.equals(base.position())) {
			base.setPos(pos.x, pos.y, pos.z);
		}
		if (yaw != base.getYRot()) {
			base.setYRot(yaw);
			Display.ItemDisplay model = model(base);
			if (model != null) {
				model.setYRot(yaw);
			}
		}
	}

	private static int server(ServerLevel level) {
		return (int) level.getGameTime();
	}

	private static boolean free(ServerLevel level, double x, double groundY, double z) {
		AABB box = new AABB(x - 0.8, groundY + 0.01, z - 0.8, x + 0.8, groundY + 1.2, z + 0.8);
		return level.noCollision(box);
	}
}
