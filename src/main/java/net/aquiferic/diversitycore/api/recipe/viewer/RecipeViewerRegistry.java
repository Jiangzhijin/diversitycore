package net.aquiferic.diversitycore.api.recipe.viewer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import net.aquiferic.diversitycore.api.recipe.RecipeTypeEntry;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeInput;

/** Viewer-neutral categories. Declare them during mod construction on both physical sides. */
public final class RecipeViewerRegistry {
    private static final Map<Identifier, Registration> CATEGORIES = new LinkedHashMap<>();

    private RecipeViewerRegistry() {}

    /** Registers virtual displays generated on the logical server at login and datapack reload. */
    public static synchronized void register(Category category, Function<ServerLevel, List<RecipeDisplay>> source) {
        var registration = new Registration(category, Objects.requireNonNull(source));
        if (CATEGORIES.putIfAbsent(category.id(), registration) != null) {
            throw new IllegalArgumentException("Duplicate recipe viewer category " + category.id());
        }
    }

    /** Maps native datapack recipes to the same display format used by virtual entries. */
    public static <I extends RecipeInput, T extends Recipe<I>> void registerNative(Category category,
            RecipeTypeEntry<T> type, BiFunction<ServerLevel, RecipeHolder<T>, RecipeDisplay> mapper) {
        register(category, level -> level.getServer().getRecipeManager().recipeMap().byType(type.type().get()).stream()
            .map(recipe -> mapper.apply(level, recipe)).toList());
    }

    public static synchronized List<Category> categories() {
        return CATEGORIES.values().stream().map(Registration::category).toList();
    }

    /** Builds a complete replacement for one category. */
    public static List<RecipeDisplay> snapshot(Identifier category, ServerLevel level) {
        var displays = new LinkedHashMap<Identifier, RecipeDisplay>();
        var registration = registration(category);
        for (var display : registration.source().apply(level)) {
            if (display.lines().size() > registration.category().textLines()) {
                throw new IllegalStateException("Display " + display.id() + " exceeds the text layout of " + category);
            }
            if (displays.putIfAbsent(display.id(), display) != null) {
                throw new IllegalStateException("Duplicate display " + display.id() + " in " + category);
            }
        }
        return List.copyOf(displays.values());
    }

    private static synchronized Registration registration(Identifier category) {
        var registration = CATEGORIES.get(category);
        if (registration == null) throw new IllegalArgumentException("Unknown recipe viewer category " + category);
        return registration;
    }

    /** The text line count reserves space in the category's standard viewer layout. */
    public record Category(Identifier id, Component title, Supplier<ItemStack> station, int textLines) {
        public Category(Identifier id, Component title, Supplier<ItemStack> station) {
            this(id, title, station, RecipeDisplay.MAX_LINES);
        }

        public Category {
            Objects.requireNonNull(id);
            title = Objects.requireNonNull(title).copy();
            Objects.requireNonNull(station);
            if (textLines < 0 || textLines > RecipeDisplay.MAX_LINES) {
                throw new IllegalArgumentException("Invalid recipe text line count: " + textLines);
            }
        }
    }

    private record Registration(Category category, Function<ServerLevel, List<RecipeDisplay>> source) {}
}
