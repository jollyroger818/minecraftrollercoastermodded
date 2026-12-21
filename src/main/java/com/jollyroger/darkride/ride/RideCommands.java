package com.jollyroger.darkride.ride;

import com.jollyroger.darkride.block.SpeakerBlockEntity;
import com.jollyroger.darkride.block.TrackBlock;
import com.jollyroger.darkride.block.TrackBlockEntity;
import com.jollyroger.darkride.block.TrackKind;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.DoubleArgument;
import net.minecraft.commands.arguments.FloatArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

/**
 * /dreamineer commands.
 *
 *   /dreamineer set ...            change the ride block you're looking at
 *   /dreamineer setat <pos> ...    same, for a block at coordinates (handy in command blocks)
 *   /dreamineer car ...            control the car that @s is riding (use in trigger blocks)
 *   /dreamineer info | stop | leave
 */
public final class RideCommands {
	private static final SimpleCommandExceptionType NO_BLOCK = new SimpleCommandExceptionType(
			Component.literal("Look at a ride block or speaker (within 10 blocks), or use /dreamineer setat <x y z> ..."));
	private static final SimpleCommandExceptionType WRONG_BLOCK = new SimpleCommandExceptionType(
			Component.literal("That setting doesn't apply to this block."));
	private static final SimpleCommandExceptionType NO_STATION = new SimpleCommandExceptionType(
			Component.literal("There's no Station Block at those coordinates."));
	private static final SimpleCommandExceptionType NOT_TRACK = new SimpleCommandExceptionType(
			Component.literal("That's not a plain path block"));
	private static final SimpleCommandExceptionType NOT_RIDING = new SimpleCommandExceptionType(
			Component.literal("Not riding a ride car."));

	private RideCommands() {
	}

