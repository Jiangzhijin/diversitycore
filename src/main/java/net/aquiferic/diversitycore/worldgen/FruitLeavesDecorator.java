package net.aquiferic.diversitycore.worldgen;

import com.mojang.serialization.MapCodec;
import net.aquiferic.diversitycore.DiversityCore;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Adds fruit only to leaves with an air-exposed face after the canopy has formed. */
public final class FruitLeavesDecorator extends TreeDecorator {
    private static final MapCodec<FruitLeavesDecorator> CODEC = BlockState.CODEC.fieldOf("state")
            .xmap(FruitLeavesDecorator::new, decorator -> decorator.fruitLeaves);
    private static final DeferredRegister<TreeDecoratorType<?>> TYPES =
            DeferredRegister.create(Registries.TREE_DECORATOR_TYPE, DiversityCore.MODID);
    private static final DeferredHolder<TreeDecoratorType<?>, TreeDecoratorType<FruitLeavesDecorator>> TYPE =
            TYPES.register("fruit_leaves", () -> new TreeDecoratorType<>(CODEC));

    private final BlockState fruitLeaves;

    public FruitLeavesDecorator(BlockState fruitLeaves) {
        this.fruitLeaves = fruitLeaves;
    }

    public static void register(IEventBus bus) {
        TYPES.register(bus);
    }

    @Override
    protected TreeDecoratorType<?> type() {
        return TYPE.get();
    }

    @Override
    public void place(Context context) {
        var directions = Direction.values();
        for (var pos : context.leaves()) {
            // Keep the previous 20:90 odds, applied only to leaves on the surface.
            if (context.random().nextInt(11) >= 2) continue;
            for (var direction : directions) {
                if (context.isAir(pos.relative(direction))) {
                    // Keep this position as foliage so vanilla still computes its distance from the trunk.
                    context.level().setBlock(pos, fruitLeaves, Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE);
                    break;
                }
            }
        }
    }
}
