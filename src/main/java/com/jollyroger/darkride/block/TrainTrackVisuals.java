package com.jollyroger.darkride.block;

import com.jollyroger.darkride.ride.Cmd;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The train track is five blocks wide, too big for a block model (they stop at three blocks), so each train
 * track piece draws itself with item displays shown at double size. The block is the ride path; it keeps its
 * displays in place, puts them back if they go missing and removes them when it's broken. Copies made with a
 * building tool find (or make) their own displays.
 *
 * Curves are big sweeps of radius {@link #CURVE_RADIUS}: a curve placed at B facing f starts at B's back edge and
 * bends round to the right (or left), ending at the back edge of the block 6 ahead and 7 to the side, heading
 * sideways. That end block is ordinary straight track, placed for you.
 */
public final class TrainTrackVisuals {
	public static final String TAG = "darkride_train_track";
	public static final double CURVE_RADIUS = 6.5;
	private static final int CURVE_AHEAD = 6, CURVE_ACROSS = 7;
	private static final int CURVE_SEGMENTS = 10;

	private TrainTrackVisuals() {
	}

	public static boolean isTrain(BlockState state) {
		return state.getBlock() instanceof DecorTrackBlock d && d.skin() == TrackSkin.TRAIN;
	}

	public static boolean isCurve(BlockState state) {
		return isTrain(state) && (((DecorTrackBlock) state.getBlock()).shape() == TrackShape.CURVE
				|| ((DecorTrackBlock) state.getBlock()).shape() == TrackShape.CURVE_LEFT);
	}

	/** The side a curve bends toward. */
	public static Direction curveSide(BlockState state) {
		Direction f = state.getValue(DecorTrackBlock.FACING);
		return ((DecorTrackBlock) state.getBlock()).shape() == TrackShape.CURVE ? f.getClockWise() : f.getCounterClockWise();
	}

	/** The block just past the end of a curve (straight track heading sideways). */
	public static BlockPos curveEnd(BlockPos pos, BlockState state) {
		return pos.relative(state.getValue(DecorTrackBlock.FACING), CURVE_AHEAD).relative(curveSide(state), CURVE_ACROSS);
	}

	/** Length of the ride path from the middle of the curve block to the middle of the end block. */
	public static double curveLength() {
		return CURVE_RADIUS * Math.PI / 2;
	}

	/**
	 * A point on the ride path at track height, d blocks along from the middle of the curve block (0) to the middle of
	 * the end block ({@link #curveLength()}). Its first half block runs a hair off the circle; nobody can tell.
	 */
	public static Vec3 curvePoint(BlockPos pos, BlockState state, double d) {
		Direction f = state.getValue(DecorTrackBlock.FACING);
		Vec3 fv = Vec3.atLowerCornerOf(f.getUnitVec3i());
		Vec3 sv = Vec3.atLowerCornerOf(curveSide(state).getUnitVec3i());
		Vec3 start = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5).subtract(fv.scale(0.5));
		double arc = curveLength() - 0.5;
		if (d >= arc) {
			return start.add(fv.scale(CURVE_RADIUS)).add(sv.scale(CURVE_RADIUS + (d - arc)));
		}
		double phi = (d + 0.5) / CURVE_RADIUS;
		return start.add(sv.scale(CURVE_RADIUS * (1 - Math.cos(phi)))).add(fv.scale(CURVE_RADIUS * Math.sin(phi)));
	}

	record Part(Vec3 pos, float yaw, String model) {
	}

	static List<Part> parts(BlockPos pos, BlockState state) {
		DecorTrackBlock block = (DecorTrackBlock) state.getBlock();
		Direction f = state.getValue(DecorTrackBlock.FACING);
		Vec3 base = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		List<Part> out = new ArrayList<>();
		switch (block.shape()) {
			case STRAIGHT -> out.add(new Part(base, f.toYRot(), "darkride:train_track/straight_wide"));
			case SLOPE -> out.add(new Part(base, f.toYRot(), "darkride:train_track/slope_wide"));
			case CURVE, CURVE_LEFT -> {
				boolean right = block.shape() == TrackShape.CURVE;
				Direction side = curveSide(state);
				Vec3 fv = Vec3.atLowerCornerOf(f.getUnitVec3i());
				Vec3 sv = Vec3.atLowerCornerOf(side.getUnitVec3i());
				Vec3 start = base.subtract(fv.scale(0.5));
				for (int k = 0; k < CURVE_SEGMENTS; k++) {
					double deg = (k + 0.5) * 90.0 / CURVE_SEGMENTS;
					double phi = Math.toRadians(deg);
					// a hair of height per segment so overlapping ballast doesn't flicker
					Vec3 p = start.add(sv.scale(CURVE_RADIUS * (1 - Math.cos(phi)))).add(fv.scale(CURVE_RADIUS * Math.sin(phi)))
							.add(0, (k % 2) * 0.004, 0);
					float yaw = (float) (f.toYRot() + (right ? deg : -deg));
					out.add(new Part(p, yaw, right ? "darkride:train_track/curve_right" : "darkride:train_track/curve_left"));
				}
			}
		}
		return out;
	}

	private static String partTag(Part part) {
		return TAG + "_" + part.model().substring(part.model().indexOf('/') + 1);
	}

	private static List<Display.ItemDisplay> at(ServerLevel level, Part part) {
		Vec3 p = part.pos();
		return level.getEntitiesOfClass(Display.ItemDisplay.class, new AABB(p.subtract(0.05, 0.05, 0.05), p.add(0.05, 0.05, 0.05)),
				e -> e.entityTags().contains(partTag(part)));
	}

	private static boolean facing(Display.ItemDisplay e, Part part) {
		return Math.abs(net.minecraft.util.Mth.wrapDegrees(e.getYRot() - part.yaw())) < 1;
	}

	private static boolean loaded(ServerLevel level, Vec3 p) {
		return level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(BlockPos.containing(p)));
	}

	/** Makes sure each display is there exactly once. */
	public static void ensure(ServerLevel level, BlockPos pos, BlockState state) {
		for (Part part : parts(pos, state)) {
			if (!loaded(level, part.pos())) {
				continue; // that chunk's entities aren't loaded yet; check again later
			}
			List<Display.ItemDisplay> found = new ArrayList<>();
			for (Display.ItemDisplay e : at(level, part)) {
				if (facing(e, part) && found.isEmpty()) {
					found.add(e);
				} else {
					e.discard(); // a duplicate, or left over from before the piece was turned
				}
			}
			if (found.isEmpty()) {
				Vec3 p = part.pos();
				Cmd.run(level, null, p, "summon minecraft:item_display " + p.x + " " + p.y + " " + p.z
						+ " {Tags:[\"" + TAG + "\",\"" + partTag(part) + "\"],Rotation:[" + part.yaw() + "f,0f],item_display:\"none\","
						+ "view_range:2f,"
						+ "item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"" + part.model() + "\"}},"
						+ "transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],"
						+ "scale:[2f,2f,2f]}}");
			}
		}
	}

	public static void remove(ServerLevel level, BlockPos pos, BlockState state) {
		for (Part part : parts(pos, state)) {
			at(level, part).stream().filter(e -> facing(e, part)).forEach(Display.ItemDisplay::discard);
		}
	}
}
