package net.aquiferic.diversitycore.mixin;

import net.aquiferic.diversitycore.content.block.BerryBushBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SweetBerryBushBlock.class)
abstract class SweetBerryBushBlockMixin {
    @ModifyArg(method = "useWithoutItem", index = 1, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/level/block/Block;dropFromBlockInteractLootTable(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/item/ItemInstance;Lnet/minecraft/world/entity/Entity;Ljava/util/function/BiConsumer;)Z"))
    private ResourceKey<LootTable> diversitycore$harvestLootTable(ResourceKey<LootTable> original) {
        return (Object) this instanceof BerryBushBlock bush ? bush.harvestLootTable() : original;
    }

    // Vanilla has already applied slowdown at this point, and damage is the final operation.
    @Inject(method = "entityInside", cancellable = true, at = @At(value = "INVOKE", target =
            "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private void diversitycore$skipBushDamage(BlockState state, Level level, BlockPos pos, Entity entity,
            InsideBlockEffectApplier applier, boolean isPrecise, CallbackInfo callback) {
        if (state.getBlock() instanceof BerryBushBlock bush && !bush.hurtsEntity()) {
            callback.cancel();
        }
    }
}
