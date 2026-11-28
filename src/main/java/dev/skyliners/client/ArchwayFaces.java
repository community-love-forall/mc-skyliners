package dev.skyliners.client;

import dev.skyliners.block.CabinArchBlock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

final class ArchwayFaces {
    static final double WALL = 16;
    private static final double BLOCK = 16;
    private static final double PIECE = 3;
    private static final double NEAR_CUT = 0.25;
    private static final double ON_EDGE = 1e-9;
    private static final double SAME_CUT = 1e-12;
    private static final double SLIVER = 1e-4;

    enum Ring {
        BEAD("trim", 0, 1),
        GROOVE("groove", 0.5, 2),
        BAND("arch", 0, CabinArchBlock.BAND),
        PANEL("wall", 0, Double.POSITIVE_INFINITY);

        final String texture;
        final double inset;
        final double reach;

        Ring(String texture, double inset, double reach) {
            this.texture = texture;
            this.inset = inset;
            this.reach = reach;
        }

        double from() {
            return ordinal() == 0 ? 0 : values()[ordinal() - 1].reach;
        }
    }

    record Face(Ring ring, List<double[]> corners, List<double[]> normals, boolean alongWall) {
    }

    record Stretch(double u, double v, double width, double height) {
    }

    private final double radius;
    private final double[] cuts;
    private final int pieces;
    private final Stretch stretch;
    private final double far;
    private final boolean rim;
    private final List<Face> faces = new ArrayList<>();

    private ArchwayFaces(int span, Stretch stretch, boolean rim) {
        this.radius = CabinArchBlock.radius(span);
        int even = (int) Math.ceil(Math.PI / 2 * radius / PIECE);
        this.cuts = cuts(radius, even);
        this.pieces = 2 * (cuts.length - 1);
        this.stretch = stretch;
        this.rim = rim;
        double reach = 0;
        for (double u : new double[]{stretch.u(), stretch.u() + stretch.width()}) {
            for (double v : new double[]{stretch.v(), stretch.v() + stretch.height()}) {
                reach = Math.max(reach, Math.hypot(u, v));
            }
        }
        this.far = reach / Math.cos(Math.PI / 4 / even) + 1;
    }

    private static double[] cuts(double radius, int even) {
        List<Double> crossings = new ArrayList<>();
        for (double u = BLOCK / 2; u < radius; u += BLOCK) {
            crossings.add(Math.acos(u / radius));
        }
        for (double v = BLOCK; v < radius; v += BLOCK) {
            crossings.add(Math.asin(v / radius));
        }
        double step = Math.PI / 2 / even;
        List<Double> cuts = new ArrayList<>(crossings);
        for (int i = 0; i <= even; i++) {
            double angle = i == even ? Math.PI / 2 : i * step;
            if (i == 0 || i == even || crossings.stream().noneMatch(crossing -> Math.abs(crossing - angle) < NEAR_CUT * step)) {
                cuts.add(angle);
            }
        }
        double[] sorted = cuts.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        return IntStream.range(0, sorted.length).filter(i -> i == 0 || sorted[i] - sorted[i - 1] > SAME_CUT).mapToDouble(i -> sorted[i]).toArray();
    }

    static List<Face> of(int span, Stretch stretch, boolean rim) {
        ArchwayFaces archway = new ArchwayFaces(span, stretch, rim);
        Ring inside = null;
        for (Ring ring : Ring.values()) {
            archway.ring(ring);
            archway.edge(inside, ring);
            inside = ring;
        }
        return archway.faces;
    }

    private void ring(Ring ring) {
        double from = radius + ring.from();
        double to = Math.min(radius + ring.reach, far);
        for (int i = 0; i < pieces; i++) {
            part(ring, List.of(round(from, i), round(to, i), round(to, i + 1), round(from, i + 1)));
        }
        part(ring, List.of(new double[]{from, -far}, new double[]{to, -far}, new double[]{to, 0}, new double[]{from, 0}));
        part(ring, List.of(new double[]{-to, -far}, new double[]{-from, -far}, new double[]{-from, 0}, new double[]{-to, 0}));
    }

