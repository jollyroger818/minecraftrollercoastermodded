package com.jollyroger.darkride.block;

import net.minecraft.util.StringRepresentable;

public enum TrackShape implements StringRepresentable {
	STRAIGHT("straight"), CURVE("curve"), SLOPE("slope"), CURVE_LEFT("curve_left");

	private final String name;

	TrackShape(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	public static TrackShape byName(String name) {
		for (TrackShape s : values()) {
			if (s.name.equals(name)) {
				return s;
			}
		}
		return STRAIGHT;
	}
}
