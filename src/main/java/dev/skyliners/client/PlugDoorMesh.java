package dev.skyliners.client;

import dev.skyliners.block.PlugDoorBlock;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

final class PlugDoorMesh {
    private static final int PX = 16;
    private static final int WIDE = PlugDoorBlock.COLUMNS * PX;
    private static final int PANEL_IN = PX - PlugDoorBlock.THICKNESS;
    private static final int PANEL_OUT = PX - 2;
    private static final int GLASS = PX - 1;
    private static final int FOOT_INSET = 2;
    private static final double FOOT_CORNER = 12;
    private static final double SHOULDER = 12;
    private static final int WINDOW_TOP = 8;
    private static final int WINDOW_DROP = 4;
    private static final int WINDOW_SIDES = 5;
    private static final double OPENING = 1.9;
    private static final double FRAME = 2.6;
    private static final int HANDLE_BELOW_WINDOW = 13;
    private static final int HANDLE = 1;
    private static final double REVEAL = 3;
    private static final float PANEL_SHADE = 0.8F;
    private static final float FOOT_SHADE = 0.72F;
    private static final float FACING_UP = 1;
    private static final float FACING_ACROSS = 0.88F;
    private static final float FACING_DOWN = 0.76F;
    private static final int GLASS_X = 8;
    private static final int GLASS_ABOVE = 5;

    enum Side {
        OUTSIDE,
        INSIDE,
        EDGE
    }

    record Quad(Side side, float[] corners, float nx, float ny, float nz, int column, int row, float shade, boolean glass) {
        boolean faces(Vector3f point) {
            if (nz != 0) {
                return (point.z - corners[2]) * nz > 0;
            }
            return nx != 0 ? (point.x - corners[0]) * nx > 0 : (point.y - corners[1]) * ny > 0;
        }
    }

    private static final Map<PlugDoorBlock.Hinge, Map<Integer, List<Quad>>> CACHE = new EnumMap<>(PlugDoorBlock.Hinge.class);

    private PlugDoorMesh() {
    }

    static synchronized List<Quad> of(PlugDoorBlock.Hinge hinge, int rows) {
        return CACHE.computeIfAbsent(hinge, h -> new HashMap<>()).computeIfAbsent(rows, r -> new Builder(hinge, r).build());
    }

    private static double window(int x, int y, int top) {
        double dx = Math.max(Math.abs(x - 15.5) - 1.5, 0);
        double dy = Math.max(Math.max(top - y, y - top - WINDOW_SIDES), 0);
        return Math.hypot(dx, dy);
    }

    private static int windowTop(int rows) {
        return WINDOW_TOP + WINDOW_DROP * (rows - 2);
    }

    private static double rounded(double t) {
        return Math.sin(Math.PI / 2 * Math.clamp(t, 0, 1));
    }

    private static double inFromFoot(double x, double y, int tall) {
        double qx = Math.abs(x - WIDE / 2.0) - (WIDE / 2.0 - FOOT_INSET - FOOT_CORNER);
        double qy = Math.abs(y - tall / 2.0) - (tall / 2.0 - FOOT_INSET - FOOT_CORNER);
        double outside = Math.hypot(Math.max(qx, 0), Math.max(qy, 0));
        return FOOT_CORNER - outside - Math.min(Math.max(qx, qy), 0);
    }

    private static float stepShade(int height) {
        return height == 0 ? PANEL_SHADE : FOOT_SHADE + (1 - FOOT_SHADE) * (height - 1) / (PlugDoorBlock.LINING - 1);
    }

    private static final class Builder {
        private final boolean mirrored;
        private final int tall;
        private final int windowTop;
        private final int[][] inner;
        private final int[][] outer;
        private final boolean[][] open;
        private final List<Quad> quads = new ArrayList<>();