	public static void initialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			register(dispatcher, "dreamineer");
			register(dispatcher, "darkride"); // old name, still works
		});
	}

	@FunctionalInterface
	private interface PosGetter {
		BlockPos get(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException;
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(name);

		// Anyone can get off.
		root.then(Commands.literal("leave").executes(ctx -> {
			RideCar car = RideManager.carOf(ctx.getSource().getPlayerOrException());
			if (car == null) {
				throw NOT_RIDING.create();
			}
			car.end();
			return 1;
		}));

		// Control Panel buttons (anyone standing at the panel).
		var panelPos = Commands.argument("panel", BlockPosArgument.blockPos());
		for (String action : new String[] {"open", "cart", "cars", "dispatch", "power", "estop"}) {
			panelPos.then(Commands.literal(action).executes(ctx -> {
				String err = ControlPanel.press(ctx.getSource().getPlayerOrException(), BlockPosArgument.getBlockPos(ctx, "panel"), action);
				if (err != null) {
					ctx.getSource().sendFailure(Component.literal(err));
					return 0;
				}
				return 1;
			}));
		}
		root.then(Commands.literal("panel").then(panelPos));

		// Clear every car on rides near a spot: /dreamineer reset [pos]
		root.then(Commands.literal("reset").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.executes(ctx -> resetAt(ctx, BlockPos.containing(ctx.getSource().getPosition())))
				.then(Commands.argument("pos", BlockPosArgument.blockPos())
						.executes(ctx -> resetAt(ctx, BlockPosArgument.getBlockPos(ctx, "pos")))));

		// Board a station from a command block or button: /dreamineer board <station x y z> [players]
		root.then(Commands.literal("board").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.argument("station", BlockPosArgument.blockPos())
						.executes(ctx -> board(ctx, java.util.List.of(ctx.getSource().getPlayerOrException())))
						.then(Commands.argument("players", EntityArgument.players())
								.executes(ctx -> board(ctx, EntityArgument.getPlayers(ctx, "players"))))));

		// The Dreamineer Chest: a chest holding the wrench and every block in the mod.
		root.then(Commands.literal("kit").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.executes(ctx -> giveKit(java.util.List.of(ctx.getSource().getPlayerOrException())))
				.then(Commands.argument("players", EntityArgument.players())
						.executes(ctx -> giveKit(EntityArgument.getPlayers(ctx, "players")))));

		LiteralArgumentBuilder<CommandSourceStack> admin = Commands.literal("set");
		addSetters(admin, RideCommands::lookedAt);
		root.then(admin.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)));

		var setAt = Commands.argument("pos", BlockPosArgument.blockPos());
		addSetters(setAt, ctx -> BlockPosArgument.getLoadedBlockPos(ctx, "pos"));
		root.then(Commands.literal("setat").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).then(setAt));

		root.then(Commands.literal("info").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(ctx -> {
			BlockPos pos = lookedAt(ctx);
			BlockEntity be = ctx.getSource().getLevel().getBlockEntity(pos);
			String text = be instanceof SpeakerBlockEntity s ? s.describe()
					: ((TrackBlockEntity) be).describe(((TrackBlock) ctx.getSource().getLevel().getBlockState(pos).getBlock()).kind());
			ctx.getSource().sendSuccess(() -> Component.literal(text), false);
			return 1;
		}));

		root.then(Commands.literal("stop").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS)).executes(ctx -> {
			int n = RideManager.stopAll();
			ctx.getSource().sendSuccess(() -> Component.literal("Stopped " + n + " ride car(s)."), true);
			return n;
		}));

		// Control the car @s is riding. Meant for trigger blocks, e.g. "darkride car face 180 2".
		var car = Commands.literal("car").requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS));
		car.then(Commands.literal("speed").then(Commands.argument("blocksPerSecond", DoubleArgument.doubleArg(0, 40))
				.executes(ctx -> withCar(ctx, c -> c.setTargetSpeed(DoubleArgument.getDouble(ctx, "blocksPerSecond"))))));
		car.then(Commands.literal("pause").then(Commands.argument("seconds", DoubleArgument.doubleArg(0, 600))
				.executes(ctx -> withCar(ctx, c -> c.pause(DoubleArgument.getDouble(ctx, "seconds"))))));
		car.then(Commands.literal("face").then(Commands.argument("degrees", FloatArgument.floatArg(-360, 360))
				.then(Commands.argument("seconds", DoubleArgument.doubleArg(0, 60))
						.executes(ctx -> withCar(ctx, c -> c.face("relative", FloatArgument.getFloat(ctx, "degrees"), DoubleArgument.getDouble(ctx, "seconds"), null)))
						.then(Commands.literal("relative").executes(ctx -> withCar(ctx, c -> c.face("relative", FloatArgument.getFloat(ctx, "degrees"), DoubleArgument.getDouble(ctx, "seconds"), null))))
						.then(Commands.literal("absolute").executes(ctx -> withCar(ctx, c -> c.face("absolute", FloatArgument.getFloat(ctx, "degrees"), DoubleArgument.getDouble(ctx, "seconds"), null)))))));
		car.then(Commands.literal("look").then(Commands.argument("target", BlockPosArgument.blockPos())
				.then(Commands.argument("seconds", DoubleArgument.doubleArg(0, 60))
						.executes(ctx -> withCar(ctx, c -> c.face("look", 0, DoubleArgument.getDouble(ctx, "seconds"),
								net.minecraft.world.phys.Vec3.atCenterOf(BlockPosArgument.getBlockPos(ctx, "target"))))))));
		root.then(car);

		dispatcher.register(root);
	}

	private static int giveKit(java.util.Collection<ServerPlayer> players) {
		for (ServerPlayer p : players) {
			net.minecraft.world.item.ItemStack chest = com.jollyroger.darkride.DreamineerChest.create();
			// Adds to the inventory, or drops it at the player's feet if the inventory is full.
			p.getInventory().placeItemBackInInventory(chest, net.minecraft.util.Prediction.SERVER_ONLY);
		}
		return players.size();
	}

	private static int board(CommandContext<CommandSourceStack> ctx, java.util.Collection<ServerPlayer> players) throws CommandSyntaxException {
		ServerLevel level = ctx.getSource().getLevel();
		BlockPos station = BlockPosArgument.getLoadedBlockPos(ctx, "station");
		if (!(level.getBlockState(station).getBlock() instanceof TrackBlock track) || track.kind() != TrackKind.STATION) {
			throw NO_STATION.create();
		}
		for (ServerPlayer p : players) {
			RideManager.board(level, station, p);
		}
		return players.size();
	}

	private static int withCar(CommandContext<CommandSourceStack> ctx, Consumer<RideCar> action) throws CommandSyntaxException {
		Entity e = ctx.getSource().getEntity();
		if (!(e instanceof ServerPlayer player)) {
			throw NOT_RIDING.create();
		}
		RideCar car = RideManager.carOf(player);
		if (car == null) {
			throw NOT_RIDING.create();
		}
		action.accept(car);
		return 1;
	}

	private static <T extends ArgumentBuilder<CommandSourceStack, T>> void addSetters(T node, PosGetter pos) {
		node.then(Commands.literal("speed").then(Commands.argument("blocksPerSecond", DoubleArgument.doubleArg(0, 40))
				.executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.SPEED || kind == TrackKind.LIFT);
					be.speed = DoubleArgument.getDouble(ctx, "blocksPerSecond");
				}))));
		node.then(Commands.literal("wait").then(Commands.argument("seconds", DoubleArgument.doubleArg(0, 600))
				.executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STOP || kind == TrackKind.STATION);
					be.waitSeconds = DoubleArgument.getDouble(ctx, "seconds");
				}))));
		var rotateSecs = Commands.argument("seconds", DoubleArgument.doubleArg(0, 60));
		for (String mode : new String[] {"relative", "absolute"}) {
			rotateSecs.then(Commands.literal(mode).executes(ctx -> rotate(ctx, pos, mode)));
		}
		node.then(Commands.literal("rotate").then(Commands.argument("degrees", DoubleArgument.doubleArg(-360, 360))
				.then(rotateSecs.executes(ctx -> rotate(ctx, pos, "relative")))));
		node.then(Commands.literal("look").then(Commands.argument("target", BlockPosArgument.blockPos())
				.then(Commands.argument("seconds", DoubleArgument.doubleArg(0, 60))
						.executes(ctx -> track(ctx, pos, (be, kind) -> {
							require(kind == TrackKind.ROTATION);
							BlockPos target = BlockPosArgument.getBlockPos(ctx, "target");
							be.rotateMode = "look";
							be.lookX = target.getX();
							be.lookY = target.getY();
							be.lookZ = target.getZ();
							be.rotateSeconds = DoubleArgument.getDouble(ctx, "seconds");
						})))));
		node.then(Commands.literal("command").then(Commands.argument("command", StringArgument.greedyString())
				.executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.TRIGGER);
					be.command = StringArgument.getString(ctx, "command");
				}))));
		node.then(Commands.literal("cart").then(Commands.argument("model", IdentifierArgument.id())
				.executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STATION);
					be.cartModel = IdentifierArgument.getId(ctx, "model").toString();
				}))));
		node.then(Commands.literal("soundtrack")
				.then(Commands.literal("none").executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STATION);
					be.onboardSound = "";
				})))
				.then(Commands.argument("sound", IdentifierArgument.id()).executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STATION);
					be.onboardSound = IdentifierArgument.getId(ctx, "sound").toString();
				}))));
		node.then(Commands.literal("camera").then(Commands.argument("follow", BooleanArgument.bool())
				.executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STATION);
					be.cameraFollow = BooleanArgument.getBool(ctx, "follow");
				}))));
		var loopRadius = Commands.argument("radius", DoubleArgument.doubleArg(1.5, 32));
		loopRadius.executes(ctx -> track(ctx, pos, (be, kind) -> {
			require(kind == TrackKind.LOOP);
			be.loopRadius = DoubleArgument.getDouble(ctx, "radius");
		}));
		loopRadius.then(Commands.argument("shift", IntegerArgument.integer(-5, 5)).executes(ctx -> track(ctx, pos, (be, kind) -> {
			require(kind == TrackKind.LOOP);
			be.loopRadius = DoubleArgument.getDouble(ctx, "radius");
			be.loopShift = IntegerArgument.getInteger(ctx, "shift");
		})));
		node.then(Commands.literal("loop").then(loopRadius));
		node.then(Commands.literal("despawn")
				.then(Commands.literal("never").executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STATION);
					be.despawnSeconds = -1;
				})))
				.then(Commands.argument("seconds", DoubleArgument.doubleArg(0, 86400)).executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STATION);
					be.despawnSeconds = DoubleArgument.getDouble(ctx, "seconds");
				}))));
		node.then(Commands.literal("mode")
				.then(Commands.literal("load").executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STATION);
					be.unload = false;
				})))
				.then(Commands.literal("unload").executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STATION);
					be.unload = true;
				}))));
		node.then(Commands.literal("laps").then(Commands.argument("count", IntegerArgument.integer(1, 1000))
				.executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.LAP);
					be.laps = IntegerArgument.getInteger(ctx, "count");
				}))));
		node.then(Commands.literal("return").then(Commands.argument("toEntrance", BooleanArgument.bool())
				.executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.EXIT);
					be.returnCar = BooleanArgument.getBool(ctx, "toEntrance");
				}))));
		node.then(Commands.literal("cars").then(Commands.argument("count", IntegerArgument.integer(1, ControlPanel.MAX_CARS))
				.executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STATION);
					be.carts = IntegerArgument.getInteger(ctx, "count");
				}))));
		var shape = Commands.literal("shape");
		for (com.jollyroger.darkride.block.TrackConn c : com.jollyroger.darkride.block.TrackConn.values()) {
			shape.then(Commands.literal(c.getSerializedName()).executes(ctx -> {
				BlockPos p = pos.get(ctx);
				var level = ctx.getSource().getLevel();
				var state = level.getBlockState(p);
				if (!state.hasProperty(com.jollyroger.darkride.block.TrackBlock.CONN)) {
					throw NOT_TRACK.create();
				}
				level.setBlock(p, state.setValue(com.jollyroger.darkride.block.TrackBlock.CONN, c), net.minecraft.world.level.block.Block.UPDATE_ALL);
				ctx.getSource().sendSuccess(() -> Component.literal("Path block now joins " + c.getSerializedName().replace("_", " and ")), false);
				return 1;
			}));
		}
		node.then(shape);
		node.then(Commands.literal("seats").then(Commands.argument("count", IntegerArgument.integer(1, 8))
				.executes(ctx -> track(ctx, pos, (be, kind) -> {
					require(kind == TrackKind.STATION);
					be.seats = IntegerArgument.getInteger(ctx, "count");
				}))));

		// Speakers
		var volume = Commands.argument("volume", DoubleArgument.doubleArg(0, 10));
		var pitch = Commands.argument("pitch", DoubleArgument.doubleArg(0.5, 2));
		node.then(Commands.literal("sound").then(Commands.argument("sound", IdentifierArgument.id())
				.executes(ctx -> speaker(ctx, pos, s -> s.sound = IdentifierArgument.getId(ctx, "sound").toString()))
				.then(volume.executes(ctx -> speaker(ctx, pos, s -> {
							s.sound = IdentifierArgument.getId(ctx, "sound").toString();
							s.volume = DoubleArgument.getDouble(ctx, "volume");
						}))
						.then(pitch.executes(ctx -> speaker(ctx, pos, s -> {
							s.sound = IdentifierArgument.getId(ctx, "sound").toString();
							s.volume = DoubleArgument.getDouble(ctx, "volume");
							s.pitch = DoubleArgument.getDouble(ctx, "pitch");
						}))))));
		node.then(Commands.literal("interval").then(Commands.argument("seconds", DoubleArgument.doubleArg(0, 3600))
				.executes(ctx -> speaker(ctx, pos, s -> s.intervalSeconds = DoubleArgument.getDouble(ctx, "seconds")))));
		node.then(Commands.literal("range").then(Commands.argument("blocks", IntegerArgument.integer(1, 256))
				.executes(ctx -> speaker(ctx, pos, s -> s.range = IntegerArgument.getInteger(ctx, "blocks")))));
	}

	private static int rotate(CommandContext<CommandSourceStack> ctx, PosGetter pos, String mode) throws CommandSyntaxException {
		return track(ctx, pos, (be, kind) -> {
			require(kind == TrackKind.ROTATION);
			be.rotateMode = mode;
			be.rotateDegrees = DoubleArgument.getDouble(ctx, "degrees");
			be.rotateSeconds = DoubleArgument.getDouble(ctx, "seconds");
		});
	}

	private static int resetAt(CommandContext<CommandSourceStack> ctx, BlockPos at) {
		int n = com.jollyroger.darkride.block.RideResetBlock.resetRide(ctx.getSource().getLevel(), at);
		ctx.getSource().sendSuccess(() -> Component.literal("Ride reset: " + n + " car(s) cleared"), true);
		return n;
	}

	@FunctionalInterface
	private interface TrackEdit {
		void apply(TrackBlockEntity be, TrackKind kind) throws CommandSyntaxException;
	}

	private static void require(boolean ok) throws CommandSyntaxException {
		if (!ok) {
			throw WRONG_BLOCK.create();
		}
	}

	private static int track(CommandContext<CommandSourceStack> ctx, PosGetter pos, TrackEdit edit) throws CommandSyntaxException {
		ServerLevel level = ctx.getSource().getLevel();
		BlockPos p = pos.get(ctx);
		if (!(level.getBlockState(p).getBlock() instanceof TrackBlock track) || !(level.getBlockEntity(p) instanceof TrackBlockEntity be)) {
			throw NO_BLOCK.create();
		}
		edit.apply(be, track.kind());
		be.changed();
		ctx.getSource().sendSuccess(() -> Component.literal(be.describe(track.kind())), false);
		return 1;
	}

	private static int speaker(CommandContext<CommandSourceStack> ctx, PosGetter pos, Consumer<SpeakerBlockEntity> edit) throws CommandSyntaxException {
		BlockPos p = pos.get(ctx);
		if (!(ctx.getSource().getLevel().getBlockEntity(p) instanceof SpeakerBlockEntity s)) {
			throw WRONG_BLOCK.create();
		}
		edit.accept(s);
		s.changed();
		ctx.getSource().sendSuccess(() -> Component.literal(s.describe()), false);
		return 1;
	}

	/** Finds the ride block or speaker the player is looking at, ignoring that path blocks are invisible. */
	private static BlockPos lookedAt(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		Vec3 eye = player.getEyePosition();
		Vec3 dir = player.getLookAngle();
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (double d = 0; d <= 10; d += 0.05) {
			Vec3 v = eye.add(dir.scale(d));
			p.set(v.x, v.y, v.z);
			if (player.level().getBlockState(p).getBlock() instanceof TrackBlock
					|| player.level().getBlockEntity(p) instanceof SpeakerBlockEntity) {
				return p.immutable();
			}
			if (!player.level().getBlockState(p).isAir() && player.level().getBlockState(p).canOcclude()) {
				break;
			}
		}
		throw NO_BLOCK.create();
	}
}
