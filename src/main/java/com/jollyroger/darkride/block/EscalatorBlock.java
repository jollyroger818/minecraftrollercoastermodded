package com.jollyroger.darkride.block;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A stair-shaped block that carries players along the way it faces. Facing uphill (the high step
 * toward where you looked when placing) makes an up escalator. Place a row of them like stairs.
 * Sneak to stand still.
 */
public class EscalatorBlock extends HorizontalBlock {
	private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

	static {
		VoxelShape bottom = Block.box(0, 0, 0, 16, 8, 16);
		SHAPES.put(Direction.NORTH, Shapes.or(bottom, Block.box(0, 8, 0, 16, 16, 8)));
		SHAPES.put(Direction.SOUTH, Shapes.or(bottom, Block.box(0, 8, 8, 16, 16, 16)));
		SHAPES.put(Direction.WEST, Shapes.or(bottom, Block.box(0, 8, 0, 8, 16, 16)));
		SHAPES.put(Direction.EAST, Shapes.or(bottom, Block.box(8, 8, 0, 16, 16, 16)));
	}

	private final double push;

	public EscalatorBlock(double push, Properties properties) {
		super(properties);
		this.push = push;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPES.get(state.getValue(FACING));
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
