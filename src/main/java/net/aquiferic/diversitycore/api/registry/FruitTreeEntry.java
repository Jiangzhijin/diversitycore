package net.aquiferic.diversitycore.api.registry;

import java.util.function.Supplier;
import net.aquiferic.diversitycore.content.block.FruitLeavesBlock;
import net.aquiferic.diversitycore.content.block.FruitTreeSaplingBlock;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public record FruitTreeEntry(Supplier<? extends Item> fruit, DeferredBlock<FruitTreeSaplingBlock> sapling,
        DeferredItem<BlockItem> saplingItem, DeferredBlock<FruitLeavesBlock> fruitLeaves, ResourceKey<Feature> feature) {
}
