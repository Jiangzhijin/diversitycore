package net.aquiferic.diversitycore.content.block;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.CommonHooks;

final class VineFruit {
    private VineFruit() {}

    static void tryRipen(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(CaveVines.BERRIES)
                && CommonHooks.canCropGrow(level, pos, state, random.nextFloat() < 0.11F)
                && level.setBlock(pos, state.setValue(CaveVines.BERRIES, true), Block.UPDATE_CLIENTS)) {
            CommonHooks.fireCropGrowPost(level, pos, level.getBlockState(pos));
        }
    }

    static InteractionResult pick(BlockState state, Level level, BlockPos pos, Player player, ResourceKey<LootTable> loot) {
        if (!state.getValue(CaveVines.BERRIES)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            Block.dropFromBlockInteractLootTable(server, loot, pos, state, level.getBlockEntity(pos),
                    null, player, (world, stack) -> Block.popResource(world, pos, stack));
            float pitch = Mth.randomBetween(server.getRandom(), 0.8F, 1.2F);
            server.playSound(null, pos, SoundEvents.CAVE_VINES_PICK_BERRIES, SoundSource.BLOCKS, 1.0F, pitch);
            var picked = state.setValue(CaveVines.BERRIES, false);
            server.setBlock(pos, picked, Block.UPDATE_CLIENTS);
            server.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(player, picked));
        }
        return InteractionResult.SUCCESS;
    }
}
