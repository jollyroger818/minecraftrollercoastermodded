package com.jollyroger.darkride.item;

import com.jollyroger.darkride.vehicle.MaintenanceCart;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/** Places the Dreamineer Team maintenance cart (its cargo travels with the item). */
public class MaintenanceCartItem extends Item {
	public MaintenanceCartItem(Properties properties) {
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
		MaintenanceCart.spawn(level, new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), yaw, stack.get(DataComponents.CONTAINER));
		if (player == null || !player.getAbilities().instabuild) {
			stack.shrink(1);
		}
		return InteractionResult.SUCCESS;
	}
}
