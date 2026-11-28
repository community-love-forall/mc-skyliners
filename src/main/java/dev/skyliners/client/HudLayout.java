package dev.skyliners.client;

import javax.annotation.Nullable;

record HudLayout(VisorCurve curve, float chatWidth, float chatHeight, boolean subtitles, float bossBars, float edge) {
    private static final float CHAT_BOTTOM = 40;
    private static final float CHAT_PADDING = 13;
    private static final float SUBTITLES_WIDTH = 200;
    private static final float SUBTITLES_HEIGHT = 50;
    private static final float SUBTITLES_BOTTOM = 30;
    private static final float MARGIN = 2;
    private static final float GAP = 4;
    private static final int FIT_STEPS = 4;

    record Box(float left, float top, float right, float bottom) {
        Box at(Point origin) {
            return new Box(origin.x() + left, origin.y() + top, origin.x() + right, origin.y() + bottom);
        }

        Box scaled(float by) {
            return new Box(left * by, top * by, right * by, bottom * by);
        }

        Box grown(float by) {
            return new Box(left - by, top - by, right + by, bottom + by);
        }

        boolean overlaps(Box other) {
            return left < other.right && other.left < right && top < other.bottom && other.top < bottom;
        }
    }

    record Point(float x, float y) {
    }

    record Placement(Point speed, Point altitude, Point heading, Point attitude) {
    }

    private enum Edge {
        LEFT, TOP, RIGHT, BOTTOM;

        float of(Box box) {
            return switch (this) {
                case LEFT -> box.left();
                case TOP -> box.top();
                case RIGHT -> box.right();
                case BOTTOM -> box.bottom();
            };
        }
    }

    Placement place(Box speed, Box altitude, Box heading, Box attitude) {
        float middle = curve.width() / 2;
        float height = curve.height();
        Point centre = new Point(middle, height / 2);
        Point headingAt = fit(heading, null, middle, Edge.TOP, Math.max(MARGIN, bossBars + GAP));
        float left = Math.max(MARGIN, edge);
        float right = curve.width() - left;
        Point speedAt = fit(speed, Edge.LEFT, left, null, height / 2);
        Point altitudeAt = fit(altitude, Edge.RIGHT, right, null, height / 2);
        float above = height;
        if (onScreen(speed, speedAt).overlaps(chat())) {
            above = Math.min(above, chat().top() - GAP);
        }
        if (subtitles && onScreen(altitude, altitudeAt).overlaps(subtitleBox())) {
            above = Math.min(above, subtitleBox().top() - GAP);
        }
        if (above < height) {
            speedAt = fit(speed, Edge.LEFT, left, Edge.BOTTOM, above);
            altitudeAt = fit(altitude, Edge.RIGHT, right, Edge.BOTTOM, above);
        }
        if (onScreen(speed, speedAt).top() < MARGIN || onScreen(altitude, altitudeAt).top() < MARGIN) {
            speedAt = fit(speed, Edge.LEFT, left, Edge.TOP, MARGIN);
            altitudeAt = fit(altitude, Edge.RIGHT, right, Edge.TOP, MARGIN);
        }
        return new Placement(speedAt, altitudeAt, headingAt, centre);
    }

    private Point fit(Box reach, @Nullable Edge across, float x, @Nullable Edge down, float y) {
        Point at = new Point(across == null ? x : x - across.of(reach), down == null ? y : y - down.of(reach));
        for (int step = 0; step < FIT_STEPS; step++) {
            Box bent = onScreen(reach, at);
            at = new Point(across == null ? at.x() : at.x() + x - across.of(bent), down == null ? at.y() : at.y() + y - down.of(bent));
        }
        return at;
    }

    private Box onScreen(Box reach, Point origin) {
        return curve.bent(reach.at(origin));
    }

    private Box chat() {
        float bottom = curve.height() - CHAT_BOTTOM;
        return new Box(0, bottom - chatHeight, chatWidth + CHAT_PADDING, bottom);
    }

    private Box subtitleBox() {
        float width = curve.width();
        float bottom = curve.height() - SUBTITLES_BOTTOM;
        return new Box(width - SUBTITLES_WIDTH, bottom - SUBTITLES_HEIGHT, width, bottom);
    }
}
