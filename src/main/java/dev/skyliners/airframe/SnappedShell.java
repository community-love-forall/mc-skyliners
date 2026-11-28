package dev.skyliners.airframe;

import static dev.skyliners.airframe.AirframeShape.*;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CabinWindowBlock;
import dev.skyliners.block.CockpitGlassBlock;
import dev.skyliners.block.ShellBlock;
import dev.skyliners.block.ShellGeometry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

final class SnappedShell {
    private static final double SKIN_THICKNESS = 1.25;
    private static final double REACH = 3;
    private static final double WALK = 0.25;
    private static final int HALVINGS = 8;
    private static final double SLACK = 0.6;
    private static final int SETTLING = 4;
    private static final int SKIN_SEARCH = 2;
    private static final int WINDSCREEN_LAYERS = 3;

    private final AirframeLayout layout;
    private final double scale;
    private final Map<Long, Double> depths = new HashMap<>();
    private final Surface outer = new Surface(0);
    private final Surface inner = new Surface(SKIN_THICKNESS);

    SnappedShell(AirframeLayout layout) {
        this.layout = layout;
        this.scale = layout.scale();
    }

    private final class Surface {
        private final double offset;
        private final Map<Long, Integer> corners = new HashMap<>();

        Surface(double offset) {
            this.offset = offset;
        }

        double beyond(int i, int j, int k) {
            double depth = depth(i, j, k);
            return offset == 0 ? depth : -(depth + offset);
        }

        int corner(int i, int j, int k) {
            return corners.computeIfAbsent(key(i, j, k), ignored -> sideOf(i, j, k));
        }

        private int sideOf(int i, int j, int k) {
            double beyond = beyond(i, j, k);
            return beyond < -ShellGeometry.ON_SURFACE ? ShellGeometry.INSIDE : beyond > ShellGeometry.ON_SURFACE ? ShellGeometry.OUTSIDE : ShellGeometry.ON;
        }

        int[] pattern(BlockPos pos) {
            int[] pattern = new int[8];
            for (int corner = 0; corner < 8; corner++) {
                pattern[corner] = corner(pos.getX() + (corner & 1), pos.getY() + (corner >> 1 & 1), pos.getZ() + (corner >> 2 & 1));
            }
            return pattern;
        }

        int shape(BlockPos pos) {
            return ShellGeometry.snapped(pattern(pos));
        }

        void settle(List<BlockPos> blocks) {
            for (int round = 0; round < SETTLING; round++) {
                boolean nudged = false;
                for (BlockPos pos : blocks) {
                    if (shape(pos) == ShellGeometry.UNMATCHED) {
                        nudged |= nudge(pos);
                    }
                }
                if (!nudged) {
                    return;
                }
            }
        }

        private boolean nudge(BlockPos pos) {
            for (int corner = 0; corner < 8; corner++) {
                int i = pos.getX() + (corner & 1);
                int j = pos.getY() + (corner >> 1 & 1);
                int k = pos.getZ() + (corner >> 2 & 1);
                int was = corner(i, j, k);
                double beyond = beyond(i, j, k);
                int other = was != ShellGeometry.ON ? ShellGeometry.ON : beyond < 0 ? ShellGeometry.INSIDE : ShellGeometry.OUTSIDE;
                if (other == ShellGeometry.ON && Math.abs(beyond) > ShellGeometry.ON_SURFACE * (1 + SLACK)) {
                    continue;
                }
                List<BlockPos> around = around(i, j, k);
                List<BlockPos> matched = around.stream().filter(next -> shape(next) != ShellGeometry.UNMATCHED).toList();
                corners.put(key(i, j, k), other);
                if (shape(pos) != ShellGeometry.UNMATCHED && matched.stream().allMatch(next -> shape(next) != ShellGeometry.UNMATCHED)) {
                    return true;
                }
                corners.put(key(i, j, k), was);
            }
            return false;
        }
    }

