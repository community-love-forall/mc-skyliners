package dev.skyliners.client;

import dev.skyliners.radar.OnTheMap;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

interface MapMarker extends OnTheMap {
    void draw(GuiGraphics graphics, int x, int y);

    List<Component> describe(double fromX, double fromZ);
}
