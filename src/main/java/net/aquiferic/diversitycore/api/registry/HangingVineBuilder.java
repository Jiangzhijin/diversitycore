package net.aquiferic.diversitycore.api.registry;

import java.util.Objects;
import net.aquiferic.diversitycore.util.QS;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.GrowingPlantHeadBlock;
import org.jspecify.annotations.Nullable;

/** Registers a downward-growing vine and its plantable berry. */
public final class HangingVineBuilder extends AbstractVineBuilder<HangingVineBuilder> {
    HangingVineEntry entry;
    int maxAge = GrowingPlantHeadBlock.MAX_AGE;
    boolean allowManualExtension = true;
    VineLightMode lightMode = VineLightMode.NO;
    @Nullable TagKey<Block> nonSturdySupport;
    @Nullable TagKey<Block> trellisSupports;

    HangingVineBuilder(ContentRegistry registry, Identifier id, Identifier berryId) {
        super(registry, id, berryId, true);
    }

    @Override
    protected HangingVineBuilder self() {
        return this;
    }

    @Override
    Block plantingBlock() {
        return entry.head().get();
    }

    /** Caps natural extensions from a freshly placed age-zero tip. */
    public HangingVineBuilder maxAge(int age) {
        ensureMutable();
        if (age < 0 || age > GrowingPlantHeadBlock.MAX_AGE) {
            throw new IllegalArgumentException("Hanging vine maxAge must be between 0 and " + GrowingPlantHeadBlock.MAX_AGE);
        }
        maxAge = age;
        return this;
    }

    /** Allows players to add segments to an existing vine. Defaults to true. */
    public HangingVineBuilder allowManualExtension(boolean allow) {
        ensureMutable();
        allowManualExtension = allow;
        return this;
    }

    /** Sets the light emission of both vine parts. Defaults to NO. */
    public HangingVineBuilder lightMode(VineLightMode mode) {
        ensureMutable();
        lightMode = Objects.requireNonNull(mode);
        return this;
    }

    /** Allows the given ceiling blocks to support this vine without a sturdy face. The planting tag still applies. */
    public HangingVineBuilder allowNonSturdySupport(TagKey<Block> tag) {
        ensureMutable();
        nonSturdySupport = QS.blt(tag);
        return this;
    }

    /** Renders a canopy on the tagged support directly above this vine. */
    public HangingVineBuilder trellisCanopy(TagKey<Block> supports) {
        ensureMutable();
        trellisSupports = QS.blt(supports);
        return this;
    }

    public HangingVineEntry register() {
        ensureMutable();
        var result = registry.addHangingVine(this);
        berryBuilder.markSubmitted();
        markSubmitted();
        return result;
    }
}
