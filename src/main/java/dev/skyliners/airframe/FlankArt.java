package dev.skyliners.airframe;

public final class FlankArt {
    private static final double CREST_FRONT = 28;
    private static final int NAME_GAP = 6;
    private static final double NAME_LONGEST = 100;
    private static final double FLANK_FROM = 40;
    private static final double FLANK_TO = 140;

    private FlankArt() {
    }

    public static int crestFront(ZeppelinSize size) {
        return (int) Math.round(CREST_FRONT * size.scale());
    }

    public static int crestWidth(ZeppelinSize size) {
        return FinArt.BANNER_WIDTH / FinArt.pixelsPerBlock(size) + 2;
    }

    public static int crestHeight(ZeppelinSize size) {
        return FinArt.BANNER_HEIGHT / FinArt.pixelsPerBlock(size) + 2;
    }

    public static int nameFront(ZeppelinSize size) {
        return crestFront(size) + crestWidth(size) + NAME_GAP;
    }

    public static int nameLongest(ZeppelinSize size) {
        return (int) Math.round(NAME_LONGEST * size.scale());
    }

    public static boolean onFlank(Livery.Spot spot) {
        double round = spot.round();
        return round >= FLANK_FROM && round <= FLANK_TO;
    }

    public static double rise(Livery.Spot spot) {
        return Math.toRadians(90 - spot.round()) * spot.radius();
    }

    public static double spread(Livery.Spot spot) {
        double slant = Math.toRadians(90 - spot.round());
        return (Math.abs(Math.sin(slant)) + Math.abs(Math.cos(slant))) / 2;
    }
}
