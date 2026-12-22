package com.jollyroger.darkride;

import com.jollyroger.darkride.block.DecorTrackBlock;
import com.jollyroger.darkride.ride.CartModels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Block;

/**
 * The Dreamineer Chest: a chest that comes with one of every item in the mod. Place it and open it.
 * Track pieces and cart models come in two bundles so everything fits in one chest.
 * Get one from the creative tab or with /dreamineer kit.
 */
public final class DreamineerChest {
	private DreamineerChest() {
	}

	public static ItemStack create() {
		List<ItemStack> items = new ArrayList<>();
		items.add(new ItemStack(ModItems.RIDE_WRENCH));
		List<ItemStackTemplate> tracks = new ArrayList<>();
		for (Block block : ModBlocks.ALL) {
			if (block instanceof DecorTrackBlock) {
				tracks.add(new ItemStackTemplate(block.asItem()));
			} else {
				items.add(new ItemStack(block));
			}
		}
		items.add(bundle(Items.DYED_BUNDLE.pick(net.minecraft.world.item.DyeColor.CYAN), "Track Pieces", tracks));

		List<ItemStackTemplate> carts = new ArrayList<>();
		for (String model : CartModels.BUILT_IN) {
			if (model.endsWith("/none")) {
				continue;
			}
			ItemStack cart = new ItemStack(Items.PAPER);
			cart.set(DataComponents.ITEM_MODEL, Identifier.parse(model));
			cart.set(DataComponents.CUSTOM_NAME, plain("Cart model: " + model));
			carts.add(ItemStackTemplate.fromNonEmptyStack(cart));
		}
		carts.add(new ItemStackTemplate(ModItems.MAINTENANCE_CART));
		carts.add(new ItemStackTemplate(ModItems.DOUBLE_DECKER_BUS));
		items.add(bundle(Items.DYED_BUNDLE.pick(net.minecraft.world.item.DyeColor.PURPLE), "Cart Models", carts));

		ItemStack chest = new ItemStack(Items.CHEST);
		chest.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
		chest.set(DataComponents.CUSTOM_NAME, Component.literal("✦ Dreamineer Chest ✦")
				.withStyle(style -> style.withItalic(false).withColor(ChatFormatting.LIGHT_PURPLE).withBold(true)));
		chest.set(DataComponents.ITEM_MODEL, DarkRide.id("dreamineer_chest"));
		chest.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		chest.set(DataComponents.RARITY, Rarity.EPIC);
		chest.set(DataComponents.LORE, new ItemLore(List.of(
				Component.literal("Everything you need to dream up a ride.")
						.withStyle(style -> style.withItalic(true).withColor(ChatFormatting.GOLD)),
				Component.literal("Place it and open it.")
						.withStyle(style -> style.withItalic(false).withColor(ChatFormatting.GRAY)))));
		return chest;
	}

	private static ItemStack bundle(net.minecraft.world.item.Item bundleItem, String name, List<ItemStackTemplate> contents) {
		ItemStack bundle = new ItemStack(bundleItem);
		bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(contents));
		bundle.set(DataComponents.CUSTOM_NAME, plain(name));
		return bundle;
	}

	private static Component plain(String text) {
		return Component.literal(text).withStyle(style -> style.withItalic(false));
	}
}
