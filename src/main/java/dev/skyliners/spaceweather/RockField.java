package dev.skyliners.spaceweather;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class RockField {
    private static final long SALT = 0x2A57E401DL;
    private static final int TOLD_ROCKS = 8;
    private static final int STORM_ROCKS = 36;
    private static final int GIANT_TOLD_ROCKS = 4;
    private static final int GIANT_STORM_ROCKS = 16;
    private static final double FAR_NEAREST = 420;
    private static final double FAR_FARTHEST = 600;
    private static final double FAR_ACROSS = 300;
    private static final double FAR_SMALLEST = 16;
    private static final double FAR_BIGGEST = 34;
    private static final double FAR_SPEED = 14;
    private static final double FAR_PASSES_NEAREST = 280;
    private static final double FAR_DRIFTS_ON = 1200;
    private static final double SMALLEST = 2;
    private static final double BIGGEST = 14;
    private static final double SLOWEST = 25;
    private static final double FASTEST = 60;
    private static final double NEAREST = 30;
    private static final double FARTHEST = 260;
    public static final double PATH = 1600;
    private static final double STRAY = 25;
    private static final double STRAY_UP = 15;
    private static final double FAR_STRAY = 40;
    private static final double FAR_STRAY_UP = 10;
    private static final double TICKS = 20;

    private RockField() {
    }

    public record Rock(int id, double born, Vec3 passing, Vec3 way, double speed, double path, double size, long seed) {
        public double life() {
            return path / speed * TICKS;
        }

        public double age(double since) {
            return (since - born) / life();
        }

        public boolean flying(double since) {
            double age = age(since);
            return age > 0 && age < 1;
        }

        public Vec3 at(Vec3 anchor, double since) {
            return anchor.add(passing).add(way.scale((age(since) - 0.5) * path));
        }
    }

    public static List<Rock> of(SpaceWeatherShown told) {
        List<Rock> rocks = new ArrayList<>();
        boolean giant = told.kind() == SpaceWeather.Kind.GIANT_ASTEROID;
        if (told.kind() != SpaceWeather.Kind.ASTEROID_STORM && !giant) {
            return rocks;
        }
        RandomSource random = RandomSource.create(told.seed() ^ SALT);
        Vec3 out = SpaceWeather.toward(told.from());
        far(random, out, told, giant ? GIANT_TOLD_ROCKS : TOLD_ROCKS, rocks);
        passing(random, out, told, giant ? GIANT_STORM_ROCKS : STORM_ROCKS, rocks);
        return rocks;
    }

    private static void far(RandomSource random, Vec3 out, SpaceWeatherShown told, int count, List<Rock> rocks) {
        for (int i = 0; i < count; i++) {
            Vec3 across = new Vec3(-out.z, 0, out.x);
            double off = Mth.lerp(random.nextDouble(), FAR_NEAREST, FAR_FARTHEST);
            Vec3 drawnIn = out.scale(off).add(across.scale((random.nextDouble() * 2 - 1) * FAR_ACROSS)).add(0, (random.nextDouble() - 0.3) * off * 0.15, 0);
            Vec3 way = strayed(random, out.reverse(), FAR_STRAY, FAR_STRAY_UP);
            double size = Mth.lerp(random.nextDouble(), FAR_SMALLEST, FAR_BIGGEST);
            double drift = FAR_SPEED * (told.warningTicks() + told.stormTicks()) / TICKS;
            Vec3 passing = passingClear(drawnIn, way).add(way.scale(FAR_DRIFTS_ON / 2));
            rocks.add(new Rock(rocks.size(), 0, passing, way, FAR_SPEED, drift + FAR_DRIFTS_ON, size, random.nextLong()));
        }
    }

    private static Vec3 passingClear(Vec3 spot, Vec3 way) {
        Vec3 nearest = spot.subtract(way.scale(spot.dot(way)));
        double off = nearest.length();
        if (off >= FAR_PASSES_NEAREST) {
            return spot;
        }
        Vec3 aside = off > 1e-6 ? nearest.scale(1 / off) : new Vec3(-way.z, 0, way.x).normalize();
        return spot.add(aside.scale(FAR_PASSES_NEAREST - off));
    }

    private static void passing(RandomSource random, Vec3 out, SpaceWeatherShown told, int count, List<Rock> rocks) {
        for (int i = 0; i < count; i++) {
            Vec3 way = strayed(random, out.reverse(), STRAY, STRAY_UP);
            double speed = Mth.lerp(random.nextDouble(), SLOWEST, FASTEST);
            double halfLife = PATH / 2 / speed * TICKS;
            double first = Math.max(told.warningTicks(), halfLife);
            double nearest = Mth.lerp(random.nextDouble(), first, Math.max(first, told.warningTicks() + told.stormTicks()));
            double size = Mth.lerp(random.nextDouble() * random.nextDouble(), SMALLEST, BIGGEST);
            rocks.add(new Rock(rocks.size(), nearest - halfLife, beside(random, way, NEAREST, FARTHEST), way, speed, PATH, size, random.nextLong()));
        }
    }

    private static Vec3 strayed(RandomSource random, Vec3 way, double round, double up) {
        return way.yRot((float) Math.toRadians((random.nextDouble() * 2 - 1) * round))
            .add(0, Math.sin(Math.toRadians((random.nextDouble() * 2 - 1) * up)), 0).normalize();
    }

    private static Vec3 beside(RandomSource random, Vec3 way, double nearest, double farthest) {
        Vec3 side = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5);
        Vec3 across = side.subtract(way.scale(side.dot(way)));
        if (across.lengthSqr() < 1e-6) {
            across = new Vec3(-way.z, 0, way.x);
        }
        return across.normalize().scale(Mth.lerp(Math.sqrt(random.nextDouble()), nearest, farthest));
    }
}
