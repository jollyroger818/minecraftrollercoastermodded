package com.jollyroger.darkride.item;

import com.jollyroger.darkride.vehicle.DoubleDeckerBus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Places the double-decker bus, facing the way you're looking. */
public class DoubleDeckerBusItem extends Item {
	public DoubleDeckerBusItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!(context.getLevel() instanceof ServerLevel level)) {
			return InteractionResult.SUCCESS;
		}
		BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
		ItemStack stack = context.getItemInHand();
		Player player = context.getPlayer();
		float yaw = player != null ? player.getYRot() : 0;
		DoubleDeckerBus.spawn(level, new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), yaw);
		if (player == null || !player.getAbilities().instabuild) {
			stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
