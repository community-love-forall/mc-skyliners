package dev.skyliners.airframe;

public final class RocketSilhouette {
    public static final int GREENHOUSE_STORY = RocketGreenhouse.STORY;
    public static final int POOL_STORY = RocketPool.STORY;
    public static final int POOL_DEPTH = RocketPool.DEPTH;

    private RocketSilhouette() {
    }

    public static double height() {
        return RocketShape.HEIGHT;
    }

    public static double reach() {
        return RocketShape.FIN_TIP * RocketShape.DIAGONAL;
    }

    public static double body(double height) {
        return RocketShape.radius(height, RocketShape.BASE);
    }

    public static double finOut(double height) {
        return RocketShape.finReach(height) * RocketShape.DIAGONAL;
    }

    public static double finIn(double height) {
        return RocketShape.finInner(height, RocketShape.BASE) * RocketShape.DIAGONAL;
    }

    public static double scaleOf(int headOverFeet) {
        return (headOverFeet - 1) / RocketShape.NOSE_BASE;
    }

    public static double footOut(double scale) {
        return (RocketShape.FIN_FOOT + RocketShape.FIN_TIP) / 2 * RocketShape.DIAGONAL * scale;
    }

    public static int rows(double scale) {
        return RocketLayout.heightRows(scale);
    }

    public static int[] stories(double scale) {
        return RocketLayout.storyRows(scale);
    }
}