    private void part(Ring ring, List<double[]> polygon) {
        List<double[]> clipped = clip(polygon);
        if (clipped.size() < 3 || area(clipped) < SLIVER) {
            return;
        }
        List<double[]> reversed = new ArrayList<>(clipped);
        Collections.reverse(reversed);
        wallFace(ring, at(reversed, ring.inset), new double[]{0, 0, -1});
        wallFace(ring, at(clipped, WALL - ring.inset), new double[]{0, 0, 1});
        if (rim) {
            for (int i = 0; i < clipped.size(); i++) {
                rimEdge(ring, clipped.get(i), clipped.get((i + 1) % clipped.size()));
            }
        }
    }

    private void rimEdge(Ring ring, double[] a, double[] b) {
        double[] out = outOfStretch(a, b);
        if (out != null) {
            strip(ring, a, b, ring.inset, WALL - ring.inset, out, out);
        }
    }

    private double[] outOfStretch(double[] a, double[] b) {
        double[][] edges = {
            {0, stretch.u(), -1}, {0, stretch.u() + stretch.width(), 1}, {1, stretch.v(), -1}, {1, stretch.v() + stretch.height(), 1},
        };
        for (double[] edge : edges) {
            int axis = (int) edge[0];
            if (Math.abs(a[axis] - edge[1]) < SLIVER && Math.abs(b[axis] - edge[1]) < SLIVER) {
                return axis == 0 ? new double[]{edge[2], 0, 0} : new double[]{0, edge[2], 0};
            }
        }
        return null;
    }

    private void edge(Ring inside, Ring ring) {
        double insideInset = inside == null ? WALL / 2 : inside.inset;
        if (insideInset == ring.inset) {
            return;
        }
        boolean facesIn = insideInset > ring.inset;
        Ring showing = facesIn ? ring : inside;
        double shallow = Math.min(insideInset, ring.inset);
        double deep = Math.max(insideInset, ring.inset);
        double at = radius + ring.from();
        List<double[]> line = new ArrayList<>();
        line.add(new double[]{at, -far});
        for (int i = 0; i <= pieces; i++) {
            line.add(round(at, i));
        }
        line.add(new double[]{-at, -far});
        for (int i = 0; i + 1 < line.size(); i++) {
            edgePiece(showing, line.get(i), line.get(i + 1), shallow, deep, facesIn);
        }
    }

    private void edgePiece(Ring ring, double[] from, double[] to, double shallow, double deep, boolean facesIn) {
        List<double[]> clipped = clip(List.of(from, to));
        if (clipped.size() != 2 || length(clipped.get(0), clipped.get(1)) < SLIVER) {
            return;
        }
        double[] a = clipped.get(0);
        double[] b = clipped.get(1);
        double[] aOut = outward(a, facesIn);
        double[] bOut = outward(b, facesIn);
        if (deep >= WALL / 2) {
            strip(ring, a, b, shallow, WALL - shallow, aOut, bOut);
            return;
        }
        strip(ring, a, b, shallow, deep, aOut, bOut);
        strip(ring, a, b, WALL - deep, WALL - shallow, aOut, bOut);
    }

    private static double[] outward(double[] p, boolean facesIn) {
        double sign = facesIn ? -1 : 1;
        if (p[1] <= 0) {
            return new double[]{sign * Math.signum(p[0]), 0, 0};
        }
        double length = Math.hypot(p[0], p[1]);
        return new double[]{sign * p[0] / length, sign * p[1] / length, 0};
    }

