package dev.skyliners.block;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class AirstairFlight {
    public static final int HATCH = 10;
    public static final int SLIDE = 30;
    public static final int SWING = 50;
    public static final int EXTEND = 80;
    public static final int OUT = 92;
    public static final int WIDTH = PlugDoorBlock.COLUMNS;
    private static final int HATCH_WIDTH = PlugDoorBlock.COLUMNS;
    public static final int FEWEST_SECTIONS = 3;
    public static final int MOST_SECTIONS = 8;

    static final float PX = 1 / 16F;
    private static final float STRINGER_WIDTH = 2 * PX;
    private static final float NEST_INSET = PX;
    private static final float NEST_SHALLOWER = PX / 4;
    private static final float STRINGER_DEPTH = 6.5F * PX;
    private static final float STRINGER_RISE = 0.5F * PX;
    private static final float ROOT_TWO = (float) Math.sqrt(2);
    private static final float STRINGER_TOP = STRINGER_RISE * ROOT_TWO;
    static final float FOOT_LIFT = 0.5F + STRINGER_TOP - STRINGER_DEPTH / ROOT_TWO;
    static final float FOOT_BACK = STRINGER_DEPTH / ROOT_TWO;
    private static final float LEG_DEPTH = 2 * PX;
    private static final float PAD_SPREAD = PX;
    private static final float PAD_THICKNESS = PX;
    private static final float BEAM_DEPTH = 9 * PX;
    static final float TREAD_THICKNESS = PX;
    private static final float NOSING_DEPTH = 2 * PX;
    private static final float NOSING_THICKNESS = 1.5F * PX;
    private static final float LIP_LONGEST = 0.5F;
    private static final float LIP_LEAST = PX / 4;
    private static final float LIP_SIDE = PX / 8;
    private static final float LIP_HINGE_Y = -(TREAD_THICKNESS + NOSING_THICKNESS) / 2 - PX / 32;
    private static final float RAIL_HEIGHT = 14 * PX;
    private static final float RAIL_SIZE = 2 * PX;
    private static final float POST_SIZE = 1.25F * PX;
    private static final float NESTED_RAIL_THINNER = PX / 4;
    private static final float NESTED_RAIL_LOWER = PX / 2;
    private static final float LUG_THICKNESS = PX;
    private static final float PLATFORM_POST = 3 * PX;
    static final float MOUTH_TOP = -1;
    static final float MOUTH_BOTTOM = -2;
    private static final float CLEARANCE = 0.06F;
    private static final float HATCH_THICKNESS = PX;
    static final float PIVOT_U = 0.5F;
    static final float PIVOT_Y = STRINGER_TOP - BEAM_DEPTH;
    static final float SLOPE = (float) Math.PI / 4;

    private AirstairFlight() {
    }

    public enum Part {
        TREAD, NOSING, STRINGER, RAIL, POST, HATCH, TRACK, CARRIAGE, ROD
    }

    @FunctionalInterface
    public interface Sink {
        void box(Matrix4f pose, Vector3f from, Vector3f to, Part part);
    }

    public record Motion(float ticks, int length, int rise, int sections, int width, float hatchInset, int mouth, boolean hatchOpen,
                         boolean belly, float sillGap, float legs) {
        public Motion(float ticks, int length, int rise, int sections, int width, float hatchInset, int mouth, boolean hatchOpen,
                      boolean belly, float legs) {
            this(ticks, length, rise, sections, width, hatchInset, mouth, hatchOpen, belly, 0, legs);
        }
    }

    public static int sectionTreads(int rise, int sections) {
        return Math.max(2, Math.ceilDiv(2 * rise + sections - 1, sections));
    }

    public static int shortest(int rise, int sections) {
        return Math.ceilDiv(sectionTreads(rise, sections), 2);
    }

    public static int rowsOut(float ticks, int length, int rise, int sections) {
        if (ticks < SWING) {
            return 0;
        }
        int treads = sectionTreads(rise, sections);
        float extension = Math.max(0, 2 * length - treads) * ease(clamp((ticks - SWING) / (EXTEND - SWING)));
        float covered = Math.min(extension, (sections - 1) * (treads - 1F)) + treads;
        return Math.min(length, (int) (covered / 2));
    }

    public static float bayLength(int rise, int sections) {
        Bounds level = Bounds.level(rise, sections);
        return level.maxU - level.minU + 2 * CLEARANCE;
    }

    public static int sectionsFor(int rise, int bay) {
        for (int sections = FEWEST_SECTIONS; sections <= MOST_SECTIONS; sections++) {
            if (bayLength(rise, sections) <= bay) {
                return sections;
            }
        }
        return 0;
    }

    public static void draw(Motion motion, Sink sink) {
        float t = motion.ticks();
        if (motion.hatchOpen() && !motion.belly()) {
            hatch(motion, ease(clamp(t / HATCH)), sink);
        }
        if (t <= 0 && !motion.hatchOpen()) {
            return;
        }
        int treads = sectionTreads(motion.rise(), motion.sections());
        Pose pose = pose(motion, t);
        float run = clamp((t - SWING) / (EXTEND - SWING));
        float extension = Math.max(0, 2 * motion.length() - treads) * ease(run);
        float up = ease(clamp((t - EXTEND) / (OUT - EXTEND)));
        Matrix4f nest = pose.matrix();
        float coverEnd = 0;
        float offset = 0;
        for (int section = 0; section < motion.sections(); section++) {
            offset = Math.min(extension, section * (treads - 1F));
            section(nest, section, offset, treads, motion.width(), coverEnd, up, sink);
            coverEnd = offset + treads;
        }
        if (!motion.belly() && motion.sillGap() >= LIP_LEAST) {
            lip(nest, Math.min(motion.sillGap(), LIP_LONGEST), motion.width(), up, sink);
        }
        if (motion.legs() > 0 && up > 0) {
            feet(nest, motion.sections() - 1, offset, treads, motion.width(), motion.legs() * up, sink);
        }
        AirstairMachinery.draw(motion, nest, pose.slid(), offset, treads, sink);
    }

    private static void lip(Matrix4f nest, float gap, int width, float open, Sink sink) {
        Matrix4f pose = new Matrix4f(nest)
            .translate(0, LIP_HINGE_Y, 0)
            .rotateX((float) -Math.PI * (1 - open))
            .translate(0, -LIP_HINGE_Y, 0);
        float edge = Math.min(NOSING_DEPTH, gap / 2);
        for (int block = 0; block < width; block++) {
            float left = Math.max(LIP_SIDE, block);
            float right = Math.min(width - LIP_SIDE, block + 1);
            sink.box(pose, new Vector3f(left, -TREAD_THICKNESS, edge - gap), new Vector3f(right, 0, 0), Part.TREAD);
            sink.box(pose, new Vector3f(left, -TREAD_THICKNESS, -gap), new Vector3f(right, 0, edge - gap), Part.NOSING);
        }
    }

    private static void hatch(Motion motion, float open, Sink sink) {
        float face = 1 - motion.hatchInset();
        Matrix4f pose = new Matrix4f()
            .translate(0, MOUTH_BOTTOM, face)
            .rotateX((float) Math.PI * open)
            .translate(0, -MOUTH_BOTTOM, -face);
        for (int from = 0; from < motion.width(); from += HATCH_WIDTH) {
            float to = Math.min(motion.width(), from + HATCH_WIDTH);
            sink.box(pose, new Vector3f(from + PX / 2, MOUTH_BOTTOM, face - HATCH_THICKNESS), new Vector3f(to - PX / 2, MOUTH_TOP, face), Part.HATCH);
        }
    }

    private record Pose(float tilt, float out, float up, float slid) {
        Matrix4f matrix() {
            return new Matrix4f()
                .translate(0, up, 1 + out)
                .translate(0, PIVOT_Y, PIVOT_U)
                .rotateX(-tilt)
                .translate(0, -PIVOT_Y, -PIVOT_U);
        }
    }

    private static Pose pose(Motion motion, float t) {
        Bounds level = Bounds.level(motion.rise(), motion.sections());
        float clear = CLEARANCE - level.minU;
        float lowered = (MOUTH_TOP + MOUTH_BOTTOM) / 2 - (level.maxY + level.minY) / 2;
        float stowed = -(level.maxU + clear) - motion.mouth() - CLEARANCE;
        float slide = motion.belly() ? 1 : ease(clamp((t - HATCH) / (SLIDE - HATCH)));
        float swingFrom = motion.belly() ? HATCH : SLIDE;
        float swing = clamp((t - swingFrom) / (SWING - swingFrom));
        float lift = ease(clamp(swing / 0.6F));
        float tilt = ease(clamp((swing - 0.3F) / 0.7F));
        float slid = clear + stowed * (1 - slide);
        return new Pose(SLOPE * (1 - tilt), slid - clear * tilt, lowered * (1 - lift), slid);
    }

    private static void feet(Matrix4f nest, int section, float offset, int treads, int width, float down, Sink sink) {
        Matrix4f pose = new Matrix4f(nest).translate(0, -offset / 2, offset / 2);
        float inset = section * NEST_INSET;
        float shrink = section * NEST_SHALLOWER;
        float depth = STRINGER_DEPTH - 2 * shrink;
        float u = treads / 2F - depth / ROOT_TWO;
        float y = (1 - treads) / 2F + (STRINGER_RISE - shrink) * ROOT_TWO - depth / ROOT_TWO;
        float ground = y - down;
        for (float side : new float[]{inset, width - inset - STRINGER_WIDTH}) {
            sink.box(pose, new Vector3f(side, ground + PAD_THICKNESS, u - LEG_DEPTH), new Vector3f(side + STRINGER_WIDTH, y + LEG_DEPTH, u),
                Part.STRINGER);
            sink.box(pose, new Vector3f(side - PAD_SPREAD, ground, u - LEG_DEPTH - PAD_SPREAD),
                new Vector3f(side + STRINGER_WIDTH + PAD_SPREAD, ground + PAD_THICKNESS, u + PAD_SPREAD), Part.TRACK);
        }
    }

    private static void section(Matrix4f nest, int section, float offset, int treads, int width, float coverEnd, float up, Sink sink) {
        Matrix4f pose = new Matrix4f(nest).translate(0, -offset / 2, offset / 2);
        float inset = section * NEST_INSET;
        float left = inset;
        float right = width - inset;
        float inner = STRINGER_WIDTH;
        float shrink = section * NEST_SHALLOWER;
        if (section == 0) {
            for (float side : new float[]{left, right - inner}) {
                sink.box(pose, new Vector3f(side, -BEAM_DEPTH, 0), new Vector3f(side + inner, STRINGER_TOP, 0.5F), Part.STRINGER);
            }
        }
        for (int tread = 1; tread <= treads; tread++) {
            boolean covered = section > 0 && offset + tread <= coverEnd + 0.001F;
            if (!covered) {
                tread(pose, tread, left + inner, right - inner, width, sink);
            }
            if (tread > 1) {
                for (float side : new float[]{left, right - inner}) {
                    slopeBox(pose, side, side + inner, (tread - 1) / 2F, tread / 2F, STRINGER_RISE - shrink, STRINGER_DEPTH - 2 * shrink, Part.STRINGER, sink);
                }
            }
        }
        handrail(pose, section, left + inner / 2, inner / 2, offset, treads, coverEnd, up, sink);
        handrail(pose, section, right - inner / 2, width - inner / 2, offset, treads, coverEnd, up, sink);
    }

    private static void tread(Matrix4f pose, int tread, float from, float to, int width, Sink sink) {
        float back = (tread - 1) / 2F;
        float front = tread / 2F;
        float top = (1 - tread) / 2F;
        for (int block = 0; block < width; block++) {
            float left = Math.max(from, block);
            float right = Math.min(to, block + 1);
            sink.box(pose, new Vector3f(left, top - TREAD_THICKNESS, back), new Vector3f(right, top, front - NOSING_DEPTH), Part.TREAD);
            sink.box(pose, new Vector3f(left, top - NOSING_THICKNESS, front - NOSING_DEPTH), new Vector3f(right, top, front), Part.NOSING);
        }
    }

    private static void handrail(Matrix4f pose, int section, float stringer, float line, float offset, int treads, float coverEnd, float up,
                                 Sink sink) {
        float down = 1 - up;
        float middle = stringer + (line - stringer) * up;
        float size = RAIL_SIZE - section * NESTED_RAIL_THINNER * down;
        float height = RAIL_HEIGHT * up - section * NESTED_RAIL_LOWER * down;
        boolean risen = height > 0.01F;
        float lift = STRINGER_TOP + height + size / 2;
        float sunk = section * NEST_SHALLOWER * ROOT_TWO;
        float start = section == 0 ? 1 : Math.max(1, (float) Math.floor(coverEnd - offset));
        if (section == 0) {
            if (risen) {
                post(pose, middle, PLATFORM_POST, STRINGER_TOP, STRINGER_TOP + height, sink);
            }
            bar(pose, new Vector3f(middle, lift, PLATFORM_POST), new Vector3f(middle, lift, 0.5F), size, sink);
        }
        for (int tread = 1; tread <= treads; tread++) {
            float front = tread / 2F;
            boolean shows = section == 0 || offset + tread > coverEnd;
            if (risen && shows && (tread % 2 == 0 || tread == treads)) {
                float foot = 0.5F - front + STRINGER_TOP - sunk;
                post(pose, middle, front, foot, foot + sunk + height, sink);
                lug(pose, middle, stringer, front, foot, sink);
            }
            if (tread > start) {
                float back = front - 0.5F;
                bar(pose, new Vector3f(middle, 0.5F - back + lift, back), new Vector3f(middle, 0.5F - front + lift, front), size, sink);
            }
        }
    }

    private static void post(Matrix4f pose, float middle, float u, float foot, float top, Sink sink) {
        float half = POST_SIZE / 2;
        sink.box(pose, new Vector3f(middle - half, foot, u - half), new Vector3f(middle + half, top, u + half), Part.POST);
    }

    private static void lug(Matrix4f pose, float post, float stringer, float u, float top, Sink sink) {
        if (Math.abs(post - stringer) <= (POST_SIZE + STRINGER_WIDTH) / 2) {
            return;
        }
        float half = POST_SIZE / 2;
        sink.box(pose, new Vector3f(Math.min(post, stringer), top - LUG_THICKNESS, u - half), new Vector3f(Math.max(post, stringer), top, u + half),
            Part.POST);
    }

    private static void bar(Matrix4f pose, Vector3f from, Vector3f to, float size, Sink sink) {
        float length = from.distance(to);
        float pitch = (float) Math.atan2(to.y - from.y, to.z - from.z);
        Matrix4f along = new Matrix4f(pose).translate(from).rotateX(-pitch);
        float half = size / 2;
        sink.box(along, new Vector3f(-half, -half, 0), new Vector3f(half, half, length), Part.RAIL);
        float turned = half * 0.92F;
        sink.box(new Matrix4f(along).rotateZ((float) Math.PI / 4), new Vector3f(-turned, -turned, 0), new Vector3f(turned, turned, length), Part.RAIL);
    }

    private static void slopeBox(Matrix4f pose, float x0, float x1, float fromU, float toU, float above, float depth, Part part, Sink sink) {
        Vector3f top = new Vector3f(x0, 0.5F - fromU + above * ROOT_TWO, fromU);
        float length = (toU - fromU) * ROOT_TWO;
        Matrix4f along = new Matrix4f(pose).translate(top).rotateX(SLOPE);
        sink.box(along, new Vector3f(0, -depth, 0), new Vector3f(x1 - x0, 0, length), part);
    }

    private record Bounds(float minU, float maxU, float minY, float maxY) {
        private static final Map<Long, Bounds> MEASURED = new ConcurrentHashMap<>();

        static Bounds level(int rise, int sections) {
            return MEASURED.computeIfAbsent((long) rise << 32 | sections, key -> measure(rise, sections));
        }

        private static Bounds measure(int rise, int sections) {
            float[] reach = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};
            Vector3f corner = new Vector3f();
            Matrix4f nest = new Pose(SLOPE, 0, 0, 0).matrix();
            int treads = sectionTreads(rise, sections);
            Sink measure = (pose, from, to, part) -> {
                for (int i = 0; i < 8; i++) {
                    pose.transformPosition((i & 1) == 0 ? from.x : to.x, (i & 2) == 0 ? from.y : to.y, (i & 4) == 0 ? from.z : to.z, corner);
                    reach[0] = Math.min(reach[0], corner.z - 1);
                    reach[1] = Math.max(reach[1], corner.z - 1);
                    reach[2] = Math.min(reach[2], corner.y);
                    reach[3] = Math.max(reach[3], corner.y);
                }
            };
            for (int section = 0; section < sections; section++) {
                section(nest, section, 0, treads, WIDTH, treads, 0, measure);
            }
            return new Bounds(reach[0], reach[1], reach[2], reach[3]);
        }
    }

    private static float clamp(float t) {
        return Math.clamp(t, 0F, 1F);
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }
}
