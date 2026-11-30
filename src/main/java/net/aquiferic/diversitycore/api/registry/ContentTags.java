package net.aquiferic.diversitycore.api.registry;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Declares additive tag entries by ID before the content registry is bound. */
public final class ContentTags {
    private final ContentRegistry owner;
    private final Map<TagKey<Item>, Map<Member, Boolean>> items = new LinkedHashMap<>();
    private final Map<TagKey<Block>, Map<Member, Boolean>> blocks = new LinkedHashMap<>();

    ContentTags(ContentRegistry owner) {
        this.owner = owner;
    }

    public Entries<Item> item(String tag) {
        return item(TagKey.create(Registries.ITEM, TagValidator.parse(tag)));
    }

    public Entries<Item> item(TagKey<Item> tag) {
        return new Entries<>(TagValidator.validate(tag, Registries.ITEM), items);
    }

    public Entries<Block> block(String tag) {
        return block(TagKey.create(Registries.BLOCK, TagValidator.parse(tag)));
    }

    public Entries<Block> block(TagKey<Block> tag) {
        return new Entries<>(TagValidator.validate(tag, Registries.BLOCK), blocks);
    }

    public List<Entry<Item>> itemEntries() { return snapshot(items); }

    public List<Entry<Block>> blockEntries() { return snapshot(blocks); }

    private static <T> List<Entry<T>> snapshot(Map<TagKey<T>, Map<Member, Boolean>> tags) {
        return tags.entrySet().stream().flatMap(tag -> tag.getValue().entrySet().stream()
                .map(entry -> new Entry<>(tag.getKey(), entry.getKey().id(), entry.getValue(),
                        entry.getKey().tagReference()))).toList();
    }

    private record Member(Identifier id, boolean tagReference) {}

    public record Entry<T>(TagKey<T> tag, Identifier id, boolean required, boolean tagReference) {
        public Entry(TagKey<T> tag, Identifier id, boolean required) {
            this(tag, id, required, false);
        }
    }

    public final class Entries<T> {
        private final TagKey<T> tag;
        private final Map<TagKey<T>, Map<Member, Boolean>> tags;

        private Entries(TagKey<T> tag, Map<TagKey<T>, Map<Member, Boolean>> tags) {
            this.tag = tag;
            this.tags = tags;
        }

        public Entries<T> add(String... ids) {
            return addEntries(true, false, ids);
        }

        /** Missing optional entries are skipped when Minecraft loads the tag. */
        public Entries<T> addOptional(String... ids) {
            return addEntries(false, false, ids);
        }

        /** Adds required tag references by fully qualified ID, without a leading '#'. */
        public Entries<T> addTag(String... ids) {
            return addEntries(true, true, ids);
        }

        public Entries<T> addTag(TagKey<T> reference) {
            return addTagEntry(reference, true);
        }

        /** Missing optional tags are skipped when Minecraft loads the parent tag. */
        public Entries<T> addOptionalTag(String... ids) {
            return addEntries(false, true, ids);
        }

        public Entries<T> addOptionalTag(TagKey<T> reference) {
            return addTagEntry(reference, false);
        }

        private Entries<T> addTagEntry(TagKey<T> reference, boolean required) {
            owner.ensureOpen();
            var id = TagValidator.validate(reference, tag.registry()).location();
            return addEntries(required, true, List.of(id));
        }

        private Entries<T> addEntries(boolean required, boolean tagReference, String[] ids) {
            owner.ensureOpen();
            return addEntries(required, tagReference, Arrays.stream(ids).map(TagValidator::parse).toList());
        }

        private Entries<T> addEntries(boolean required, boolean tagReference, List<Identifier> ids) {
            for (var id : ids) {
                tags.computeIfAbsent(tag, ignored -> new LinkedHashMap<>())
                        .merge(new Member(id, tagReference), required, (previous, next) -> previous || next);
            }
            return this;
        }
    }
}
