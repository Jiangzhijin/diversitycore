package net.aquiferic.diversitycore.api.registry;

import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.state.BlockState;

/** Controls the light level of a hanging vine segment. */
public enum VineLightMode {
    ALWAYS,
    ONLY_MATURE,
    NO;

    int lightEmission(BlockState state) {
        return switch (this) {
            case ALWAYS -> 14;
            case ONLY_MATURE -> state.getValue(CaveVines.BERRIES) ? 14 : 0;
            case NO -> 0;
        };
    }
}
