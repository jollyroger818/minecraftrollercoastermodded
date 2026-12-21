package com.jollyroger.darkride.ride;

import com.jollyroger.darkride.block.ControlPanelBlock;
import com.jollyroger.darkride.block.RideActivatorBlock;
import com.jollyroger.darkride.block.TrackBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** The Control Panel's buttons. They show up in chat; clicking one runs /dreamineer panel ... */
public final class ControlPanel {
	public static final int MAX_CARS = 6;

	private ControlPanel() {
	}

	public static void show(ServerPlayer player, BlockPos panel) {
		ServerLevel level = player.level();
		BlockPos station = RideActivatorBlock.nearestStation(level, panel);
		if (station == null || !(level.getBlockEntity(station) instanceof TrackBlockEntity be)) {
			player.sendSystemMessage(Component.literal("Control Panel: no Entrance Station within 16 blocks.").withStyle(ChatFormatting.RED));
			return;
		}
		int running = RideManager.carsOn(level, station);
		MutableComponent msg = Component.literal("\n").append(Component.literal("━━ Ride Control Panel ━━").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
				.append(Component.literal("\nStation " + station.toShortString() + " · " + (be.paused ? "SHUT OFF" : "running")
						+ " · " + running + " car" + (running == 1 ? "" : "s") + " out").withStyle(be.paused ? ChatFormatting.RED : ChatFormatting.GREEN))
				.append("\n")
				.append(button(panel, "cart", "Cart: " + CartModels.shortName(be.cartModel), ChatFormatting.AQUA, "Switch to the next cart model (hold the Ride Wrench)"))
				.append(" ")
				.append(button(panel, "cars", "Cars: " + be.carts, ChatFormatting.AQUA, "How many cars run on the ride, 1-" + MAX_CARS + " (hold the Ride Wrench)"))
				.append("\n")
				.append(button(panel, "dispatch", "▶ Dispatch", ChatFormatting.GREEN, "Bring a car / send riders on the station off"))
				.append(" ")
				.append(be.paused
						? button(panel, "power", "⏻ Turn on", ChatFormatting.GREEN, "Resume the ride where it stopped")
						: button(panel, "power", "⏸ Shut off", ChatFormatting.YELLOW, "Pause every car where it is"))
				.append(" ")
				.append(button(panel, "estop", "⚠ EMERGENCY STOP", ChatFormatting.RED, "Remove every car on the ride right now"));
		player.sendSystemMessage(msg);
	}

	private static MutableComponent button(BlockPos panel, String action, String label, ChatFormatting color, String hover) {
		String cmd = "/dreamineer panel " + panel.getX() + " " + panel.getY() + " " + panel.getZ() + " " + action;
		return Component.literal("[" + label + "]").withStyle(s -> s.withColor(color).withBold(true)
				.withClickEvent(new ClickEvent.RunCommand(cmd))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover))));
	}

	/** Runs a panel button. Returns an error message, or null. */
	public static String press(ServerPlayer player, BlockPos panel, String action) {
		ServerLevel level = player.level();
		if (!(level.getBlockState(panel).getBlock() instanceof ControlPanelBlock)) {
			return "There's no Control Panel there.";
		}
		if (player.position().distanceTo(net.minecraft.world.phys.Vec3.atCenterOf(panel)) > 8) {
			return "Stand next to the Control Panel to use it.";
		}
		BlockPos station = RideActivatorBlock.nearestStation(level, panel);
		if (station == null || !(level.getBlockEntity(station) instanceof TrackBlockEntity be)) {
			return "No Entrance Station within 16 blocks of the panel.";
		}
		boolean wrench = player.getMainHandItem().is(com.jollyroger.darkride.ModItems.RIDE_WRENCH)
				|| player.getOffhandItem().is(com.jollyroger.darkride.ModItems.RIDE_WRENCH);
		if ((action.equals("cart") || action.equals("cars")) && !wrench) {
			return "Hold the Ride Wrench to change the ride's settings.";
		}
		switch (action) {
			case "cart" -> {
				be.cartModel = CartModels.next(be.cartModel);
				RideManager.setCartModel(level, station, be.cartModel);
			}
			case "cars" -> be.carts = be.carts % MAX_CARS + 1;
			case "dispatch" -> RideManager.dispatch(level, station, player);
			case "power" -> be.paused = !be.paused;
			case "open" -> {
			}
			case "estop" -> {
				int n = RideManager.reset(level, panel, station);
				player.sendOverlayMessage(Component.literal("EMERGENCY STOP: " + n + " car" + (n == 1 ? "" : "s") + " removed").withStyle(ChatFormatting.RED));
			}
			default -> {
				return "Unknown button.";
			}
		}
		be.changed();
		level.playSound(null, panel, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6f, action.equals("estop") ? 0.5f : 1.2f);
		show(player, panel);
		return null;
	}
}
