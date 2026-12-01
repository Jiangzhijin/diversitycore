package net.aquiferic.diversitycore.client.screen;

import net.aquiferic.diversitycore.DiversityCore;
import net.aquiferic.diversitycore.util.QS;
import net.minecraft.resources.Identifier;

public final class GuiSprites {
    public static final Identifier TEXTURE = QS.idt(DiversityCore.MODID, "textures/gui/widgets.png");

    public static final int TEXTURE_WIDTH = 256;
    public static final int TEXTURE_HEIGHT = 256;

    public static final NineSlice PANEL = new NineSlice(new Region(0, 0, 12, 12), 4, 4, 4, 4);
    public static final Region SLOT = new Region(0, 16, 18, 18);
    public static final Region BIG_SLOT = new Region(18, 16, 26, 26);
    public static final Region PLAYER_INVENTORY = new Region(0, 48, 162, 76);
    public static final VerticalBar EMPTY_BAR_VERTICAL = new VerticalBar(new Region(48, 0, 8, 12), 4, 4);
    public static final VerticalBar ENERGY_BAR_VERTICAL = new VerticalBar(new Region(56, 0, 8, 12), 4 ,4);
    public static final Region ARROW_EMPTY = new Region(48, 16, 24, 16);
    public static final Region ARROW_FILLED = new Region(80, 16, 24, 16);
    public static final Region BURN_EMPTY = new Region(48, 32, 14, 14);
    public static final Region BURN_FILLED = new Region(64, 32, 14, 14);


    public record Region(int x, int y, int width, int height) {}
    public record NineSlice(Region region, int left, int top, int right, int bottom) {}
    public record VerticalBar(Region region, int top, int bottom) {}
}
