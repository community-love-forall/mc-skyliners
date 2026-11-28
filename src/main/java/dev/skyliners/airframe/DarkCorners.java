package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LightTone;
import dev.skyliners.block.OvalWindowPieceBlock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

final class DarkCorners {
    static final int UNLIT = 1;
    private static final int FULL = 15;

    private final HullLayout layout;
    private final Predicate<BlockPos> washed;
    private final Predicate<BlockPos> floored;
    private final HullLayout.Box box;
    private final int width;
    private final int height;
    private final boolean[] inside;
    private final byte[] light;
    private final List<BlockPos> interior = new ArrayList<>();

    private DarkCorners(HullLayout layout, Predicate<BlockPos> washed, Predicate<BlockPos> floored) {
        this.layout = layout;
        this.washed = washed;
        this.floored = floored;
        this.box = layout.airBox();
        this.width = box.maxX() - box.minX() + 1;
        this.height = box.maxY() - box.minY() + 1;
        int depth = box.maxZ() - box.minZ() + 1;
        this.inside = new boolean[width * height * depth];
        this.light = new byte[inside.length];
    }

    static int light(HullLayout layout, LightTone tone, ToIntFunction<BlockPos> least, Predicate<BlockPos> washed,
                     Predicate<BlockPos> floored) {
        DarkCorners pass = new DarkCorners(layout, washed, floored);
        layout.forEachInterior(pass.interior::add);
        pass.interior.forEach(at -> pass.inside[pass.index(at)] = true);
        pass.spreadFromLamps();
        int added = 0;
        for (BlockPos dark : pass.darkSpots(least)) {
            if (pass.lightAt(dark) < Math.max(UNLIT, least.applyAsInt(dark)) && pass.lightUp(dark, tone)) {
                added++;
            }
        }
        return added;
    }

    private void spreadFromLamps() {
        ArrayDeque<BlockPos> lit = new ArrayDeque<>();
        layout.cells.forEach((at, state) -> seed(lit, at, state.getLightEmission()));
        spread(lit);
    }

    private void seed(ArrayDeque<BlockPos> lit, BlockPos lamp, int emission) {
        if (emission <= 1) {
            return;
        }
        for (Direction side : Direction.values()) {
            raise(lit, lamp.relative(side), emission - 1);
        }
    }

    private void raise(ArrayDeque<BlockPos> lit, BlockPos at, int level) {
        if (!holds(at)) {
            return;
        }
        int through = level - keptOut(at);
        if (through <= 0 || light[index(at)] >= through) {
            return;
        }
        light[index(at)] = (byte) through;
        lit.add(at);
    }

    private int keptOut(BlockPos at) {
        if (inside[index(at)]) {
            return 0;
        }
        BlockState state = layout.stateAt(at.getX(), at.getY(), at.getZ());
        return state.isAir() ? FULL : state.getLightBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
    }

    private void spread(ArrayDeque<BlockPos> lit) {
        while (!lit.isEmpty()) {
            BlockPos at = lit.poll();
            int level = light[index(at)] - 1;
            if (level <= 0) {
                continue;
            }
            for (Direction side : Direction.values()) {
                raise(lit, at.relative(side), level);
            }
        }
    }

    private List<BlockPos> darkSpots(ToIntFunction<BlockPos> least) {
        List<BlockPos> dark = new ArrayList<>();
        interior.forEach(at -> addIfDark(dark, at, Math.max(UNLIT, least.applyAsInt(at))));
        dark.sort(Comparator.comparingInt((BlockPos at) -> at.getY()).thenComparingInt(at -> at.getX())
            .thenComparingInt(at -> at.getZ()));
        return dark;
    }

    private void addIfDark(List<BlockPos> dark, BlockPos at, int least) {
        if (lightAt(at) < least && standable(at)) {
            dark.add(at);
        }
    }

    private boolean standable(BlockPos at) {
        BlockPos above = at.above();
        if (!holds(above) || !inside[index(above)]) {
            return false;
        }
        BlockState floor = layout.stateAt(at.getX(), at.getY() - 1, at.getZ());
        return !floor.isAir() && floor.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP);
    }

    private boolean lightUp(BlockPos dark, LightTone tone) {
        BlockPos head = dark.above();
        boolean room = washed.test(head) && layout.isOpen(head.getX(), head.getY(), head.getZ());
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (room && solidWall(head.relative(side), side.getOpposite())) {
                return place(head, SkylinersRegistry.WALL_LIGHT.get().shining(side.getOpposite(), tone));
            }
        }
        boolean open = floored.test(dark) && layout.isOpen(dark.getX(), dark.getY(), dark.getZ());
        return open && place(dark, SkylinersRegistry.FLOOR_LIGHT.get().defaultBlockState());
    }

    private boolean solidWall(BlockPos at, Direction face) {
        BlockState wall = layout.stateAt(at.getX(), at.getY(), at.getZ());
        boolean window = wall.getBlock() instanceof OvalWindowPieceBlock;
        return !wall.isAir() && !window && wall.isFaceSturdy(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, face);
    }

    private boolean place(BlockPos at, BlockState lamp) {
        layout.set(at.getX(), at.getY(), at.getZ(), lamp);
        inside[index(at)] = false;
        ArrayDeque<BlockPos> lit = new ArrayDeque<>();
        seed(lit, at, lamp.getLightEmission());
        spread(lit);
        return true;
    }

    private int lightAt(BlockPos at) {
        return holds(at) ? light[index(at)] : 0;
    }

    private boolean holds(BlockPos at) {
        return at.getX() >= box.minX() && at.getX() <= box.maxX() && at.getY() >= box.minY() && at.getY() <= box.maxY()
            && at.getZ() >= box.minZ() && at.getZ() <= box.maxZ();
    }

    private int index(BlockPos at) {
        return ((at.getZ() - box.minZ()) * height + (at.getY() - box.minY())) * width + (at.getX() - box.minX());
    }
}
