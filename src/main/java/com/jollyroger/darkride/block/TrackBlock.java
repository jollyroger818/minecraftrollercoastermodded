package com.jollyroger.darkride.block;

import com.jollyroger.darkride.ModItems;
import com.jollyroger.darkride.ride.RideManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An invisible ride path block. It has no collision, and you can only see and click it while
 * holding the Ride Wrench (the same trick vanilla uses for light and barrier blocks).
 */
public class TrackBlock extends Block implements EntityBlock {
	private final TrackKind kind;

	public TrackBlock(TrackKind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	public TrackKind kind() {
		return kind;
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new TrackBlockEntity(pos, state);
	}

	@Override
	protected RenderShape getRenderShape(BlockState state) {
		return RenderShape.INVISIBLE;
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return context.isHoldingItem(ModItems.RIDE_WRENCH) ? Shapes.block() : Shapes.empty();
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return Shapes.empty();
	}

	@Override
	protected boolean propagatesSkylightDown(BlockState state) {
		return true;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		// Clicking a station with an empty hand boards the ride.
		if (kind == TrackKind.STATION) {
			if (!level.isClientSide()) {
				RideManager.board(level, pos, player);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}
}
