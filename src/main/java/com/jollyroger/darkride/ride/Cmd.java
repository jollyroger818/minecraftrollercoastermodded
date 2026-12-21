package com.jollyroger.darkride.ride;

import com.jollyroger.darkride.DarkRide;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Runs vanilla commands from the mod. Using commands keeps the mod's Minecraft-specific code small. */
public final class Cmd {
	private Cmd() {
	}

	/**
	 * Runs one or more commands (separated by " && ") at a position, optionally as an entity (@s).
	 * Output is hidden so chat doesn't fill up.
	 */
	public static void run(ServerLevel level, Entity as, Vec3 at, String commands) {
		if (commands == null || commands.isBlank()) {
			return;
		}
		CommandSourceStack source = level.getServer().createCommandSourceStack()
				.withLevel(level)
				.withPosition(at);
		if (!RideCar.debug) {
			source = source.withSuppressedOutput();
		}
		if (as != null) {
			source = source.withEntity(as);
		}
		for (String command : commands.split("&&")) {
			String c = command.trim();
			if (c.startsWith("/")) {
				c = c.substring(1);
			}
			if (!c.isEmpty()) {
				try {
					level.getServer().getCommands().performPrefixedCommand(source, c);
				} catch (Exception e) {
					DarkRide.LOGGER.warn("Ride command failed: {}", c, e);
				}
			}
		}
	}
}
