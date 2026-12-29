package com.maniac.mod.block;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.util.Identifier;

public final class ModBlocks {
    private static final Identifier ID = Identifier.of("maniac", "composite_model");
    private static final Identifier PART_ID = Identifier.of("maniac", "composite_model_part");
    public static final Block COMPOSITE_MODEL = Registry.register(Registries.BLOCK, ID,
            new CompositeModelBlock(AbstractBlock.Settings.create().registryKey(RegistryKey.of(RegistryKeys.BLOCK, ID))
                    .strength(2.5f).sounds(BlockSoundGroup.METAL).nonOpaque()));
    public static final Block COMPOSITE_MODEL_PART = Registry.register(Registries.BLOCK, PART_ID,
            new CompositeModelPartBlock(AbstractBlock.Settings.create().registryKey(RegistryKey.of(RegistryKeys.BLOCK, PART_ID))
                    .strength(2.5f).sounds(BlockSoundGroup.METAL).nonOpaque().dynamicBounds().dropsNothing()));
    public static final Item COMPOSITE_MODEL_ITEM = Registry.register(Registries.ITEM, ID,
            new BlockItem(COMPOSITE_MODEL, new Item.Settings().registryKey(RegistryKey.of(RegistryKeys.ITEM, ID))));
    public static final BlockEntityType<CompositeModelBlockEntity> COMPOSITE_MODEL_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, ID, FabricBlockEntityTypeBuilder
                    .create(CompositeModelBlockEntity::new, COMPOSITE_MODEL).build());
    private static final Identifier ID_2 = Identifier.of("maniac", "composite_model_2");
    private static final Identifier PART_ID_2 = Identifier.of("maniac", "composite_model_2_part");
    public static final Block COMPOSITE_MODEL_2 = Registry.register(Registries.BLOCK, ID_2,
            new CompositeModel2Block(AbstractBlock.Settings.create().registryKey(RegistryKey.of(RegistryKeys.BLOCK, ID_2))
                    .strength(2.5f).sounds(BlockSoundGroup.METAL).nonOpaque().dynamicBounds().pistonBehavior(PistonBehavior.BLOCK)));
    public static final Block COMPOSITE_MODEL_2_PART = Registry.register(Registries.BLOCK, PART_ID_2,
            new CompositeModel2PartBlock(AbstractBlock.Settings.create().registryKey(RegistryKey.of(RegistryKeys.BLOCK, PART_ID_2))
                    .strength(2.5f).sounds(BlockSoundGroup.METAL).nonOpaque().dynamicBounds().dropsNothing()
                    .pistonBehavior(PistonBehavior.BLOCK)));
    public static final Item COMPOSITE_MODEL_2_ITEM = Registry.register(Registries.ITEM, ID_2,
            new BlockItem(COMPOSITE_MODEL_2, new Item.Settings().registryKey(RegistryKey.of(RegistryKeys.ITEM, ID_2))));
    public static final BlockEntityType<CompositeModel2BlockEntity> COMPOSITE_MODEL_2_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, ID_2, FabricBlockEntityTypeBuilder
                    .create(CompositeModel2BlockEntity::new, COMPOSITE_MODEL_2).build());
    private static final Identifier ID_3 = Identifier.of("maniac", "composite_model_3");
    private static final Identifier PART_ID_3 = Identifier.of("maniac", "composite_model_3_part");
    public static final Block COMPOSITE_MODEL_3 = Registry.register(Registries.BLOCK, ID_3,
            new CompositeModel3Block(AbstractBlock.Settings.create().registryKey(RegistryKey.of(RegistryKeys.BLOCK, ID_3))
                    .strength(2.5f).sounds(BlockSoundGroup.METAL).nonOpaque().dynamicBounds().pistonBehavior(PistonBehavior.BLOCK)));
    public static final Block COMPOSITE_MODEL_3_PART = Registry.register(Registries.BLOCK, PART_ID_3,
            new CompositeModel3PartBlock(AbstractBlock.Settings.create().registryKey(RegistryKey.of(RegistryKeys.BLOCK, PART_ID_3))
                    .strength(2.5f).sounds(BlockSoundGroup.METAL).nonOpaque().dynamicBounds().dropsNothing()
                    .pistonBehavior(PistonBehavior.BLOCK)));
    public static final Item COMPOSITE_MODEL_3_ITEM = Registry.register(Registries.ITEM, ID_3,
            new BlockItem(COMPOSITE_MODEL_3, new Item.Settings().registryKey(RegistryKey.of(RegistryKeys.ITEM, ID_3))));
    public static final BlockEntityType<CompositeModel3BlockEntity> COMPOSITE_MODEL_3_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, ID_3, FabricBlockEntityTypeBuilder
                    .create(CompositeModel3BlockEntity::new, COMPOSITE_MODEL_3).build());
    private static final Identifier ID_4 = Identifier.of("maniac", "composite_model_4");
    private static final Identifier PART_ID_4 = Identifier.of("maniac", "composite_model_4_part");
    public static final Block COMPOSITE_MODEL_4 = Registry.register(Registries.BLOCK, ID_4,
            new CompositeModel4Block(AbstractBlock.Settings.create().registryKey(RegistryKey.of(RegistryKeys.BLOCK, ID_4))
                    .strength(2.5f).sounds(BlockSoundGroup.METAL).nonOpaque().dynamicBounds().pistonBehavior(PistonBehavior.BLOCK)));
    public static final Block COMPOSITE_MODEL_4_PART = Registry.register(Registries.BLOCK, PART_ID_4,
            new CompositeModel4PartBlock(AbstractBlock.Settings.create().registryKey(RegistryKey.of(RegistryKeys.BLOCK, PART_ID_4))
                    .strength(2.5f).sounds(BlockSoundGroup.METAL).nonOpaque().dynamicBounds().dropsNothing()
                    .pistonBehavior(PistonBehavior.BLOCK)));
    public static final Item COMPOSITE_MODEL_4_ITEM = Registry.register(Registries.ITEM, ID_4,
            new BlockItem(COMPOSITE_MODEL_4, new Item.Settings().registryKey(RegistryKey.of(RegistryKeys.ITEM, ID_4))));
    public static final BlockEntityType<CompositeModel4BlockEntity> COMPOSITE_MODEL_4_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, ID_4, FabricBlockEntityTypeBuilder
                    .create(CompositeModel4BlockEntity::new, COMPOSITE_MODEL_4).build());

    private ModBlocks() {}

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(entries -> {
            entries.add(COMPOSITE_MODEL_ITEM);
            entries.add(COMPOSITE_MODEL_2_ITEM);
            entries.add(COMPOSITE_MODEL_3_ITEM);
            entries.add(COMPOSITE_MODEL_4_ITEM);
        });
    }
}
