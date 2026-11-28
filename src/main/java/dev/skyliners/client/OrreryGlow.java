package dev.skyliners.client;

import dev.skyliners.Skyliners;
import net.minecraft.resources.ResourceLocation;

final class OrreryGlow {
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/misc/orrery_glow.png");
    private static final int WIDTH = 256;
    private static final int HEIGHT = 128;
    static final OrreryBrush.Patch CORONA = patch(0, 0, 64, 64);
    static final OrreryBrush.Patch HALO = patch(64, 0, 64, 64);
    static final OrreryBrush.Patch RAYS = patch(128, 0, 64, 64);
    static final OrreryBrush.Patch SPARKLE = patch(192, 0, 32, 32);
    static final OrreryBrush.Patch LAMP = patch(224, 0, 32, 32);
    static final OrreryBrush.Patch WHITE = patch(200, 40, 16, 16);
    static final OrreryBrush.Patch BOILING = patch(0, 64, 128, 64);

    private OrreryGlow() {
    }

    private static OrreryBrush.Patch patch(int x, int y, int width, int height) {
        return OrreryBrush.Patch.of(x, y, width, height, WIDTH, HEIGHT);
    }
}
