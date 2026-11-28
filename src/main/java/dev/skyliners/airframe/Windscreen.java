package dev.skyliners.airframe;

import static dev.skyliners.airframe.AirframeShape.*;

public final class Windscreen {
    static final double LOW = 0.56 * HEIGHT;
    static final double HIGH = 0.78 * HEIGHT;
    static final double EYES = 0.63 * HEIGHT;
    static final double REAR = 0.72 * NOSE_LENGTH;
    static final double EYE_HEIGHT = 1.62;
    static final double[] SIDE_POSTS = {70, 88};
    static final double POST_TOLERANCE = 15;

    private Windscreen() {
    }

    static boolean covers(double y, double z) {
        return y >= LOW && y <= HIGH && z <= REAR;
    }

    static int deckRow(double scale) {
        return (int) Math.round(EYES * scale - EYE_HEIGHT) - 1;
    }
}
