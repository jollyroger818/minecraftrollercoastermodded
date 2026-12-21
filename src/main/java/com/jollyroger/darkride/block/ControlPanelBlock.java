package com.jollyroger.darkride.block;

import com.jollyroger.darkride.ride.ControlPanel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Ride Control Panel. Right-click it to open the panel (clickable buttons in chat) for the nearest station's ride:
 * cart model, number of cars, dispatch, shut off / turn on, and emergency stop.
 */
public class ControlPanelBlock extends HorizontalBlock {
	private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

	public ControlPanelBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (player instanceof ServerPlayer sp) {
			ControlPanel.show(sp, pos);
		}
		return InteractionResult.SUCCESS;
	}
}
