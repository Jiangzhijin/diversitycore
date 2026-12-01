package net.aquiferic.diversitycore.api.machine;

import net.aquiferic.diversitycore.content.block.MachineBlock;
import net.aquiferic.diversitycore.content.blockentity.MachineBlockEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

public record MachineEntry(MachineDefinition definition, DeferredBlock<MachineBlock> block,
        DeferredItem<BlockItem> item, DeferredHolder<BlockEntityType<?>, BlockEntityType<MachineBlockEntity>> blockEntity) {}
