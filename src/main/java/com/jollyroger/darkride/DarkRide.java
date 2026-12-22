package com.jollyroger.darkride;

import com.jollyroger.darkride.ride.RideCommands;
import com.jollyroger.darkride.ride.RideManager;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Dreamineer Department: build roller coasters and dark rides out of invisible path blocks.
 *
 * Layout of the code (kept split so Minecraft updates touch as few files as possible):
 *  - block/  : the blocks (path blocks, speakers, walkways, escalators, decor track)
 *  - item/   : the Ride Wrench
 *  - ride/   : the ride engine (RideCar moves one car, RideManager ticks them, RideCommands = /dreamineer)
 */
public class DarkRide implements ModInitializer {
	public static final String MOD_ID = "darkride";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ModBlocks.initialize();
		ModBlockEntities.initialize();
		ModItems.initialize();
		RideManager.initialize();
		RideCommands.initialize();
		com.jollyroger.darkride.vehicle.MaintenanceCart.initialize();
		com.jollyroger.darkride.vehicle.DoubleDeckerBus.initialize();
		LOGGER.info("Dreamineer Department loaded");
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