        Builder(PlugDoorBlock.Hinge hinge, int rows) {
            mirrored = hinge == PlugDoorBlock.Hinge.RIGHT;
            tall = rows * PX;
            inner = new int[WIDE][tall];
            outer = new int[WIDE][tall];
            open = new boolean[WIDE][tall];
            boolean top = hinge == PlugDoorBlock.Hinge.TOP;
            windowTop = windowTop(rows);
            int handleY = top ? tall - 6 : windowTop + HANDLE_BELOW_WINDOW;
            int handleFrom = top ? 12 : 21;
            int handleTo = top ? 19 : 27;
            int flagFrom = top ? handleTo + 2 : handleFrom - 4;
            boolean[][] handle = new boolean[WIDE][tall];
            boolean[][] flag = new boolean[WIDE][tall];
            int[][] lining = new int[WIDE][tall];
            int handleTop = 0;
            int flagTop = 0;
            for (int x = 0; x < WIDE; x++) {
                for (int y = 0; y < tall; y++) {
                    int px = picture(x);
                    int py = tall - 1 - y;
                    double window = window(px, py, windowTop);
                    double foot = inFromFoot(px + 0.5, py + 0.5, tall);
                    lining[x][y] = window <= FRAME || foot <= 0 ? 0
                        : (int) Math.round(PlugDoorBlock.LINING * Math.min(rounded(foot / SHOULDER), rounded((window - FRAME) / REVEAL)));
                    boolean level = Math.abs(py - handleY) <= 1;
                    handle[x][y] = level && px >= handleFrom && px <= handleTo;
                    flag[x][y] = level && px >= flagFrom && px <= flagFrom + 1;
                    handleTop = handle[x][y] ? Math.max(handleTop, lining[x][y] + HANDLE) : handleTop;
                    flagTop = flag[x][y] ? Math.max(flagTop, lining[x][y]) : flagTop;
                    open[x][y] = window <= OPENING;
                    int edge = Math.min(Math.min(px, WIDE - 1 - px), Math.min(py, tall - 1 - py));
                    outer[x][y] = edge == 0 ? PANEL_OUT : edge == 1 || handle[x][y] ? PANEL_OUT + 1 : PX;
                }
            }
            handleTop = Math.min(handleTop, PlugDoorBlock.LINING);
            for (int x = 0; x < WIDE; x++) {
                for (int y = 0; y < tall; y++) {
                    inner[x][y] = PANEL_IN - (handle[x][y] ? handleTop : flag[x][y] ? flagTop : lining[x][y]);
                }
            }
        }

        private int picture(int x) {
            return mirrored ? WIDE - 1 - x : x;
        }

        List<Quad> build() {
            faces((x, y) -> open[x][y] ? -1 : inner[x][y], Side.INSIDE, -1, false);
            faces((x, y) -> open[x][y] ? -1 : outer[x][y], Side.OUTSIDE, 1, false);
            faces((x, y) -> open[x][y] ? GLASS : -1, Side.INSIDE, -1, true);
            faces((x, y) -> open[x][y] ? GLASS : -1, Side.OUTSIDE, 1, true);
            for (int[] way : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                walls(way[0], way[1]);
            }
            return List.copyOf(quads);
        }

        @FunctionalInterface
        private interface Depths {
            int at(int x, int y);
        }

        private void faces(Depths depths, Side side, int facing, boolean glass) {
            for (int column = 0; column < PlugDoorBlock.COLUMNS; column++) {
                for (int row = 0; row < tall / PX; row++) {
                    Map<Long, Integer> runs = new HashMap<>();
                    for (int y = row * PX; y <= (row + 1) * PX; y++) {
                        Map<Long, Integer> next = runsAcross(depths, column, row, y, runs);
                        faceEndedRuns(runs, next, side, y, facing, column, row, glass);
                        runs = next;
                    }
                }
            }
        }

        private Map<Long, Integer> runsAcross(Depths depths, int column, int row, int y, Map<Long, Integer> runs) {
            Map<Long, Integer> next = new HashMap<>();
            for (int x = column * PX; y < (row + 1) * PX && x < (column + 1) * PX; x++) {
                int z = depths.at(x, y);
                if (z < 0) {
                    continue;
                }
                int from = x;
                while (x + 1 < (column + 1) * PX && depths.at(x + 1, y) == z) {
                    x++;
                }
                long run = (long) z << 40 | (long) from << 20 | (x + 1);
                next.put(run, runs.getOrDefault(run, y));
            }
            return next;
        }

        private void faceEndedRuns(Map<Long, Integer> runs, Map<Long, Integer> next, Side side, int y, int facing, int column, int row, boolean glass) {
            for (Map.Entry<Long, Integer> run : runs.entrySet()) {
                if (!next.containsKey(run.getKey())) {
                    long key = run.getKey();
                    int z = (int) (key >> 40);
                    face(side, (int) (key >> 20) & 0xFFFFF, run.getValue(), (int) key & 0xFFFFF, y, z, facing, column, row, glass);
                }
            }
        }