    private void strip(Ring ring, double[] a, double[] b, double w0, double w1, double[] aOut, double[] bOut) {
        List<double[]> corners = List.of(point(a, w0), point(b, w0), point(b, w1), point(a, w1));
        List<double[]> normals = List.of(aOut, bOut, bOut, aOut);
        double[] across = {b[0] - a[0], b[1] - a[1], 0};
        double[] through = {0, 0, w1 - w0};
        double[] facing = cross(across, through);
        double[] mean = {aOut[0] + bOut[0], aOut[1] + bOut[1], aOut[2] + bOut[2]};
        if (dot(facing, mean) >= 0) {
            faces.add(new Face(ring, corners, normals, false));
            return;
        }
        faces.add(new Face(ring, List.of(corners.get(3), corners.get(2), corners.get(1), corners.get(0)),
            List.of(normals.get(3), normals.get(2), normals.get(1), normals.get(0)), false));
    }

    private void wallFace(Ring ring, List<double[]> corners, double[] normal) {
        faces.add(new Face(ring, corners, Collections.nCopies(corners.size(), normal), true));
    }

    private List<double[]> at(List<double[]> polygon, double w) {
        List<double[]> points = new ArrayList<>();
        for (double[] p : polygon) {
            points.add(point(p, w));
        }
        return points;
    }

    private double[] point(double[] p, double w) {
        return new double[]{p[0] - stretch.u(), p[1] - stretch.v(), w};
    }

    private double[] round(double distance, int i) {
        int fromFoot = Math.min(i, pieces - i);
        double angle = cuts[fromFoot];
        double u = fromFoot == cuts.length - 1 ? 0 : onEdge(distance * Math.cos(angle), BLOCK / 2);
        double v = onEdge(distance * Math.sin(angle), 0);
        return new double[]{i > pieces - i ? -u : u, v};
    }

    private static double onEdge(double at, double edge) {
        double nearest = edge + Math.round((at - edge) / BLOCK) * BLOCK;
        return Math.abs(at - nearest) < ON_EDGE ? nearest : at;
    }

    private List<double[]> clip(List<double[]> polygon) {
        List<double[]> clipped = clip(polygon, 0, stretch.u(), true);
        clipped = clip(clipped, 0, stretch.u() + stretch.width(), false);
        clipped = clip(clipped, 1, stretch.v(), true);
        return clip(clipped, 1, stretch.v() + stretch.height(), false);
    }

    private static List<double[]> clip(List<double[]> polygon, int axis, double line, boolean past) {
        List<double[]> kept = new ArrayList<>();
        for (int i = 0; i < polygon.size(); i++) {
            double[] a = polygon.get(i);
            double[] b = polygon.get((i + 1) % polygon.size());
            boolean aKept = past ? a[axis] >= line : a[axis] <= line;
            boolean bKept = past ? b[axis] >= line : b[axis] <= line;
            if (aKept) {
                kept.add(a);
            }
            if (aKept != bKept) {
                kept.add(crossing(a, b, axis, line));
            }
        }
        return withoutRepeats(kept);
    }

    private static double[] crossing(double[] a, double[] b, int axis, double line) {
        boolean aFirst = a[0] < b[0] || a[0] == b[0] && a[1] <= b[1];
        double[] p = aFirst ? a : b;
        double[] q = aFirst ? b : a;
        double t = (line - p[axis]) / (q[axis] - p[axis]);
        int other = 1 - axis;
        double[] crossing = new double[2];
        crossing[axis] = line;
        crossing[other] = p[other] + t * (q[other] - p[other]);
        return crossing;
    }

    private static List<double[]> withoutRepeats(List<double[]> points) {
        List<double[]> kept = new ArrayList<>();
        for (double[] p : points) {
            if (kept.isEmpty() || length(kept.getLast(), p) >= SLIVER) {
                kept.add(p);
            }
        }
        while (kept.size() > 1 && length(kept.getLast(), kept.getFirst()) < SLIVER) {
            kept.removeLast();
        }
        return kept;
    }

    private static double area(List<double[]> polygon) {
        double sum = 0;
        for (int i = 0; i < polygon.size(); i++) {
            double[] a = polygon.get(i);
            double[] b = polygon.get((i + 1) % polygon.size());
            sum += a[0] * b[1] - b[0] * a[1];
        }
        return sum / 2;
    }

    private static double length(double[] a, double[] b) {
        return Math.hypot(a[0] - b[0], a[1] - b[1]);
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
