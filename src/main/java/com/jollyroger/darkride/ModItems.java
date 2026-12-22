package com.jollyroger.darkride;

import com.jollyroger.darkride.item.RideWrenchItem;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public final class ModItems {
	public static final Item RIDE_WRENCH = register("ride_wrench");
	public static final Item MAINTENANCE_CART = registerItem("maintenance_cart",
			p -> new com.jollyroger.darkride.item.MaintenanceCartItem(p.stacksTo(1)));
	public static final Item DOUBLE_DECKER_BUS = registerItem("double_decker_bus",
			p -> new com.jollyroger.darkride.item.DoubleDeckerBusItem(p.stacksTo(1)));

	private ModItems() {
	}

	private static Item register(String name) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, DarkRide.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, new RideWrenchItem(new Item.Properties().setId(key).stacksTo(1)));
	}

	private static Item registerItem(String name, java.util.function.Function<Item.Properties, Item> factory) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, DarkRide.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(new Item.Properties().setId(key)));
	}

	public static void initialize() {
		CreativeModeTab tab = FabricCreativeModeTab.builder()
				.title(Component.translatable("itemGroup.darkride"))
				.icon(() -> new ItemStack(RIDE_WRENCH))
				.displayItems((params, output) -> {
					output.accept(DreamineerChest.create());
					output.accept(RIDE_WRENCH);
					output.accept(MAINTENANCE_CART);
					output.accept(DOUBLE_DECKER_BUS);
					for (Block block : ModBlocks.ALL) {
						output.accept(block);
					}
				})
				.build();
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, DarkRide.id("darkride"), tab);
	}
}
