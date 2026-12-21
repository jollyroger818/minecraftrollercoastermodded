package com.jollyroger.darkride;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;

/**
 * The Dreamineer Chest: a normal chest that comes pre-filled with the Ride Wrench and every block in the mod.
 * Place it and open it. Get one from the creative tab or with /darkride kit.
 */
public final class DreamineerChest {
	private DreamineerChest() {
	}

	public static ItemStack create() {
		List<ItemStack> items = new ArrayList<>();
		items.add(new ItemStack(ModItems.RIDE_WRENCH));
		for (Block block : ModBlocks.ALL) {
			int count = block == ModBlocks.track(com.jollyroger.darkride.block.TrackKind.TRACK) ? 64 : 16;
			items.add(new ItemStack(block, count));
		}
		ItemStack chest = new ItemStack(Items.CHEST);
		chest.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
		chest.set(DataComponents.CUSTOM_NAME, Component.literal("Dreamineer Chest")
				.withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GOLD)));
		return chest;
	}
}
