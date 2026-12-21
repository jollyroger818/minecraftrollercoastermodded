package com.jollyroger.darkride.block;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/** Which two sides a path block connects, like a vanilla rail's shape (straight or a 90° curve). */
public enum TrackConn implements StringRepresentable {
	NORTH_SOUTH("north_south", Direction.NORTH, Direction.SOUTH),
	EAST_WEST("east_west", Direction.EAST, Direction.WEST),
	NORTH_EAST("north_east", Direction.NORTH, Direction.EAST),
	NORTH_WEST("north_west", Direction.NORTH, Direction.WEST),
	SOUTH_EAST("south_east", Direction.SOUTH, Direction.EAST),
	SOUTH_WEST("south_west", Direction.SOUTH, Direction.WEST);

	private final String name;
	public final Direction a;
	public final Direction b;

	TrackConn(String name, Direction a, Direction b) {
		this.name = name;
		this.a = a;
		this.b = b;
	}

	@Override
	public String getSerializedName() {
		return name;
	}

	public boolean has(Direction d) {
		return a == d || b == d;
	}

	public static TrackConn of(Direction x, Direction y) {
		for (TrackConn c : values()) {
			if ((c.a == x && c.b == y) || (c.a == y && c.b == x)) {
				return c;
			}
		}
		return x.getAxis() == Direction.Axis.X ? EAST_WEST : NORTH_SOUTH;
	}

	public static TrackConn straight(Direction d) {
		return d.getAxis() == Direction.Axis.X ? EAST_WEST : NORTH_SOUTH;
	}

	public TrackConn next() {
		return values()[(ordinal() + 1) % values().length];
	}
}
