package net.aquiferic.diversitycore.content.block;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;

public final class BerryBushBlock extends SweetBerryBushBlock {
    private final boolean hurtsEntity;
    private final ResourceKey<LootTable> harvestLootTable;

    public BerryBushBlock(Properties properties, boolean hurtsEntity, ResourceKey<LootTable> harvestLootTable) {
        super(properties);
        this.hurtsEntity = hurtsEntity;
        this.harvestLootTable = harvestLootTable;
    }

    public boolean hurtsEntity() {
        return hurtsEntity;
    }

    public ResourceKey<LootTable> harvestLootTable() {
        return harvestLootTable;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(asItem());
    }
}
