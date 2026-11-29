package net.aquiferic.diversitycore.api.registry;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/** Registers a surface-clinging vine and two items that can plant it. */
public final class VineBuilder extends AbstractVineBuilder<VineBuilder> {
    VineEntry entry;

    VineBuilder(ContentRegistry registry, Identifier id, Identifier berryId) {
        super(registry, id, berryId, false);
    }

    @Override
    protected VineBuilder self() {
        return this;
    }

    @Override
    Block plantingBlock() {
        return entry.block().get();
    }

    public VineEntry register() {
        ensureMutable();
        var result = registry.addVine(this);
        berryBuilder.markSubmitted();
        markSubmitted();
        return result;
    }
}
