package com.jollyroger.darkride.block;

import com.jollyroger.darkride.ModItems;
import com.jollyroger.darkride.ride.RideManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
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

	/** Stations stay clickable without the wrench (a thin pad at the bottom) so riders can board. */
	private static final VoxelShape STATION_PAD = Block.box(0, 0, 0, 16, 2, 16);

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		if (context.isHoldingItem(ModItems.RIDE_WRENCH)) {
			return Shapes.block();
		}
		return kind == TrackKind.STATION ? STATION_PAD : Shapes.empty();
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
			InteractionHand hand, BlockHitResult hit) {
		// Let the wrench do its own thing instead of boarding.
		if (stack.is(ModItems.RIDE_WRENCH)) {
			return InteractionResult.PASS;
		}
		return super.useItemOn(stack, state, level, pos, player, hand, hit);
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
		// Clicking a station (with anything but the wrench) boards the ride.
		if (kind == TrackKind.STATION) {
			if (!level.isClientSide()) {
				RideManager.board(level, pos, player);
			}
			return InteractionResult.SUCCESS;
		}
		return InteractionResult.PASS;
	}
}
