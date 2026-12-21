package com.jollyroger.darkride;

import com.jollyroger.darkride.block.SpeakerBlockEntity;
import com.jollyroger.darkride.block.TrackBlockEntity;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {
	public static final BlockEntityType<TrackBlockEntity> TRACK = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, DarkRide.id("track"),
			new BlockEntityType<>(TrackBlockEntity::new, Set.copyOf(ModBlocks.TRACK_BLOCKS.values().stream().map(b -> (Block) b).toList())));

	public static final BlockEntityType<SpeakerBlockEntity> SPEAKER = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE, DarkRide.id("speaker"),
			new BlockEntityType<>(SpeakerBlockEntity::new, Set.of(ModBlocks.SPEAKER)));

	private ModBlockEntities() {
	}

	public static void initialize() {
	}
}
