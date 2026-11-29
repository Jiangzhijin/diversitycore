package net.aquiferic.diversitycore.api.registry;

import net.aquiferic.diversitycore.content.block.BerryBushBlock;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** Deferred references to a bush and its plantable berry. */
public record BerryBushEntry(DeferredBlock<BerryBushBlock> block, DeferredItem<Item> berry) {
}
