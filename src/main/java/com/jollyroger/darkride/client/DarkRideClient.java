package com.jollyroger.darkride.client;

import com.jollyroger.darkride.ride.RideCar;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;

/**
 * Client side: while you ride a car, turn your view with it every frame (like a boat does), instead of the server
 * snapping your camera 20 times a second. You can still look around freely; the car's turns are added on top.
 */
public class DarkRideClient implements ClientModInitializer {
	private static Entity lastVehicle;
	private static float lastYaw;
	private static float lastPitch;

	@Override
	public void onInitializeClient() {
		LevelRenderEvents.START_MAIN.register(context -> followCar());
	}

	private static void followCar() {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		Entity vehicle = player == null ? null : player.getVehicle();
		if (!(vehicle instanceof Display) || vehicle.getCustomName() == null
				|| !RideCar.CAMERA_NAME.equals(vehicle.getCustomName().getString())) {
			lastVehicle = null;
			return;
		}
		float pt = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		float yaw = vehicle.getViewYRot(pt);
		float pitch = vehicle.getViewXRot(pt);
		if (vehicle != lastVehicle) {
			lastVehicle = vehicle;
			lastYaw = yaw;
			lastPitch = pitch;
			return;
		}
		float dYaw = Mth.wrapDegrees(yaw - lastYaw);
		float dPitch = pitch - lastPitch;
		lastYaw = yaw;
		lastPitch = pitch;
		if (dYaw != 0) {
			player.setYRot(player.getYRot() + dYaw);
			player.yRotO += dYaw;
		}
		if (dPitch != 0) {
			float newPitch = Math.clamp(player.getXRot() + dPitch, -90f, 90f);
			player.xRotO += newPitch - player.getXRot();
			player.setXRot(newPitch);
		}
	}
}
