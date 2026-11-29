package net.aquiferic.diversitycore.api.tooltip;

import java.util.Arrays;
import java.util.Set;

/** Controls when an individual line is appended to the item tooltip. */
public final class TooltipVisibility {
    private static final TooltipVisibility ALWAYS = new TooltipVisibility(Mode.ALWAYS, true, Set.of());

    final Mode mode;
    final boolean initiallyVisible;
    final Set<TooltipKey> keys;

    private TooltipVisibility(Mode mode, boolean initiallyVisible, Set<TooltipKey> keys) {
        this.mode = mode;
        this.initiallyVisible = initiallyVisible;
        this.keys = keys;
    }

    public static TooltipVisibility always() {
        return ALWAYS;
    }

    /** Shows the line while every key in the combination is held. */
    public static TooltipVisibility whileHeld(TooltipKey... keys) {
        return new TooltipVisibility(Mode.HELD, false, chord(keys));
    }

    /** Hides the line while every key in the combination is held. */
    public static TooltipVisibility unlessHeld(TooltipKey... keys) {
        return new TooltipVisibility(Mode.HELD, true, chord(keys));
    }

    /** Inverts visibility each time the key combination is pressed in a container screen. */
    public static TooltipVisibility toggle(boolean initiallyVisible, TooltipKey... keys) {
        return new TooltipVisibility(Mode.TOGGLE, initiallyVisible, chord(keys));
    }

    private static Set<TooltipKey> chord(TooltipKey[] keys) {
        if (keys.length == 0) {
            throw new IllegalArgumentException("A tooltip key combination requires at least one key");
        }
        return Set.copyOf(Arrays.asList(keys));
    }

    enum Mode { ALWAYS, HELD, TOGGLE }
}
