package com.jollyroger.darkride.ride;

import java.util.List;

/** The cart models that ship with the mod. Any other item model id works too, via /dreamineer set cart. */
public final class CartModels {
	public static final List<String> BUILT_IN = List.of(
			"darkride:cart/shell_pod",
			"darkride:cart/mine_train",
			"darkride:cart/coaster_car",
			"darkride:cart/steam_train",
			"darkride:cart/none");

	private CartModels() {
	}

	public static final String STEAM_TRAIN = "darkride:cart/steam_train";

	/** A model that runs ahead of the riders' car (the steam train's locomotive), or null. */
	public static String lead(String cart) {
		return cart.equals(STEAM_TRAIN) ? "darkride:cart/steam_locomotive" : null;
	}

	/** Blocks between the lead model and the riders' car. */
	public static double leadGap(String cart) {
		return 4.0 * TRAIN_SIZE;
	}

	/**
	 * How much bigger the steam train is drawn than its model (which is drawn at half size so it can be bigger than a
	 * normal model allows). Sized so its wheels sit on the rails of the five-block-wide train track.
	 */
	public static final float TRAIN_SIZE = 1.85f;

	public static float scale(String cart) {
		return cart.equals(STEAM_TRAIN) ? 2f * TRAIN_SIZE : 1f;
	}

	/** How much higher riders sit (the train coach has a raised floor). */
	public static double seatLift(String cart) {
		return cart.equals(STEAM_TRAIN) ? 1.11 : 0;
	}

	/** How far below the seat the model's base is drawn (the train's wheels sit on the rail tops). */
	public static double drop(String cart) {
		return cart.equals(STEAM_TRAIN) ? 0.69 + seatLift(cart) : 0.5;
	}

	public static String shortName(String id) {
		String n = id.substring(id.lastIndexOf('/') + 1);
		return n.replace('_', ' ');
	}

	public static String next(String current) {
		int i = BUILT_IN.indexOf(current);
		return BUILT_IN.get((i + 1) % BUILT_IN.size());
	}
}
