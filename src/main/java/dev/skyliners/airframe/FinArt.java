package dev.skyliners.airframe;

public final class FinArt {
    public static final int BANNER_WIDTH = 20;
    public static final int BANNER_HEIGHT = 40;

    private FinArt() {
    }

    public static int pixelsPerBlock(ZeppelinSize size) {
        return switch (size) {
            case HALF -> 2;
            case FULL -> 1;
        };
    }

    public static int front(ZeppelinSize size) {
        return (int) Math.round((ZeppelinShape.FIN_TIP_FRONT + ZeppelinShape.FIN_TIP_BACK) / 2 * size.scale()) - rows(size) / 2;
    }

    public static int back(ZeppelinSize size) {
        return front(size) + rows(size);
    }

    public static int pixel(Livery.Spot spot) {
        ZeppelinSize size = spot.size();
        int front = front(size);
        if (Math.abs(spot.across()) >= 0.5 || spot.along() < front || spot.along() >= back(size)) {
            return -1;
        }
        double out = Math.abs(spot.up()) - spot.radius() - (ZeppelinShape.FIN_SPAN * size.scale() - columns(size)) / 2;
        if (out < 0 || out >= columns(size)) {
            return -1;
        }
        int up = (int) Math.floor(out);
        int column = spot.up() > 0 ? columns(size) - 1 - up : up;
        int each = pixelsPerBlock(size);
        return (int) Math.floor(spot.along() - front) * each * BANNER_WIDTH + column * each;
    }

    private static int rows(ZeppelinSize size) {
        return BANNER_HEIGHT / pixelsPerBlock(size);
    }

    private static int columns(ZeppelinSize size) {
        return BANNER_WIDTH / pixelsPerBlock(size);
    }
}
