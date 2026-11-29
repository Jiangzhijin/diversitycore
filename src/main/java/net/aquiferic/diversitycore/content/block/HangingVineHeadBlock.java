package net.aquiferic.diversitycore.content.block;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CaveVinesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

public final class HangingVineHeadBlock extends CaveVinesBlock {
    private final Supplier<HangingVineBodyBlock> body;
    private final @Nullable TagKey<Block> support;
    private final @Nullable TagKey<Block> nonSturdySupport;
    private final ResourceKey<LootTable> harvestLootTable;
    private final int maxAge;

    public HangingVineHeadBlock(Properties properties, Supplier<HangingVineBodyBlock> body, @Nullable TagKey<Block> support,
            ResourceKey<LootTable> harvestLootTable, int maxAge) {
        this(properties, body, support, null, harvestLootTable, maxAge);
    }

    public HangingVineHeadBlock(Properties properties, Supplier<HangingVineBodyBlock> body, @Nullable TagKey<Block> support,
            @Nullable TagKey<Block> nonSturdySupport, ResourceKey<LootTable> harvestLootTable, int maxAge) {
        super(properties);
        this.body = body;
        this.support = support;
        this.nonSturdySupport = nonSturdySupport;
        this.harvestLootTable = harvestLootTable;
        this.maxAge = maxAge;
    }

    public ResourceKey<LootTable> harvestLootTable() {
        return harvestLootTable;
    }

    @Override
    protected HangingVineBodyBlock getBodyBlock() {
        return body.get();
    }

    @Override
    protected boolean canAttachTo(BlockState state) {
        return support == null || state.is(this) || state.is(getBodyBlock()) || state.is(support);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return hasNonSturdySupport(level, pos) || super.canSurvive(state, level, pos);
    }

    boolean hasNonSturdySupport(LevelReader level, BlockPos pos) {
        if (nonSturdySupport == null) return false;
        BlockState ceiling = level.getBlockState(pos.above());
        return ceiling.is(nonSturdySupport) && canAttachTo(ceiling);
    }

    @Override
    public BlockState getStateForPlacement(RandomSource random) {
        return defaultBlockState();
    }

    @Override
    protected BlockState updateBodyAfterConvertedFromHead(BlockState head, BlockState bodyState) {
        return super.updateBodyAfterConvertedFromHead(head, bodyState).setValue(AGE, head.getValue(AGE));
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !isMaxAge(state) || !state.getValue(BERRIES);
    }

    @Override
    protected BlockState getGrowIntoState(BlockState state, RandomSource random) {
        return state.cycle(AGE).setValue(BERRIES, false);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!isMaxAge(state)) {
            super.randomTick(state, level, pos, random);
        }
        // Extending can turn this position's tip into a body during the same tick.
        var current = level.getBlockState(pos);
        if (current.is(this) || current.is(getBodyBlock())) {
            VineFruit.tryRipen(current, level, pos, random);
        }
    }

    @Override
    public BlockState getMaxAgeState(BlockState state) {
        return state.setValue(AGE, maxAge);
    }

    @Override
    public boolean isMaxAge(BlockState state) {
        return state.getValue(AGE) >= maxAge;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(asItem());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return VineFruit.pick(state, level, pos, player, harvestLootTable);
    }
}
