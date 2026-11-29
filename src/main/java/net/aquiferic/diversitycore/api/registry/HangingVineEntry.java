package net.aquiferic.diversitycore.api.registry;

import net.aquiferic.diversitycore.content.block.HangingVineBodyBlock;
import net.aquiferic.diversitycore.content.block.HangingVineHeadBlock;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/** Deferred references to both parts of a hanging vine and its plantable berry. */
public record HangingVineEntry(DeferredBlock<HangingVineHeadBlock> head,
        DeferredBlock<HangingVineBodyBlock> body, DeferredItem<Item> berry) {
}
