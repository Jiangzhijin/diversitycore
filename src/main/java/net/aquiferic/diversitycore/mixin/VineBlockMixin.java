package net.aquiferic.diversitycore.mixin;

import net.aquiferic.diversitycore.content.block.FruitingVineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(VineBlock.class)
abstract class VineBlockMixin {
    @Redirect(method = {"canSupportAtFace", "getUpdatedState", "randomTick"}, require = 9,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/VineBlock;isAcceptableNeighbour(Lnet/minecraft/world/level/BlockGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private boolean diversitycore$filterSupport(BlockGetter level, BlockPos pos, Direction direction) {
        return VineBlock.isAcceptableNeighbour(level, pos, direction)
                && (!((Object) this instanceof FruitingVineBlock vine) || vine.allowsSupport(level.getBlockState(pos)));
    }

    @Redirect(method = "randomTick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"))
    private boolean diversitycore$startUnripe(ServerLevel level, BlockPos pos, BlockState state, int flags) {
        // Upward spread can copy the original vine state instead of starting from the default state.
        if ((Object) this instanceof FruitingVineBlock vine && state.getValue(CaveVines.BERRIES)
                && !level.getBlockState(pos).is(vine)) {
            state = state.setValue(CaveVines.BERRIES, false);
        }
        return level.setBlock(pos, state, flags);
    }
}
