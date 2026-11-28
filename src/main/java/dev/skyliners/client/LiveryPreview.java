package dev.skyliners.client;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.Livery;
import dev.skyliners.airframe.RocketSilhouette;
import dev.skyliners.airframe.ZeppelinSilhouette;
import dev.skyliners.airframe.ZeppelinSize;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;

final class LiveryPreview {
    private static final int ALONG = 64;
    private static final int UP = 28;
    private static final double SHADE = 0.35;
    private static final double FIN_SHADE = 0.15;
    private static final int CLEAR = 0;
    private static final double FRONT_FIN = 45;
    private static final double BACK_FIN = 135;
    private static final Map<Key, List<Run>> PICTURES = new HashMap<>();

    private LiveryPreview() {
    }

    private static final Map<Livery, List<Run>> ROCKETS = new HashMap<>();

    private record Key(Livery livery, ZeppelinSize size) {
    }

    @FunctionalInterface
    private interface Painter {
        int colour(int cell, int row);
    }

    record Run(double x0, double x1, double y0, double y1, int colour) {
    }

    static List<Run> of(Livery livery, ZeppelinSize size) {
        return PICTURES.computeIfAbsent(new Key(livery, size), key -> paint(key.livery(), key.size()));
    }

    static List<Run> ofRocket(Livery livery) {
        return ROCKETS.computeIfAbsent(livery, LiveryPreview::paintRocket);
    }

    static double aspect(ZeppelinSize size) {
        ZeppelinSilhouette outline = ZeppelinSilhouette.of(size);
        return outline.length() / (2 * outline.reach());
    }

    static double rocketAspect() {
        return RocketSilhouette.height() / (2 * RocketSilhouette.reach());
    }

    private static List<Run> paint(Livery livery, ZeppelinSize size) {
        ZeppelinSilhouette outline = ZeppelinSilhouette.of(size);
        return picture((cell, row) -> colour(livery, size, outline, cell, row, ((row + 0.5) / UP * 2 - 1) * outline.reach()));
    }

    private static List<Run> paintRocket(Livery livery) {
        return picture((cell, row) -> rocketColour(livery, cell, row));
    }

    private static List<Run> picture(Painter painter) {
        List<Run> runs = new ArrayList<>();
        for (int row = 0; row < UP; row++) {
            row(painter, row, runs);
        }
        return List.copyOf(runs);
    }

    private static void row(Painter painter, int row, List<Run> runs) {
        int[] colours = new int[ALONG];
        for (int cell = 0; cell < ALONG; cell++) {
            colours[cell] = painter.colour(cell, row);
        }
        int start = 0;
        for (int cell = 1; cell <= ALONG; cell++) {
            if (cell == ALONG || colours[cell] != colours[start]) {
                run(runs, colours[start], start, cell, row);
                start = cell;
            }
        }
    }

    private static void run(List<Run> runs, int colour, int from, int to, int row) {
        if (colour != CLEAR) {
            runs.add(new Run((double) from / ALONG, (double) to / ALONG, (double) row / UP, (double) (row + 1) / UP, colour));
        }
    }

    private static int colour(Livery livery, ZeppelinSize size, ZeppelinSilhouette outline, int cell, int row, double up) {
        double aft = (ALONG - cell - 0.5) / ALONG * outline.length();
        double radius = outline.hull(aft);
        long seed = BlockPos.asLong(cell, row, 0);
        if (Math.abs(up) <= radius) {
            double across = Math.sqrt(radius * radius - up * up);
            return shaded(livery.colour(new Livery.Spot(aft, up, across, seed, size), false), 1 - SHADE * (1 - across / radius));
        }
        if (Math.abs(up) <= outline.fin(aft)) {
            return shaded(livery.colour(new Livery.Spot(aft, up, 0, seed, size), true), 1 - FIN_SHADE);
        }
        return CLEAR;
    }

    private static int rocketColour(Livery livery, int cell, int row) {
        double height = (cell + 0.5) / ALONG * RocketSilhouette.height();
        double ahead = ((row + 0.5) / UP * 2 - 1) * RocketSilhouette.reach();
        double radius = RocketSilhouette.body(height);
        double share = height / RocketSilhouette.height();
        if (Math.abs(ahead) <= radius) {
            double across = Math.sqrt(radius * radius - ahead * ahead);
            double round = Math.toDegrees(Math.atan2(across, ahead));
            return shaded(livery.rocketColour(rocketSpot(share, round, cell, row), false), 1 - SHADE * (1 - across / radius));
        }
        if (Math.abs(ahead) <= RocketSilhouette.finOut(height) && Math.abs(ahead) >= RocketSilhouette.finIn(height)) {
            double round = ahead > 0 ? FRONT_FIN : BACK_FIN;
            return shaded(livery.rocketColour(rocketSpot(share, round, cell, row), true), 1 - FIN_SHADE);
        }
        return CLEAR;
    }

    private static Livery.RocketSpot rocketSpot(double share, double round, int cell, int row) {
        double scale = SkylinersConfig.SCALE.get();
        int[] stories = RocketSilhouette.stories(scale);
        int band = Livery.RocketSpot.band((int) (share * RocketSilhouette.rows(scale)), stories);
        int cockpit = Livery.RocketSpot.band(stories[stories.length - 1], stories);
        return new Livery.RocketSpot(share, round, band, cockpit, false, BlockPos.asLong(cell, row, 0));
    }

    private static int shaded(int rgb, double light) {
        int red = (int) ((rgb >> 16 & 0xFF) * light);
        int green = (int) ((rgb >> 8 & 0xFF) * light);
        int blue = (int) ((rgb & 0xFF) * light);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }
}
