package dev.skyliners.client;

import dev.skyliners.airframe.Livery;
import dev.skyliners.airframe.ZeppelinSize;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

interface PaintOverlay {
    int colour(Livery.Spot spot, boolean fabric, Livery under);

    double from();

    double to();

    @FunctionalInterface
    interface Source {
        List<PaintOverlay> overlays(ClientLevel level, BoundingBox box, ZeppelinSize size);
    }
}
