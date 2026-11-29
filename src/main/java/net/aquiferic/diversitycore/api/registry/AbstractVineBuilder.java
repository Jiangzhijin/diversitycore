package net.aquiferic.diversitycore.api.registry;

import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import net.aquiferic.diversitycore.content.item.CropSeedItem;
import net.aquiferic.diversitycore.util.QS;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

abstract class AbstractVineBuilder<S extends AbstractVineBuilder<S>> extends ContentBuilder<S> {
    final ItemBuilder<Item> berryBuilder;
    @Nullable TagKey<Block> support;

    AbstractVineBuilder(ContentRegistry registry, Identifier id, Identifier berryId, boolean primaryPlantingItem) {
        super(registry, id, "block");
        berryBuilder = new ItemBuilder<>(registry, berryId, properties -> {
            Block block = plantingBlock();
            properties.useItemDescriptionPrefix();
            if (primaryPlantingItem) {
                return new CropSeedItem(block, properties);
            }
            return new BlockItem(block, properties) {
                @Override
                public void registerBlocks(Map<Block, Item> map, Item item) {
                    // Keep the vine item as the block's canonical item.
                }
            };
        }, true);
    }

    abstract Block plantingBlock();

    /** Configures the plantable berry item. */
    public final S berry(Consumer<ItemBuilder<Item>> configure) {
        ensureMutable();
        Objects.requireNonNull(configure).accept(berryBuilder);
        return self();
    }

    /** Treats the string as a block tag ID. */
    public final S plantableOn(String tagId) {
        return plantableOn(QS.blt(tagId));
    }

    /** Filters vanilla attachment faces by the specified block tag. The last call wins. */
    public final S plantableOn(TagKey<Block> tag) {
        ensureMutable();
        support = QS.blt(tag);
        return self();
    }
}
