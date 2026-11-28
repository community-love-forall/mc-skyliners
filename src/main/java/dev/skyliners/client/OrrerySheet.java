package dev.skyliners.client;

import dev.skyliners.Skyliners;
import net.minecraft.resources.ResourceLocation;

final class OrrerySheet {
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/misc/orrery_sheet.png");
    private static final int WIDTH = 256;
    private static final int HEIGHT = 128;
    static final OrreryBrush.Patch SUN = patch(0, 0, 64, 32);
    static final OrreryBrush.Patch JUPITER = patch(64, 0, 64, 32);
    static final OrreryBrush.Patch SATURN = patch(128, 0, 64, 32);
    static final OrreryBrush.Patch EARTH = patch(192, 0, 32, 16);
    static final OrreryBrush.Patch VENUS = patch(224, 0, 32, 16);
    static final OrreryBrush.Patch MARS = patch(192, 16, 32, 16);
    static final OrreryBrush.Patch MERCURY = patch(224, 16, 32, 16);
    static final OrreryBrush.Patch MOON = patch(0, 32, 32, 16);
    static final OrreryBrush.Patch RING = patch(32, 32, 128, 8);
    static final OrreryBrush.Patch BRASS = patch(160, 32, 32, 32);
    static final OrreryBrush.Patch STEEL = patch(192, 32, 32, 32);
    static final OrreryBrush.Patch GUNMETAL = patch(224, 32, 32, 32);
    static final OrreryBrush.Patch BIG_GEAR = patch(0, 64, 64, 64);
    static final OrreryBrush.Patch SMALL_GEAR = patch(64, 64, 64, 64);
    static final OrreryBrush.Patch LAMP_WINDOW = patch(128, 64, 16, 16);

    private OrrerySheet() {
    }

    private static OrreryBrush.Patch patch(int x, int y, int width, int height) {
        return OrreryBrush.Patch.of(x, y, width, height, WIDTH, HEIGHT);
    }
}
