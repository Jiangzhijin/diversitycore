package net.aquiferic.diversitycore.api.tooltip;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.function.IntPredicate;
import org.lwjgl.sdl.SDLScancode;

/** A physical keyboard key, or either side of a modifier. */
public final class TooltipKey {
    public static final TooltipKey SHIFT = new TooltipKey(InputConstants.KEY_LSHIFT, InputConstants.KEY_RSHIFT);
    public static final TooltipKey CTRL = new TooltipKey(InputConstants.KEY_LCONTROL, InputConstants.KEY_RCONTROL);
    public static final TooltipKey ALT = new TooltipKey(InputConstants.KEY_LALT, InputConstants.KEY_RALT);

    private final int primary;
    private final int alternate;

    private TooltipKey(int primary, int alternate) {
        this.primary = primary;
        this.alternate = alternate;
    }

    /** Accepts an SDL scancode, such as an {@code InputConstants.KEY_*} constant. */
    public static TooltipKey key(int scancode) {
        if (scancode <= SDLScancode.SDL_SCANCODE_UNKNOWN || scancode >= SDLScancode.SDL_SCANCODE_COUNT) {
            throw new IllegalArgumentException("Invalid SDL keyboard scancode: " + scancode);
        }
        return new TooltipKey(scancode, SDLScancode.SDL_SCANCODE_UNKNOWN);
    }

    boolean isDown(IntPredicate isKeyDown) {
        return isKeyDown.test(primary)
                || (alternate != SDLScancode.SDL_SCANCODE_UNKNOWN && isKeyDown.test(alternate));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof TooltipKey key && primary == key.primary && alternate == key.alternate;
    }

    @Override
    public int hashCode() {
        return 31 * primary + alternate;
    }
}
