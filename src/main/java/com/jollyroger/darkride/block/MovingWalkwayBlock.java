package com.jollyroger.darkride.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A floor block that carries anyone standing on it in the direction it faces.
 * Runs on both the client and the server, so players glide smoothly.
 */
public class MovingWalkwayBlock extends HorizontalBlock {
	/** Push per tick. About 2 blocks per second once friction balances it. */
	private final double push;

	public MovingWalkwayBlock(double push, Properties properties) {
		super(properties);
		this.push = push;
	}

	@Override
	public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
		if (!entity.isSteppingCarefully()) {
			Direction dir = state.getValue(FACING);
			entity.addDeltaMovement(new Vec3(dir.getStepX() * push, 0, dir.getStepZ() * push));
		}
		super.stepOn(level, pos, state, entity);
	}
}
