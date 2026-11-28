package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.HyperspaceWake;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class HyperspaceWakes {
    private static final int GATHER_STREAKS = 14;
    private static final double GATHER_FROM = 1.6;
    private static final double GATHER_TO = 0.5;
    private static final double GATHER_FLAT = 0.35;
    private static final int OUT_STREAKS = 120;
    private static final double OUT_SLOWEST = 7;
    private static final double OUT_FASTEST = 11;
    private static final double OUT_STRAY = 0.08;
    private static final double HULL_THICK = 0.2;
    private static final int IN_STREAKS = 80;
    private static final double IN_SPEED = 9;
    private static final double IN_STRAY = 0.6;
    private static final int IN_SPREAD = 6;
    private static final int RING_STREAKS = 72;
    private static final double RING_CLOSES_FROM = 1.5;
    private static final double RING_SPEED = 3.5;
    private static final int FLASHES_ROUND = 6;
    private static final double FLASH_OUT = 0.6;
    private static final int GLITTER = 100;
    private static final double GLITTER_SPEED = 0.35;
    private static final float FLASH_NEAREST = 0.45F;
    private static final int FLASH_TICKS = 14;
    private static final float DECREASED_SHARE = 0.5F;
    static final int SHOWN_LATER = 4;

    private static final List<Wake> WAKES = new ArrayList<>();
    private static WeakReference<ClientLevel> shownIn = new WeakReference<>(null);
    private static double flashBegan;
    private static float flashStrength;

    private static final class Wake {
        private final HyperspaceWake told;
        private final long began;
        @Nullable
        private Vec3 last;

        private Wake(HyperspaceWake told, long began) {
            this.told = told;
            this.began = began;
        }
    }

    private HyperspaceWakes() {
    }

    public static void seen(HyperspaceWake wake) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        if (level != shownIn.get()) {
            WAKES.clear();
            shownIn = new WeakReference<>(level);
        }
        WAKES.add(new Wake(wake, DrawingClock.wholeTicks()));
        HyperspaceStretch.seen(level, wake);
    }

    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level != shownIn.get()) {
            WAKES.clear();
            return;
        }
        long now = DrawingClock.wholeTicks();
        WAKES.removeIf(wake -> now - wake.began > wake.told.ticks() + SHOWN_LATER);
        for (Wake wake : WAKES) {
            int age = (int) (now - wake.began);
            switch (wake.told.stage()) {
                case GATHER -> gather(level, wake, age);
                case INBOUND -> rushIn(level, wake.told, age - SHOWN_LATER);
                case DEPART -> burstOnce(level, wake.told, age, false);
                case ARRIVE -> burstOnce(level, wake.told, age, true);
            }
        }
    }

    private static void burstOnce(ClientLevel level, HyperspaceWake told, int age, boolean arriving) {
        if (age != SHOWN_LATER) {
            return;
        }
        burst(level, told);
        if (arriving) {
            arrive(level, told);
        } else {
            depart(level, told);
        }
    }

    public static void overlay(GuiGraphics graphics, DeltaTracker deltaTracker) {
        ClientLevel level = Minecraft.getInstance().level;
        if (flashStrength <= 0 || level == null || level != shownIn.get()) {
            return;
        }
        float fade = Math.max(0, 1 - (float) (DrawingClock.ticks(deltaTracker.getGameTimeDeltaPartialTick(false)) - flashBegan) / FLASH_TICKS);
        float opacity = flashStrength * fade * fade;
        if (opacity > 0) {
            graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), Math.round(opacity * 255) << 24 | 0xFFFFFF);
        }
    }

    private static void gather(ClientLevel level, Wake wake, int age) {
        HyperspaceWake told = wake.told;
        if (age > told.ticks()) {
            return;
        }
        Vec3 shown = SableClient.toWorld(level, told.aboard());
        Vec3 middle = shown.distanceToSqr(told.aboard()) < 1 ? told.at() : shown;
        Vec3 flying = wake.last == null ? Vec3.ZERO : middle.subtract(wake.last);
        wake.last = middle;
        RandomSource random = level.getRandom();
        int streaks = Math.round(GATHER_STREAKS * (age + 1) / (float) Math.max(1, told.ticks()));
        for (int streak = 0; streak < streaks; streak++) {
            Vec3 from = middle.add(round(random, told.reach() * GATHER_FROM, GATHER_FLAT));
            Vec3 to = middle.add(round(random, told.reach() * GATHER_TO * random.nextDouble(), GATHER_FLAT));
            Vec3 speed = to.subtract(from).scale(1.0 / HyperspaceStreakParticle.MOVE_TICKS).add(flying);
            spawn(level, SkylinersRegistry.HYPERSPACE_STREAK.get(), from, speed);
        }
    }

    private static void rushIn(ClientLevel level, HyperspaceWake told, int age) {
        int lives = HyperspaceStreakParticle.MOVE_TICKS + HyperspaceStreakParticle.LAG;
        int first = told.ticks() - lives - IN_SPREAD;
        if (age < first || age > told.ticks() - lives) {
            return;
        }
        RandomSource random = level.getRandom();
        for (int streak = 0; streak < IN_STREAKS / (IN_SPREAD + 1); streak++) {
            Vec3 to = told.at().add(round(random, told.reach() * FLASH_OUT * random.nextDouble(), HULL_THICK));
            Vec3 way = strayed(random, told.ahead(), IN_STRAY);
            Vec3 speed = way.scale(IN_SPEED);
            spawn(level, SkylinersRegistry.HYPERSPACE_STREAK.get(), to.subtract(speed.scale(HyperspaceStreakParticle.MOVE_TICKS)), speed);
        }
    }

    private static void burst(ClientLevel level, HyperspaceWake told) {
        RandomSource random = level.getRandom();
        float share = share();
        if (share > 0) {
            spawn(level, ParticleTypes.FLASH, told.at(), Vec3.ZERO);
        }
        for (int flash = 0; flash < Math.round(FLASHES_ROUND * share); flash++) {
            double way = (flash + random.nextDouble() * 0.5) * Mth.TWO_PI / FLASHES_ROUND;
            Vec3 at = told.at().add(Math.cos(way) * told.reach() * FLASH_OUT, 0, Math.sin(way) * told.reach() * FLASH_OUT);
            spawn(level, ParticleTypes.FLASH, at, Vec3.ZERO);
        }
        for (int speck = 0; speck < Math.round(GLITTER * share); speck++) {
            Vec3 at = told.at().add(round(random, told.reach() * random.nextDouble(), HULL_THICK));
            Vec3 speed = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(GLITTER_SPEED);
            spawn(level, ParticleTypes.END_ROD, at, speed);
        }
        Vec3 eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float near = (float) Math.max(0, 1 - eye.distanceTo(told.at()) / HyperspaceWake.SEEN_WITHIN);
        flashStrength = FLASH_NEAREST * near * near;
        flashBegan = DrawingClock.ticks(0);
    }

    private static void depart(ClientLevel level, HyperspaceWake told) {
        RandomSource random = level.getRandom();
        for (int streak = 0; streak < OUT_STREAKS; streak++) {
            Vec3 from = told.at().add(round(random, told.reach() * Math.sqrt(random.nextDouble()), HULL_THICK));
            Vec3 speed = strayed(random, told.ahead(), OUT_STRAY).scale(Mth.lerp(random.nextDouble(), OUT_SLOWEST, OUT_FASTEST));
            spawn(level, SkylinersRegistry.HYPERSPACE_STREAK.get(), from, speed);
        }
        ring(level, told, false);
    }

    private static void arrive(ClientLevel level, HyperspaceWake told) {
        ring(level, told, true);
    }

    private static void ring(ClientLevel level, HyperspaceWake told, boolean bursting) {
        RandomSource random = level.getRandom();
        for (int streak = 0; streak < RING_STREAKS; streak++) {
            double way = (streak + random.nextDouble()) * Mth.TWO_PI / RING_STREAKS;
            Vec3 out = new Vec3(Math.cos(way), (random.nextDouble() - 0.5) * HULL_THICK, Math.sin(way));
            double from = told.reach() * (bursting ? 1 : RING_CLOSES_FROM);
            Vec3 speed = bursting ? out.scale(RING_SPEED) : out.scale(-from / HyperspaceStreakParticle.MOVE_TICKS);
            spawn(level, SkylinersRegistry.HYPERSPACE_STREAK.get(), told.at().add(out.scale(from)), speed);
        }
    }

    private static Vec3 round(RandomSource random, double out, double flat) {
        Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian() * flat, random.nextGaussian());
        return way.lengthSqr() < 1e-6 ? Vec3.ZERO : way.normalize().scale(out);
    }

    private static Vec3 strayed(RandomSource random, Vec3 way, double stray) {
        Vec3 off = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5).scale(2 * stray);
        Vec3 strayed = way.add(off);
        return strayed.lengthSqr() < 1e-6 ? way : strayed.normalize();
    }

    private static void spawn(ClientLevel level, ParticleOptions kind, Vec3 at, Vec3 speed) {
        level.addParticle(kind, true, at.x, at.y, at.z, speed.x, speed.y, speed.z);
    }

    private static float share() {
        return switch (Minecraft.getInstance().options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> DECREASED_SHARE;
            case MINIMAL -> 0;
        };
    }
}
