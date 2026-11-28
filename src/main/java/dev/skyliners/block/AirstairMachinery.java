package dev.skyliners.block;

import dev.skyliners.block.AirstairFlight.Part;
import dev.skyliners.block.AirstairFlight.Sink;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class AirstairMachinery {
    private static final float PX = AirstairFlight.PX;
    private static final float RAIL_IN = 2.5F * PX;
    private static final float RAIL_WIDTH = 2 * PX;
    private static final float RAIL_HEIGHT = 1.5F * PX;
    private static final float RAIL_TOP = AirstairFlight.MOUTH_BOTTOM + RAIL_HEIGHT;
    private static final float EXTENSION_INSET = PX / 4;
    private static final float EXTENSION_LENGTH = 1.25F;
    private static final float HANGER_SPACING = 2;
    private static final float HANGER_OUT = PX / 2;
    private static final float HANGER_WIDTH = 1.5F * PX;
    private static final float HANGER_DEPTH = 2 * PX;
    private static final float HANGERS_BEHIND_MOUTH = 0.5F;
    private static final float CARRIAGE_BACK = 0.66F;
    private static final float CARRIAGE_HALF = 1.5F * PX;
    private static final float CARRIAGE_HEIGHT = 2 * PX;
    private static final float SHOE = PX;
    private static final float RAM_FOOT_Y = RAIL_TOP + CARRIAGE_HEIGHT / 2;
    private static final float LIFT_RAM_IN = 6 * PX;
    private static final float LIFT_STAGE = 0.55F;
    private static final float[] LIFT_SIZES = {3 * PX, 2.25F * PX, 1.5F * PX};
    private static final float TILT_STAGE = 1;
    private static final float[] TILT_SIZES = {3 * PX, 2 * PX};
    private static final float LUG_U = 1 + 1.5F * PX;
    private static final float LUG_Y = -1 - AirstairFlight.TREAD_THICKNESS - 2.5F * PX;
    private static final float LUG_HALF = 1.25F * PX;
    private static final float TUBE_SIZE = 2 * PX;
    private static final float TUBE_INSET = PX / 16;
    private static final float DRUM_SIZE = 3.5F * PX;
    private static final float DRUM_WIDTH = 2 * PX;
    private static final float CABLE_SPREAD = 0.5F;
    private static final float CABLE_SIZE = PX;
    private static final float CABLE_BELOW = AirstairFlight.TREAD_THICKNESS + PX;
    private static final float CABLE_END_BACK = 0.25F;
    private static final float TREAD_DEPTH = 0.5F;
    private static final float HINGE_U = AirstairFlight.PIVOT_U + DRUM_SIZE / 2 + PX / 2;
    private static final float HINGE_Y = -TREAD_DEPTH - AirstairFlight.TREAD_THICKNESS - DRUM_SIZE / 2 - PX / 8;

    private AirstairMachinery() {
    }

    static void draw(AirstairFlight.Motion motion, Matrix4f nest, float slid, float footOffset, int treads, Sink sink) {
        int width = motion.width();
        hinge(nest, width, sink);
        for (float middle : new float[]{width / 2F - CABLE_SPREAD, width / 2F + CABLE_SPREAD}) {
            cable(nest, middle, footOffset, treads, sink);
        }
        if (motion.belly()) {
            return;
        }
        float railEnd = 1 - motion.hatchInset();
        float deepEnd = 1 - motion.mouth() - AirstairFlight.bayLength(motion.rise(), motion.sections());
        float carriage = 1 + slid + AirstairFlight.PIVOT_U - CARRIAGE_BACK;
        rails(width, deepEnd, railEnd, motion.mouth(), sink);
        carriage(width, carriage, railEnd, sink);
        Vector3f hinge = nest.transformPosition(new Vector3f(0, HINGE_Y, HINGE_U));
        for (float middle : new float[]{LIFT_RAM_IN, width - LIFT_RAM_IN}) {
            ram(new Vector3f(middle, RAM_FOOT_Y, carriage), new Vector3f(middle, hinge.y, hinge.z), LIFT_STAGE, LIFT_SIZES, sink);
        }
        tiltRam(nest, width, carriage, sink);
    }

    private static void rails(int width, float deepEnd, float railEnd, int mouth, Sink sink) {
        Matrix4f door = new Matrix4f();
        float hangersTo = 1 - mouth - HANGERS_BEHIND_MOUTH;
        for (float left : new float[]{RAIL_IN, width - RAIL_IN - RAIL_WIDTH}) {
            sink.box(door, new Vector3f(left, AirstairFlight.MOUTH_BOTTOM, deepEnd), new Vector3f(left + RAIL_WIDTH, RAIL_TOP, railEnd), Part.TRACK);
        }
        for (float along = deepEnd + HANGER_SPACING / 2; along <= hangersTo; along += HANGER_SPACING) {
            hanger(door, -HANGER_OUT - HANGER_WIDTH, -HANGER_OUT, RAIL_IN + RAIL_WIDTH, along, sink);
            hanger(door, width + HANGER_OUT, width + HANGER_OUT + HANGER_WIDTH, width - RAIL_IN - RAIL_WIDTH, along, sink);
        }
    }

    private static void hanger(Matrix4f door, float from, float to, float foot, float along, Sink sink) {
        float back = along - HANGER_DEPTH / 2;
        float front = along + HANGER_DEPTH / 2;
        float bottom = AirstairFlight.MOUTH_BOTTOM - PX;
        sink.box(door, new Vector3f(from, bottom, back), new Vector3f(to, AirstairFlight.MOUTH_TOP, front), Part.TRACK);
        sink.box(door, new Vector3f(Math.min(from, foot), bottom, back), new Vector3f(Math.max(to, foot), AirstairFlight.MOUTH_BOTTOM, front),
            Part.TRACK);
    }

    private static void carriage(int width, float along, float railEnd, Sink sink) {
        Matrix4f door = new Matrix4f();
        float top = RAIL_TOP + CARRIAGE_HEIGHT;
        float shoeWidth = RAIL_WIDTH + 2 * SHOE;
        float inner = RAIL_IN - SHOE + shoeWidth;
        sink.box(door, new Vector3f(inner, RAIL_TOP, along - CARRIAGE_HALF), new Vector3f(width - inner, top, along + CARRIAGE_HALF),
            Part.CARRIAGE);
        float pulled = along + CARRIAGE_HALF;
        for (float left : new float[]{RAIL_IN, width - RAIL_IN - RAIL_WIDTH}) {
            sink.box(door, new Vector3f(left - SHOE, RAIL_TOP, along - CARRIAGE_HALF - SHOE), new Vector3f(left + RAIL_WIDTH + SHOE, top, along + CARRIAGE_HALF),
                Part.CARRIAGE);
            if (pulled > railEnd) {
                sink.box(door, new Vector3f(left + EXTENSION_INSET, AirstairFlight.MOUTH_BOTTOM + EXTENSION_INSET, pulled - EXTENSION_LENGTH),
                    new Vector3f(left + RAIL_WIDTH - EXTENSION_INSET, RAIL_TOP - EXTENSION_INSET, pulled), Part.TRACK);
            }
        }
    }

    private static void hinge(Matrix4f nest, int width, Sink sink) {
        tube(nest, TUBE_INSET, width - TUBE_INSET, TUBE_SIZE, Part.ROD, sink);
        for (float middle : new float[]{width / 2F - CABLE_SPREAD, width / 2F + CABLE_SPREAD}) {
            tube(nest, middle - DRUM_WIDTH / 2, middle + DRUM_WIDTH / 2, DRUM_SIZE, Part.TRACK, sink);
        }
    }

    private static void tube(Matrix4f nest, float from, float to, float size, Part part, Sink sink) {
        Matrix4f at = new Matrix4f(nest).translate(0, HINGE_Y, HINGE_U);
        float half = size / 2;
        sink.box(at, new Vector3f(from, -half, -half), new Vector3f(to, half, half), part);
        float turned = half * 0.92F;
        sink.box(new Matrix4f(at).rotateX((float) Math.PI / 4), new Vector3f(from, -turned, -turned), new Vector3f(to, turned, turned), part);
    }

    private static void tiltRam(Matrix4f nest, int width, float carriage, Sink sink) {
        float middle = width / 2F;
        float treadUnder = -1 - AirstairFlight.TREAD_THICKNESS;
        sink.box(nest, new Vector3f(middle - LUG_HALF, LUG_Y - LUG_HALF, LUG_U - LUG_HALF), new Vector3f(middle + LUG_HALF, treadUnder, LUG_U + LUG_HALF),
            Part.CARRIAGE);
        Vector3f eye = nest.transformPosition(new Vector3f(middle, LUG_Y, LUG_U));
        ram(new Vector3f(middle, RAM_FOOT_Y, carriage), eye, TILT_STAGE, TILT_SIZES, sink);
    }

    private static void ram(Vector3f foot, Vector3f eye, float stage, float[] sizes, Sink sink) {
        float length = foot.distance(eye);
        float pitch = (float) Math.atan2(eye.y - foot.y, eye.z - foot.z);
        Matrix4f along = new Matrix4f().translate(foot).rotateX(-pitch);
        float step = sizes.length > 1 ? Math.max(0, length - stage) / (sizes.length - 1) : 0;
        for (int i = 0; i < sizes.length; i++) {
            float half = sizes[i] / 2;
            Part part = i == 0 ? Part.TRACK : Part.ROD;
            sink.box(along, new Vector3f(-half, -half, i * step), new Vector3f(half, half, i * step + stage), part);
        }
    }

    private static void cable(Matrix4f nest, float middle, float footOffset, int treads, Sink sink) {
        float from = HINGE_U;
        float to = (footOffset + treads) * TREAD_DEPTH - CABLE_END_BACK;
        float half = CABLE_SIZE / 2;
        Matrix4f along = new Matrix4f(nest).translate(middle, -from - CABLE_BELOW, from).rotateX(AirstairFlight.SLOPE);
        sink.box(along, new Vector3f(-half, -half, 0), new Vector3f(half, half, (to - from) * (float) Math.sqrt(2)), Part.TRACK);
        float treadUnder = TREAD_DEPTH - CABLE_END_BACK - to - AirstairFlight.TREAD_THICKNESS;
        sink.box(nest, new Vector3f(middle - LUG_HALF, -to - CABLE_BELOW - half, to - LUG_HALF), new Vector3f(middle + LUG_HALF, treadUnder, to + LUG_HALF),
            Part.CARRIAGE);
    }
}
