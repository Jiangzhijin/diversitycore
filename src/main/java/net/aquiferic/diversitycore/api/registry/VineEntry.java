package net.aquiferic.diversitycore.api.registry;

import net.aquiferic.diversitycore.content.block.FruitingVineBlock;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** Deferred references to a surface vine and its two plantable items. */
public record VineEntry(DeferredBlock<FruitingVineBlock> block, DeferredItem<Item> item, DeferredItem<Item> berry) {
}
