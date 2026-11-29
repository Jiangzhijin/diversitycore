package net.aquiferic.diversitycore.content.block;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

public final class FruitingVineBlock extends VineBlock implements BonemealableBlock {
    private final @Nullable TagKey<Block> support;
    private final ResourceKey<LootTable> harvestLootTable;

    public FruitingVineBlock(Properties properties, @Nullable TagKey<Block> support, ResourceKey<LootTable> harvestLootTable) {
        super(properties);
        this.support = support;
        this.harvestLootTable = harvestLootTable;
        registerDefaultState(defaultBlockState().setValue(CaveVines.BERRIES, false));
    }

    public boolean allowsSupport(BlockState state) {
        return support == null || state.is(support);
    }

    public ResourceKey<LootTable> harvestLootTable() {
        return harvestLootTable;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(CaveVines.BERRIES);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        var current = level.getBlockState(pos);
        if (current.is(this)) {
            VineFruit.tryRipen(current, level, pos, random);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return !state.getValue(CaveVines.BERRIES);
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        level.setBlock(pos, state.setValue(CaveVines.BERRIES, true), UPDATE_CLIENTS);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return VineFruit.pick(state, level, pos, player, harvestLootTable);
    }
}
