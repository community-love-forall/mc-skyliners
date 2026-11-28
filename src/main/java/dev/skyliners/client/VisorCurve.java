package dev.skyliners.client;

import dev.skyliners.client.HudLayout.Box;

record VisorCurve(float width, float height, float unit) {
    private static final float BULGE = 0.1F;
    private static final float PATCH_RADIUS = 400;
    private static final int BOUNDS_STEPS = 4;

    void bend(float x, float y, Box area, float[] out) {
        float middleX = width / 2;
        float middleY = height / 2;
        float reachSquared = middleX * middleX + middleY * middleY;
        float outX = x - middleX;
        float outY = y - middleY;
        float drawnIn = 1 - BULGE * (outX * outX + outY * outY) / reachSquared;
        float partX = (area.left() + area.right()) / 2 - middleX;
        float partY = (area.top() + area.bottom()) / 2 - middleY;
        float offX = outX - partX;
        float offY = outY - partY;
        float patch = (offX * offX + offY * offY) / (unit * PATCH_RADIUS * (float) Math.sqrt(reachSquared));
        out[0] = middleX + outX * drawnIn - partX * patch;
        out[1] = middleY + outY * drawnIn - partY * patch;
    }

    Box bent(Box area) {
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        float[] point = new float[2];
        for (int step = 0; step <= BOUNDS_STEPS; step++) {
            float across = area.left() + (area.right() - area.left()) * step / BOUNDS_STEPS;
            float down = area.top() + (area.bottom() - area.top()) * step / BOUNDS_STEPS;
            include(bounds, across, area.top(), area, point);
            include(bounds, across, area.bottom(), area, point);
            include(bounds, area.left(), down, area, point);
            include(bounds, area.right(), down, area, point);
        }
        return new Box(bounds[0], bounds[1], bounds[2], bounds[3]);
    }

    private void include(float[] bounds, float x, float y, Box area, float[] point) {
        bend(x, y, area, point);
        bounds[0] = Math.min(bounds[0], point[0]);
        bounds[1] = Math.min(bounds[1], point[1]);
        bounds[2] = Math.max(bounds[2], point[0]);
        bounds[3] = Math.max(bounds[3], point[1]);
    }
}
