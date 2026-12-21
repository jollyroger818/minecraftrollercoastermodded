package com.jollyroger.darkride.block;

import com.jollyroger.darkride.ride.RideManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Big red Ride Reset button. Press it (or give it a redstone pulse) to clear the ride: every car on the nearest
 * station's ride (and any car within 48 blocks) is removed, riders are let off, gates close and the ride is turned
 * back on if it was shut off. Handy on the way out so idle carts don't cost performance.
 */
public class RideResetBlock extends HorizontalBlock {
	public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
	private static final VoxelShape SHAPE = Block.box(3, 0, 3, 13, 10, 13);

	public RideResetBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(POWERED, false));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		super.createBlockStateDefinition(builder);
		builder.add(POWERED);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		if (level instanceof ServerLevel serverLevel) {
			int n = resetRide(serverLevel, pos);
			player.sendOverlayMessage(Component.literal("Ride reset: " + n + " car" + (n == 1 ? "" : "s") + " cleared"));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, Orientation orientation, boolean movedByPiston) {
		if (level.isClientSide()) {
			return;
		}
		boolean powered = level.hasNeighborSignal(pos);
		if (powered != state.getValue(POWERED)) {
			level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
			if (powered) {
				resetRide((ServerLevel) level, pos);
			}
		}
	}

	public static int resetRide(ServerLevel level, BlockPos pos) {
		BlockPos station = RideActivatorBlock.nearestStation(level, pos);
		if (station != null && level.getBlockEntity(station) instanceof TrackBlockEntity be && be.paused) {
			be.paused = false;
			be.changed();
		}
		level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 1f, 0.6f);
		return RideManager.reset(level, pos, station);
	}
}
