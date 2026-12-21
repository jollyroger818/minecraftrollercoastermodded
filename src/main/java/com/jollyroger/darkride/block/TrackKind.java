package com.jollyroger.darkride.block;

/** What a ride path block does when a car passes over it. */
public enum TrackKind {
	/** Plain path. Cars follow connected path blocks automatically. */
	TRACK("track"),
	/** Forces the next step in the direction its arrow points (including up and down). */
	DIRECTION("direction_track"),
	/** Sets the car's target speed; the car speeds up or slows down smoothly. Turns gravity mode off. */
	SPEED("speed_track"),
	/** Turns the car to face an angle, or to look at a point, over a set time. */
	ROTATION("rotation_track"),
	/** Holds the car still for a number of seconds. */
	STOP("stop_track"),
	/** Where riders board. The ride starts and ends here. */
	STATION("station_track"),
	/** Runs commands when a car passes. */
	TRIGGER("trigger_track"),
	/** Chain lift: pulls the car up at a steady speed until the track goes downhill. */
	LIFT("lift_track"),
	/** Turns gravity mode on: the car speeds up going down and slows going up. */
	GRAVITY("gravity_track"),
	/** Vertical loop: the car goes up and over in a circle, then carries on from the block beside the entrance. */
	LOOP("loop_track"),
	/** Exit station: riders get off here; the empty car rolls back to the entrance (or disappears). */
	EXIT("exit_station"),
	/** Lap counter: the car disappears the Nth time it passes. */
	LAP("lap_counter");

	public final String id;

	TrackKind(String id) {
		this.id = id;
	}
}