        private void face(Side side, int x0, int y0, int x1, int y1, int z, int facing, int column, int row, boolean glass) {
            float shade = glass ? 1 : facing > 0 ? (z == PANEL_OUT ? PANEL_SHADE : 1) : stepShade(PANEL_IN - z);
            int[] xs = facing > 0 ? new int[]{x0, x1, x1, x0} : new int[]{x0, x0, x1, x1};
            int[] ys = facing > 0 ? new int[]{y0, y0, y1, y1} : new int[]{y0, y1, y1, y0};
            float[] corners = new float[20];
            for (int i = 0; i < 4; i++) {
                corners[i * 5] = b(xs[i]);
                corners[i * 5 + 1] = b(ys[i]);
                corners[i * 5 + 2] = b(z);
                corners[i * 5 + 3] = glass ? glassU(xs[i]) : u(xs[i]);
                corners[i * 5 + 4] = glass ? glassV(ys[i]) : v(ys[i]);
            }
            quads.add(new Quad(side, corners, 0, 0, facing, column, row, shade, glass));
        }

        private float glassU(int x) {
            return ((mirrored ? WIDE - x : x) - GLASS_X) / (float) PX;
        }

        private float glassV(int y) {
            return (tall - y - windowTop + GLASS_ABOVE) / (float) PX;
        }

        private void walls(int dx, int dy) {
            boolean across = dx != 0;
            int lines = across ? WIDE : tall;
            int along = across ? tall : WIDE;
            for (int line = 0; line < lines; line++) {
                Map<Wall, Integer> runs = new HashMap<>();
                for (int step = 0; step <= along; step++) {
                    List<Wall> here = step == along ? List.of() : across ? walls(line, step, dx, dy) : walls(step, line, dx, dy);
                    boolean blockEdge = step % PX == 0;
                    closeWalls(runs, here, blockEdge, line, step, dx, dy);
                    for (Wall wall : here) {
                        runs.putIfAbsent(wall, step);
                    }
                }
            }
        }

        private void closeWalls(Map<Wall, Integer> runs, List<Wall> here, boolean blockEdge, int line, int step, int dx, int dy) {
            for (Map.Entry<Wall, Integer> run : new ArrayList<>(runs.entrySet())) {
                if (blockEdge || !here.contains(run.getKey())) {
                    wall(run.getKey(), line, run.getValue(), step, dx, dy);
                    runs.remove(run.getKey());
                }
            }
        }

        private record Wall(Side side, int z0, int z1, float shade) {
        }

        private List<Wall> walls(int x, int y, int dx, int dy) {
            if (open[x][y]) {
                return List.of();
            }
            int nx = x + dx;
            int ny = y + dy;
            int in = inner[x][y];
            int out = outer[x][y];
            if (nx < 0 || ny < 0 || nx >= WIDE || ny >= tall) {
                return List.of(new Wall(Side.EDGE, in, out, 1));
            }
            float facing = dy > 0 ? FACING_UP : dy < 0 ? FACING_DOWN : FACING_ACROSS;
            float shade = stepShade(PANEL_IN - in) * facing;
            if (open[nx][ny]) {
                return List.of(new Wall(Side.INSIDE, in, PANEL_OUT, shade), new Wall(Side.OUTSIDE, PANEL_OUT, out, 1));
            }
            List<Wall> walls = new ArrayList<>(2);
            if (in < inner[nx][ny]) {
                walls.add(new Wall(Side.INSIDE, in, inner[nx][ny], shade));
            }
            if (out > outer[nx][ny]) {
                walls.add(new Wall(Side.OUTSIDE, outer[nx][ny], out, 1));
            }
            return walls;
        }

        private void wall(Wall wall, int line, int from, int to, int dx, int dy) {
            float[] corners;
            if (dx != 0) {
                int at = dx > 0 ? line + 1 : line;
                float u = u(line + 0.5F);
                corners = new float[]{
                    b(at), b(from), b(wall.z0()), u, v(from),
                    b(at), b(to), b(wall.z0()), u, v(to),
                    b(at), b(to), b(wall.z1()), u, v(to),
                    b(at), b(from), b(wall.z1()), u, v(from),
                };
            } else {
                int at = dy > 0 ? line + 1 : line;
                float v = v(line + 0.5F);
                corners = new float[]{
                    b(from), b(at), b(wall.z0()), u(from), v,
                    b(to), b(at), b(wall.z0()), u(to), v,
                    b(to), b(at), b(wall.z1()), u(to), v,
                    b(from), b(at), b(wall.z1()), u(from), v,
                };
            }
            int column = (dx != 0 ? line : from) / PX;
            int row = (dx != 0 ? from : line) / PX;
            quads.add(new Quad(wall.side(), corners, dx, dy, 0, column, row, wall.shade(), false));
        }

        private static float b(float pixels) {
            return pixels / PX;
        }

        private float u(float x) {
            return mirrored ? 1 - x / WIDE : x / WIDE;
        }

        private float v(float y) {
            return 1 - y / tall;
        }
    }
}
