package net.aquiferic.diversitycore.content.block;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CaveVinesPlantBlock;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

public final class HangingVineBodyBlock extends CaveVinesPlantBlock {
    private final Supplier<HangingVineHeadBlock> head;

    public HangingVineBodyBlock(Properties properties, Supplier<HangingVineHeadBlock> head) {
        super(properties);
        this.head = head;
        registerDefaultState(defaultBlockState().setValue(GrowingPlantHeadBlock.AGE, 0));
    }

    @Override
    protected HangingVineHeadBlock getHeadBlock() {
        return head.get();
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return getHeadBlock().hasNonSturdySupport(level, pos) || super.canSurvive(state, level, pos);
    }

    @Override
    protected boolean canAttachTo(BlockState state) {
        return getHeadBlock().canAttachTo(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(GrowingPlantHeadBlock.AGE);
    }

    @Override
    protected BlockState updateHeadAfterConvertedFromBody(BlockState bodyState, BlockState headState) {
        return super.updateHeadAfterConvertedFromBody(bodyState, headState)
                .setValue(GrowingPlantHeadBlock.AGE, bodyState.getValue(GrowingPlantHeadBlock.AGE));
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(BERRIES);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        VineFruit.tryRipen(state, level, pos, random);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(getHeadBlock().asItem());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return VineFruit.pick(state, level, pos, player, getHeadBlock().harvestLootTable());
    }
}
