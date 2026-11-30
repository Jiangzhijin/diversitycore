package net.aquiferic.diversitycore.content.block;

import net.minecraft.resources.ResourceKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.levelgen.feature.Feature;

public final class FruitTreeSaplingBlock extends SaplingBlock {
    public FruitTreeSaplingBlock(Properties properties, ResourceKey<Feature> feature) {
        super(new TreeGrower(feature.identifier().toString(), WeightedList.of(feature), WeightedList.of(),
                WeightedList.of(), null), properties);
    }
}
