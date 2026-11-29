package net.aquiferic.diversitycore.api.tooltip;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntPredicate;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

/**
 * Adds text to item tooltips on the physical client. Register in an enqueued client setup task
 * or on the client main thread during play. The target item need not be registered yet.
 */
public final class ItemTooltips {
    private static final Map<Identifier, List<Line>> LINES = new HashMap<>();
    private static final Map<Set<TooltipKey>, ToggleState> TOGGLES = new HashMap<>();

    private ItemTooltips() {}

    public static void add(Identifier itemId, Component text) {
        add(itemId, TooltipVisibility.always(), text);
    }

    public static void add(Identifier itemId, TooltipVisibility visibility, Component text) {
        Objects.requireNonNull(text, "text");
        register(itemId, visibility, (stack, display) -> text.copy());
    }

    /**
     * Formats a line from the stack being inspected. Treat the stack as read-only
     * and return {@code null} to skip the line.
     */
    public static void add(Identifier itemId, TooltipVisibility visibility,
            Function<? super ItemStack, ? extends @Nullable Component> formatter) {
        Objects.requireNonNull(formatter, "formatter");
        register(itemId, visibility, (stack, display) -> formatter.apply(stack));
    }

    /** Formats a component from the current stack when the component is present and visible. */
    public static <T> void addComponent(Identifier itemId, TooltipVisibility visibility, DataComponentType<T> type,
            Function<? super T, ? extends @Nullable Component> formatter) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(formatter, "formatter");
        register(itemId, visibility, (stack, display) -> {
            if (!display.shows(type)) {
                return null;
            }
            T value = stack.get(type);
            return value == null ? null : formatter.apply(value);
        });
    }

    private static void register(Identifier itemId, TooltipVisibility visibility,
            BiFunction<ItemStack, TooltipDisplay, @Nullable Component> formatter) {
        Objects.requireNonNull(itemId, "itemId");
        Objects.requireNonNull(visibility, "visibility");
        if (visibility.mode == TooltipVisibility.Mode.TOGGLE) {
            TOGGLES.computeIfAbsent(visibility.keys, keys -> new ToggleState());
        }
        LINES.computeIfAbsent(itemId, id -> new ArrayList<>()).add(new Line(visibility, formatter));
    }

    static void append(Identifier itemId, ItemStack stack, TooltipDisplay display, IntPredicate isKeyDown,
            List<Component> tooltip) {
        List<Line> lines = LINES.get(itemId);
        if (lines == null) {
            return;
        }
        // A formatter may register another line on the client thread.
        for (int index = 0, size = lines.size(); index < size; index++) {
            Line line = lines.get(index);
            if (isVisible(line.visibility(), isKeyDown)) {
                Component text = line.formatter().apply(stack, display);
                if (text != null) {
                    tooltip.add(text);
                }
            }
        }
    }

    private static boolean isVisible(TooltipVisibility visibility, IntPredicate isKeyDown) {
        return switch (visibility.mode) {
            case ALWAYS -> true;
            case HELD -> visibility.initiallyVisible != keysDown(visibility.keys, isKeyDown);
            case TOGGLE -> visibility.initiallyVisible != TOGGLES.get(visibility.keys).inverted;
        };
    }

    static void sampleToggles(IntPredicate isKeyDown) {
        TOGGLES.forEach((keys, state) -> state.sample(keysDown(keys, isKeyDown)));
    }

    static void suspendToggles() {
        TOGGLES.values().forEach(state -> state.sampled = false);
    }

    static void resetToggles() {
        for (ToggleState state : TOGGLES.values()) {
            state.sampled = false;
            state.inverted = false;
        }
    }

    private static boolean keysDown(Set<TooltipKey> keys, IntPredicate isKeyDown) {
        return keys.stream().allMatch(key -> key.isDown(isKeyDown));
    }

    private record Line(TooltipVisibility visibility,
            BiFunction<ItemStack, TooltipDisplay, @Nullable Component> formatter) {}

    private static final class ToggleState {
        private boolean sampled;
        private boolean wasDown;
        private boolean inverted;

        private void sample(boolean down) {
            if (sampled && down && !wasDown) {
                inverted = !inverted;
            }
            wasDown = down;
            sampled = true;
        }
    }
}
