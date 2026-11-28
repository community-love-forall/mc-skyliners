package dev.skyliners.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class DrawingClock {
    private static final double CATCH_UP = 0.05;
    private static final double SET_RIGHT_AT = 1200;

    private static long ticks;
    private static double gameBefore;
    private static double gameNow;

    private DrawingClock() {
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.isPaused() || !level.tickRateManager().runsNormally()) {
            return;
        }
        ticks++;
        double told = level.getGameTime();
        double behind = told - gameNow;
        if (Math.abs(behind) >= SET_RIGHT_AT) {
            gameBefore = told;
            gameNow = told;
            return;
        }
        gameBefore = gameNow;
        gameNow += 1 + Math.max(-1, behind * CATCH_UP);
    }

    public static double ticks(float partialTick) {
        return ticks + partialTick;
    }

    public static long wholeTicks() {
        return ticks;
    }

    public static double gameTime(float partialTick) {
        return gameBefore + (gameNow - gameBefore) * partialTick;
    }
}
