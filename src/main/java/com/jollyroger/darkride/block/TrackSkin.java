package com.jollyroger.darkride.block;

import net.minecraft.util.StringRepresentable;

/** Visible track drawn on a control block (click the block with a track piece to apply one). */
public enum TrackSkin implements StringRepresentable {
	NONE("none"), STEEL("steel"), WOODEN("wooden"), DARKRIDE("darkride"), TRAIN("train");

	private final String name;

	TrackSkin(String name) {
		this.name = name;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	public static TrackSkin byName(String name) {
		for (TrackSkin s : values()) {
			if (s.name.equals(name)) {
				return s;
			}
		}
		return NONE;
	}
}
