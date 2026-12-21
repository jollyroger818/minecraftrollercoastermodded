package com.jollyroger.darkride.ride;

import java.util.List;

/** The cart models that ship with the mod. Any other item model id works too, via /darkride set cart. */
public final class CartModels {
	public static final List<String> BUILT_IN = List.of(
			"darkride:cart/shell_pod",
			"darkride:cart/mine_train",
			"darkride:cart/coaster_car",
			"darkride:cart/none");

	private CartModels() {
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
