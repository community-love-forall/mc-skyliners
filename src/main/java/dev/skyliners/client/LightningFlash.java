package dev.skyliners.client;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class LightningFlash {
    private static final int FLASH_TICKS = 6;
    private static final int FLASH_ALPHA = 235;
    private static final int[][] FLICKERS = {{8, 10}, {13, 15}};
    private static final int FLICKER_ALPHA = 170;
    private static final int STATIC_TICKS = 30;
    private static int since = Integer.MAX_VALUE;

    private LightningFlash() {
    }

    public static void struck() {
        since = 0;
    }

    public static void tick(ClientTickEvent.Post event) {
        if (since < Integer.MAX_VALUE) {
            since++;
        }
    }

    static boolean screensStatic() {
        return since < STATIC_TICKS;
    }

    public static void overlay(GuiGraphics graphics, DeltaTracker deltaTracker) {
        if (since > FLICKERS[FLICKERS.length - 1][1]) {
            return;
        }
        float t = since + deltaTracker.getGameTimeDeltaPartialTick(false);
        int colour = flash(t);
        if (colour != 0) {
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), colour);
        }
    }

    private static int flash(float t) {
        if (t < FLASH_TICKS) {
            int alpha = Math.round(FLASH_ALPHA * (1 - t / FLASH_TICKS));
            return alpha << 24 | 0xFFFFFF;
        }
        for (int[] flicker : FLICKERS) {
            if (t >= flicker[0] && t < flicker[1]) {
                return FLICKER_ALPHA << 24;
            }
        }
        return 0;
    }
}