    private static List<BlockPos> around(int i, int j, int k) {
        List<BlockPos> around = new ArrayList<>(8);
        for (int corner = 0; corner < 8; corner++) {
            around.add(new BlockPos(i - (corner & 1), j - (corner >> 1 & 1), k - (corner >> 2 & 1)));
        }
        return around;
    }

    void apply() {
        int halfWidth = (int) Math.ceil(WIDTH / 2 * scale) + 2;
        int height = (int) Math.ceil(HEIGHT * scale) + 2;
        int length = (int) Math.ceil(LENGTH * scale) + 2;
        int noseEnd = (int) Math.floor(NOSE_LENGTH * scale);
        List<BlockPos> cutOuter = new ArrayList<>();
        List<BlockPos> cutInner = new ArrayList<>();
        for (int z = -2; z <= length; z++) {
            for (int y = -2; y <= height; y++) {
                for (int x = -halfWidth; x <= halfWidth; x++) {
                    collectCut(new BlockPos(x, y, z), z <= noseEnd, cutOuter, cutInner);
                }
            }
        }
        outer.settle(cutOuter);
        inner.settle(cutInner);
        Map<BlockPos, BlockState> shaped = new HashMap<>();
        for (BlockPos pos : cutOuter) {
            outside(pos, shaped);
        }
        for (BlockPos pos : cutInner) {
            if (!shaped.containsKey(pos)) {
                inside(pos, shaped);
            }
        }
        shaped.forEach((pos, state) -> layout.set(pos.getX(), pos.getY(), pos.getZ(), state));
        thinWindscreen();
    }

    private void collectCut(BlockPos pos, boolean inNose, List<BlockPos> cutOuter, List<BlockPos> cutInner) {
        int shape = outer.shape(pos);
        if (shape != ShellGeometry.WHOLE && shape != ShellGeometry.NONE) {
            cutOuter.add(pos);
        }
        if (inNose && shape == ShellGeometry.WHOLE && inner.shape(pos) != ShellGeometry.NONE) {
            cutInner.add(pos);
        }
    }

    private void thinWindscreen() {
        for (int layer = 0; layer < WINDSCREEN_LAYERS; layer++) {
            List<BlockPos> inner = layout.cells().entrySet().stream()
                .filter(cell -> cell.getValue().is(SkylinersRegistry.COCKPIT_GLASS.get()))
                .filter(cell -> underSurface(cell.getKey()) && openInside(cell.getKey()))
                .map(Map.Entry::getKey)
                .toList();
            inner.forEach(pos -> layout.set(pos.getX(), pos.getY(), pos.getZ(), Blocks.AIR.defaultBlockState()));
        }
    }

    private boolean underSurface(BlockPos pos) {
        return Arrays.stream(outer.pattern(pos)).allMatch(corner -> corner == ShellGeometry.INSIDE);
    }

    private boolean openInside(BlockPos pos) {
        return Arrays.stream(Direction.values()).anyMatch(side -> layout.isOpen(pos.getX() + side.getStepX(), pos.getY() + side.getStepY(),
            pos.getZ() + side.getStepZ()));
    }

    private void outside(BlockPos pos, Map<BlockPos, BlockState> shaped) {
        int shape = outer.shape(pos);
        if (shape == ShellGeometry.UNMATCHED) {
            shape = layout.shapeAt(pos.getX(), pos.getY(), pos.getZ());
            if (shape <= ShellGeometry.WHOLE) {
                return;
            }
        }
        BlockState state = layout.stateAt(pos.getX(), pos.getY(), pos.getZ());
        boolean inside = layout.inFuselage(pos.getX(), pos.getY(), pos.getZ());
        if (inside && isSkin(state)) {
            if (!layout.nextToFitting(pos, false) && !layout.nextToDoor(pos) && !nextToGap(pos)) {
                put(shaped, pos, state, shape);
            }
        } else if (!inside && !layout.cells().containsKey(pos)) {
            if (!layout.nextToFitting(pos, true)) {
                put(shaped, pos, material(pos), shape);
            }
        } else if (inside && layout.isOpen(pos.getX(), pos.getY(), pos.getZ()) && fillable(pos)) {
            put(shaped, pos, material(pos), nextToGap(pos) ? ShellGeometry.WHOLE : shape);
        }
    }

