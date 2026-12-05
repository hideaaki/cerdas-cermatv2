package com.example.cerdascermat.block;

import com.example.cerdascermat.CerdasCermatMod;
import java.util.function.Function;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Blok dan item mod: Kursi dan Meja Rebutan. */
public final class ModBlocks {
	private ModBlocks() {}

	public static final Block CHAIR = register("chair", ChairBlock::new,
			BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.WOOD).noOcclusion());

	public static final Block BUZZER_TABLE = register("buzzer_table", BuzzerTableBlock::new,
			BlockBehaviour.Properties.of().strength(2.0f).sound(SoundType.WOOD).noOcclusion());

	private static Block register(String name, Function<BlockBehaviour.Properties, Block> factory,
			BlockBehaviour.Properties settings) {
		ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, CerdasCermatMod.id(name));
		Block block = factory.apply(settings.setId(blockKey));

		ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, CerdasCermatMod.id(name));
		BlockItem item = new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix());
		Registry.register(BuiltInRegistries.ITEM, itemKey, item);

		return Registry.register(BuiltInRegistries.BLOCK, blockKey, block);
	}

	public static void init() {
		ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(group -> {
			group.accept(CHAIR.asItem());
			group.accept(BUZZER_TABLE.asItem());
		});
	}
}
