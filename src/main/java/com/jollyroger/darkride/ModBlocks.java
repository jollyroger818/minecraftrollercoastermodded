package com.jollyroger.darkride;

import com.jollyroger.darkride.block.DecorTrackBlock;
import com.jollyroger.darkride.block.EscalatorBlock;
import com.jollyroger.darkride.block.FacingTrackBlock;
import com.jollyroger.darkride.block.MovingWalkwayBlock;
import com.jollyroger.darkride.block.MovingWalkwayCurveBlock;
import com.jollyroger.darkride.block.RideActivatorBlock;
import com.jollyroger.darkride.block.RideGateBlock;
import com.jollyroger.darkride.block.RideResetBlock;
import com.jollyroger.darkride.block.ControlPanelBlock;
import com.jollyroger.darkride.block.SpeakerBlock;
import com.jollyroger.darkride.block.TrackBlock;
import com.jollyroger.darkride.block.TrackKind;
import com.jollyroger.darkride.block.TrackShape;
import com.jollyroger.darkride.block.TrackSkin;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class ModBlocks {
	/** Every block, in creative-tab order. */
	public static final List<Block> ALL = new ArrayList<>();

	/** The invisible path blocks, one per kind. */
	public static final Map<TrackKind, TrackBlock> TRACK_BLOCKS = new EnumMap<>(TrackKind.class);

	static {
		for (TrackKind kind : TrackKind.values()) {
			Function<BlockBehaviour.Properties, Block> factory = switch (kind) {
				case DIRECTION -> p -> new FacingTrackBlock(kind, false, p);
				case STATION -> p -> new FacingTrackBlock(kind, true, p);
				default -> p -> new TrackBlock(kind, p);
			};
			TRACK_BLOCKS.put(kind, (TrackBlock) register(kind.id, factory, pathProperties()));
		}
	}

	public static final Block RIDE_ACTIVATOR = register("ride_activator", RideActivatorBlock::new, pathProperties());

	public static final Block RIDE_GATE = register("ride_gate", RideGateBlock::new,
			BlockBehaviour.Properties.of().noOcclusion().instabreak().sound(BlockSoundSets.METAL));

	public static final Block ANIMATED_GATE = register("animated_gate", com.jollyroger.darkride.block.AnimatedGateBlock::new,
			BlockBehaviour.Properties.of().strength(1.0f).sound(BlockSoundSets.METAL).noOcclusion());

	public static final Block RIDE_RESET = register("ride_reset", RideResetBlock::new,
			BlockBehaviour.Properties.of().strength(1.0f).sound(BlockSoundSets.METAL).noOcclusion());

	public static final Block CONTROL_PANEL = register("control_panel", ControlPanelBlock::new,
			BlockBehaviour.Properties.of().strength(1.5f).sound(BlockSoundSets.METAL).noOcclusion());

	public static final Block SPEAKER = register("speaker", SpeakerBlock::new,
			BlockBehaviour.Properties.of().strength(1.0f).sound(BlockSoundSets.WOOD));

	public static final Block MOVING_WALKWAY = register("moving_walkway", p -> new MovingWalkwayBlock(0.05, p),
			BlockBehaviour.Properties.of().strength(1.5f).sound(BlockSoundSets.METAL));
	public static final Block MOVING_WALKWAY_CURVE_RIGHT = register("moving_walkway_curve_right", p -> new MovingWalkwayCurveBlock(0.05, true, p),
			BlockBehaviour.Properties.of().strength(1.5f).sound(BlockSoundSets.METAL));
	public static final Block MOVING_WALKWAY_CURVE_LEFT = register("moving_walkway_curve_left", p -> new MovingWalkwayCurveBlock(0.05, false, p),
			BlockBehaviour.Properties.of().strength(1.5f).sound(BlockSoundSets.METAL));
	public static final Block ESCALATOR = register("escalator", p -> new EscalatorBlock(0.06, false, p),
			BlockBehaviour.Properties.of().strength(1.5f).sound(BlockSoundSets.METAL).noOcclusion());
	public static final Block ESCALATOR_DOWN = register("escalator_down", p -> new EscalatorBlock(0.06, true, p),
			BlockBehaviour.Properties.of().strength(1.5f).sound(BlockSoundSets.METAL).noOcclusion());

	/** Decorative track: three styles, each with a straight, curve and slope piece. */
	public static final List<String> DECOR_STYLES = List.of("steel", "wooden", "darkride", "train");
	public static final List<String> DECOR_SHAPES = List.of("straight", "curve", "slope");
	public static final List<Block> DECOR_TRACKS = new ArrayList<>();

	static {
		for (String style : DECOR_STYLES) {
			for (String shape : style.equals("train") ? List.of("straight", "curve", "curve_left", "slope") : DECOR_SHAPES) {
				DECOR_TRACKS.add(register(style + "_track_" + shape,
						p -> new DecorTrackBlock(TrackSkin.byName(style), TrackShape.byName(shape), p),
						BlockBehaviour.Properties.of().strength(1.0f).noOcclusion()
								.sound(style.equals("wooden") ? BlockSoundSets.WOOD : BlockSoundSets.METAL)));
			}
		}
	}

	private ModBlocks() {
	}

	private static BlockBehaviour.Properties pathProperties() {
		// Like the vanilla light block: no collision, see-through, breaks instantly with the wrench out.
		return BlockBehaviour.Properties.of().noCollision().noOcclusion().instabreak().sound(BlockSoundSets.METAL);
	}

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, DarkRide.id(name));
		Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, DarkRide.id(name));
		Registry.register(BuiltInRegistries.ITEM, itemKey,
				new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
		ALL.add(block);
		return block;
	}

	public static TrackBlock track(TrackKind kind) {
		return TRACK_BLOCKS.get(kind);
	}

	public static void initialize() {
	}
}
