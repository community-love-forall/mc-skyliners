package dev.skyliners.console;

import dev.skyliners.block.Mount;
import dev.skyliners.block.MountedModule;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public record ConsoleShape(Mount mount, Direction facing, Vec3 innerLeft, Vec3 innerRight, Vec3 outerLeft, Vec3 outerRight,
                           boolean leftEnd, boolean rightEnd, @Nullable Vec3 middle) {
    public static final double FRONT_TOP = 0.66;
    public static final double DESK_BACK = 0.84;
    public static final double DESK_SHARE = 0.55;
    public static final double SCREEN_TOP = 1.28;
    public static final double PLATE_DEPTH = 0.16;
    public static final double HUNG_DROP = 0.5;
    public static final double SCREEN_FROM = 0.45;
    private static final double STRIP = 1.0 / 16;
    private static final double EPSILON = 1e-4;

    public record Facet(double middleX, double middleZ, double inner, double outer, double from, double to, boolean leftEnd,
                        boolean rightEnd) {
        public Facet turned(Rotation turn) {
            int quarters = switch (turn) {
                case NONE -> 0;
                case CLOCKWISE_90 -> 1;
                case CLOCKWISE_180 -> 2;
                case COUNTERCLOCKWISE_90 -> 3;
            };
            double x = middleX;
            double z = middleZ;
            for (int quarter = 0; quarter < quarters; quarter++) {
                double turnedX = -z;
                z = x;
                x = turnedX;
            }
            return new Facet(x, z, inner, outer, from + 90 * quarters, to + 90 * quarters, leftEnd, rightEnd);
        }

        Vec3 at(double radius, double bearing) {
            double turn = Math.toRadians(bearing);
            return new Vec3(0.5 + middleX + radius * Math.sin(turn), 0, 0.5 + middleZ - radius * Math.cos(turn));
        }
    }

    public static ConsoleShape of(BlockState state, @Nullable Facet facet) {
        Mount mount = MountedModule.of(state);
        Direction facing = state.hasProperty(HorizontalDirectionalBlock.FACING) ? state.getValue(HorizontalDirectionalBlock.FACING) : Direction.SOUTH;
        if (facet != null && mount == Mount.FLOOR) {
            return new ConsoleShape(mount, facing, facet.at(facet.inner(), facet.from()), facet.at(facet.inner(), facet.to()),
                facet.at(facet.outer(), facet.from()), facet.at(facet.outer(), facet.to()), facet.leftEnd(), facet.rightEnd(), facet.at(0, 0));
        }
        Vec3 middle = new Vec3(0.5, 0, 0.5);
        Vec3 toward = Vec3.atLowerCornerOf(facing.getNormal()).scale(0.5);
        Vec3 right = Vec3.atLowerCornerOf(facing.getCounterClockWise().getNormal()).scale(0.5);
        return new ConsoleShape(mount, facing, middle.add(toward).subtract(right), middle.add(toward).add(right),
            middle.subtract(toward).subtract(right), middle.subtract(toward).add(right), true, true, null);
    }

    public Vec3 plan(double across, double back) {
        Vec3 near = innerLeft.lerp(innerRight, across);
        Vec3 far = outerLeft.lerp(outerRight, across);
        return near.lerp(far, back);
    }

    public double across(Vec3 point) {
        if (mount != Mount.FLOOR) {
            Vec3 right = Vec3.atLowerCornerOf(facing.getCounterClockWise().getNormal());
            return Mth.clamp(point.subtract(0.5, 0.5, 0.5).dot(right) + 0.5, 0, 1);
        }
        Vec3 edge = innerRight.subtract(innerLeft);
        Vec3 off = new Vec3(point.x - innerLeft.x, 0, point.z - innerLeft.z);
        return Mth.clamp(off.dot(edge) / Math.max(edge.lengthSqr(), 1e-6), 0, 1);
    }

    public int control(Vec3 point, int controls) {
        return Mth.clamp((int) Math.floor(across(point) * controls), 0, controls - 1);
    }

    public VoxelShape deskShape() {
        List<Vec3> footprint = List.of(innerLeft, innerRight, outerRight, outerLeft);
        VoxelShape shape = Shapes.empty();
        for (double x = 0; x < 1; x += STRIP) {
            List<Vec3> strip = clip(clip(clip(clip(footprint, true, x, true), true, x + STRIP, false), false, 0, true), false, 1, false);
            if (strip.size() < 3) {
                continue;
            }
            double nearZ = strip.stream().mapToDouble(Vec3::z).min().orElse(0);
            double farZ = strip.stream().mapToDouble(Vec3::z).max().orElse(0);
            if (farZ - nearZ > EPSILON) {
                shape = Shapes.or(shape, Shapes.box(x, 0, nearZ, x + STRIP, DESK_BACK, farZ));
            }
        }
        return shape.optimize();
    }

    private static List<Vec3> clip(List<Vec3> footprint, boolean alongX, double at, boolean keepAbove) {
        List<Vec3> kept = new ArrayList<>();
        for (int corner = 0; corner < footprint.size(); corner++) {
            Vec3 from = footprint.get(corner);
            Vec3 to = footprint.get((corner + 1) % footprint.size());
            double fromOff = (alongX ? from.x : from.z) - at;
            double toOff = (alongX ? to.x : to.z) - at;
            boolean fromIn = keepAbove ? fromOff >= 0 : fromOff <= 0;
            boolean toIn = keepAbove ? toOff >= 0 : toOff <= 0;
            if (fromIn) {
                kept.add(from);
            }
            if (fromIn != toIn) {
                kept.add(from.lerp(to, fromOff / (fromOff - toOff)));
            }
        }
        return kept;
    }
}
