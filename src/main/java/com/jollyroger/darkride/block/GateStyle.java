package com.jollyroger.darkride.block;

import net.minecraft.util.StringRepresentable;

/** Looks for the Animated Ride Gate (cycle with the wrench). */
public enum GateStyle implements StringRepresentable {
	IRON("iron"), WOODEN("wooden"), GOLDEN("golden"), QUEUE("queue");

	private final String name;

	GateStyle(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	public GateStyle next() {
		return values()[(ordinal() + 1) % values().length];
	}
}
