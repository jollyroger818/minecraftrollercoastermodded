package com.jollyroger.darkride.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A moving walkway corner. You enter heading the way it faces and leave turned 90° right (or left).
 */
public class MovingWalkwayCurveBlock extends HorizontalBlock {
	private final double push;
	private final boolean right;

	public MovingWalkwayCurveBlock(double push, boolean right, Properties properties) {
		super(properties);
		this.push = push;
		this.right = right;
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (!entity.isSteppingCarefully()) {
			Direction facing = state.getValue(FACING);
			int turns = switch (facing) {
				case EAST -> 1;
				case SOUTH -> 2;
				case WEST -> 3;
				default -> 0;
			};
			// Work in the block's own frame, as if it faced north.
			double dx = entity.getX() - pos.getX() - 0.5;
			double dz = entity.getZ() - pos.getZ() - 0.5;
			for (int i = 0; i < turns; i++) { // rotate world -> local (counter-clockwise)
				double t = dx;
				dx = dz;
				dz = -t;
			}
			// Flow circles the corner: right turn around the south-east corner, left turn around the south-west.
			double cx = right ? 0.5 : -0.5;
			double cz = 0.5;
			double rx = dx - cx;
			double rz = dz - cz;
			double vx = right ? -rz : rz;
			double vz = right ? rx : -rx;
			double len = Math.sqrt(vx * vx + vz * vz);
			if (len < 1e-4) {
				return;
			}
			vx /= len;
			vz /= len;
			for (int i = 0; i < turns; i++) { // rotate local -> world (clockwise)
				double t = vx;
				vx = -vz;
				vz = t;
			}
			entity.addDeltaMovement(new Vec3(vx * push, 0, vz * push));
		}
		super.stepOn(level, pos, state, entity);
	}
}