    private boolean nextToGap(BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            int shape = outer.shape(next);
            if (shape != ShellGeometry.WHOLE && shape != ShellGeometry.NONE && layout.isOpen(next.getX(), next.getY(), next.getZ())
                && layout.inFuselage(next.getX(), next.getY(), next.getZ()) && !fillable(next)) {
                return true;
            }
        }
        return false;
    }

    private void inside(BlockPos pos, Map<BlockPos, BlockState> shaped) {
        int shape = inner.shape(pos);
        if (shape == ShellGeometry.UNMATCHED || shape == ShellGeometry.NONE) {
            return;
        }
        BlockState state = layout.stateAt(pos.getX(), pos.getY(), pos.getZ());
        if (isSkin(state) && layout.inSkin(pos)) {
            if (shape != ShellGeometry.WHOLE && againstSkinOnly(pos) && !layout.nextToDoor(pos) && !windscreen(state)) {
                put(shaped, pos, state, shape);
            }
        } else if (layout.isOpen(pos.getX(), pos.getY(), pos.getZ()) && fillable(pos)) {
            BlockState material = material(pos);
            if (!windscreen(material)) {
                put(shaped, pos, material, shape);
            }
        }
    }

    private static boolean windscreen(BlockState state) {
        return state.is(SkylinersRegistry.COCKPIT_GLASS.get());
    }

    private void put(Map<BlockPos, BlockState> shaped, BlockPos pos, BlockState material, int shape) {
        BlockState state = cutAs(material);
        if (!ShellBlock.takes(state, shape)) {
            shape = layout.shapeAt(pos.getX(), pos.getY(), pos.getZ());
            if (shape <= ShellGeometry.WHOLE || !ShellBlock.takes(state, shape)) {
                return;
            }
        }
        shaped.put(pos, ShellBlock.withShape(state, shape));
    }

    private static BlockState cutAs(BlockState material) {
        if (material.getBlock() instanceof CockpitGlassBlock) {
            return material.getBlock().defaultBlockState();
        }
        if (CabinWindowBlock.isPane(material)) {
            return SkylinersRegistry.CABIN_WINDOW_SHELL.get().defaultBlockState();
        }
        return SkylinersRegistry.AIRFRAME_SHELL.get().defaultBlockState();
    }

    private boolean isSkin(BlockState state) {
        return state.is(layout.palette().hull().getBlock()) || state.getBlock() instanceof CockpitGlassBlock || CabinWindowBlock.isPane(state);
    }

    private BlockState material(BlockPos pos) {
        BlockState skin = nearestSkin(pos);
        boolean windscreen = skin.is(SkylinersRegistry.COCKPIT_GLASS.get()) || skin.is(layout.palette().hull().getBlock());
        if (!windscreen) {
            return skin;
        }
        boolean glass = layout.inFuselage(pos.getX(), pos.getY(), pos.getZ())
            ? Windscreen.covers((pos.getY() + 0.5) / scale, (pos.getZ() + 0.5) / scale)
            : layout.windscreenAt(pos);
        return glass ? SkylinersRegistry.COCKPIT_GLASS.get().defaultBlockState() : layout.palette().hull();
    }

    private BlockState nearestSkin(BlockPos pos) {
        double[] out = AirframeShape.outward(pos.getX() / scale, (pos.getY() + 0.5) / scale, (pos.getZ() + 0.5) / scale);
        int toward = layout.inFuselage(pos.getX(), pos.getY(), pos.getZ()) ? 1 : -1;
        for (int reach = 1; reach <= SKIN_SEARCH; reach++) {
            BlockState best = null;
            double square = 0;
            for (BlockPos next : BlockPos.betweenClosed(pos.offset(-reach, -reach, -reach), pos.offset(reach, reach, reach))) {
                int dx = next.getX() - pos.getX();
                int dy = next.getY() - pos.getY();
                int dz = next.getZ() - pos.getZ();
                double way = toward * (dx * out[0] + dy * out[1] + dz * out[2]) / Math.sqrt(dx * dx + dy * dy + dz * dz + 1e-9);
                BlockState state = layout.stateAt(next.getX(), next.getY(), next.getZ());
                if (way > square && isSkin(state)) {
                    square = way;
                    best = state;
                }
            }
            if (best != null) {
                return best;
            }
        }
        return layout.palette().hull();
    }

    private boolean fillable(BlockPos pos) {
        if (pos.equals(layout.assemblerSpot())) {
            return false;
        }
        for (Direction side : Direction.values()) {
            BlockState next = layout.stateAt(pos.getX() + side.getStepX(), pos.getY() + side.getStepY(), pos.getZ() + side.getStepZ());
            if (!next.isAir() && !isSkin(next) && !next.is(layout.palette().floor().getBlock())) {
                return false;
            }
        }
        return true;
    }

    private boolean againstSkinOnly(BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos next = pos.relative(side);
            BlockState state = layout.stateAt(next.getX(), next.getY(), next.getZ());
            boolean skin = isSkin(state) && layout.inSkin(next) || state.is(layout.palette().light().getBlock());
            if (!skin && !state.isAir()) {
                return false;
            }
        }
        return true;
    }

    private double depth(int i, int j, int k) {
        return depths.computeIfAbsent(key(i, j, k), ignored -> measureDepth(i, j, k));
    }

    private double measureDepth(int i, int j, int k) {
        double[] corner = {(i - 0.5) / scale, j / scale, k / scale};
        boolean inside = AirframeShape.inFuselage(corner[0], corner[1], corner[2]);
        double[] out = AirframeShape.outward(corner[0], corner[1], corner[2]);
        double toward = inside ? 1 : -1;
        double nearest = crossing(corner, new double[]{toward * out[0], toward * out[1], toward * out[2]}, inside, REACH);
        boolean nearEnd = k < REACH || k > LENGTH * scale - REACH;
        if (nearest < REACH || nearEnd) {
            for (Direction side : Direction.values()) {
                nearest = Math.min(nearest, crossing(corner, new double[]{side.getStepX(), side.getStepY(), side.getStepZ()}, inside, nearest));
            }
        }
        return inside ? -nearest : nearest;
    }

    private double crossing(double[] from, double[] way, boolean inside, double limit) {
        for (double reached = WALK; reached <= limit + WALK / 2; reached += WALK) {
            if (inFuselage(from, way, reached) != inside) {
                return Math.min(limit, edgeBetween(from, way, inside, reached - WALK, reached));
            }
        }
        return limit;
    }

    private double edgeBetween(double[] from, double[] way, boolean inside, double near, double far) {
        for (int halving = 0; halving < HALVINGS; halving++) {
            double middle = (near + far) / 2;
            if (inFuselage(from, way, middle) == inside) {
                near = middle;
            } else {
                far = middle;
            }
        }
        return (near + far) / 2;
    }

    private boolean inFuselage(double[] from, double[] way, double blocks) {
        return AirframeShape.inFuselage(from[0] + way[0] * blocks / scale, from[1] + way[1] * blocks / scale, from[2] + way[2] * blocks / scale);
    }

    private static long key(int i, int j, int k) {
        return ((long) (i + (1 << 20)) << 42) | ((long) (j + (1 << 20)) << 21) | (k + (1 << 20));
    }
}
