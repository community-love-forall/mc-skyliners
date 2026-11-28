package dev.skyliners.block;

import dev.skyliners.compat.SableFlight;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

abstract class LaserLook {
    static final int ROWS = 6;
    private static final int RAYS_PER_TICK = 6;
    private static final int SPREAD = 3;
    private static final int SPREAD_NEAR = 2;
    private static final int[] SPREAD_REACHES = {SPREAD, SPREAD_NEAR};
    private static final double STUMPS = 3;
    private static final int MOST_SPREAD = 96;
    private static final List<BlockPos> AROUND = BlockPos.betweenClosedStream(-1, -1, -1, 1, 1, 1)
        .filter(step -> !step.equals(BlockPos.ZERO))
        .map(BlockPos::immutable)
        .toList();
    private static final double WHEEL_HUBS = 0.5;

    protected double low;
    protected double high;
    private int next;
    private final List<Obstacle> found = new ArrayList<>();
    private List<Obstacle> obstacles = List.of();
    private final Deque<BlockPos> spreading = new ArrayDeque<>();

    record Lookout(Vec3 muzzle, Vec3 path, Vec3 right, Vec3 up, double range) {
    }

    protected record Ray(Vec3 from, Vec3 way) {
    }

    private record Obstacle(BlockPos pos, double distance) {
    }

    void outline(BoundingBox blocks, BlockPos turret, Direction nose, double muzzleY) {
        low = blocks.minY() + WHEEL_HUBS - muzzleY;
        high = blocks.maxY() + 1 - muzzleY;
    }

    protected double rise(int row) {
        return low + (high - low) * row / (ROWS - 1);
    }

    protected abstract int rays();

    protected abstract Ray ray(int index, Lookout look);

    abstract boolean inWay(Lookout look, Vec3 point);

    protected void swept() {
    }

    void sweep(Level level, Lookout look) {
        for (int i = 0; i < RAYS_PER_TICK; i++) {
            cast(level, ray(next, look), look.range());
            next++;
            if (next == rays()) {
                finish();
            }
        }
    }

    private void cast(Level level, Ray ray, double range) {
        BlockHitResult hit = level.clip(new ClipContext(ray.from(), ray.from().add(ray.way().scale(range)), ClipContext.Block.COLLIDER,
            ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.BLOCK && !SableFlight.aboard(level, Vec3.atCenterOf(hit.getBlockPos()))) {
            found.add(new Obstacle(hit.getBlockPos(), hit.getLocation().distanceTo(ray.from())));
        }
    }

    private void finish() {
        found.sort(Comparator.comparingDouble(Obstacle::distance));
        obstacles = List.copyOf(found);
        found.clear();
        next = 0;
        swept();
    }

    @Nullable
    BlockPos next(Level level) {
        while (!spreading.isEmpty()) {
            BlockPos pos = spreading.removeFirst();
            if (!level.getBlockState(pos).isAir()) {
                return pos;
            }
        }
        return nearest(level);
    }

    void spread(Level level, BlockPos struck, Lookout look, double floor) {
        for (BlockPos step : AROUND) {
            BlockPos to = spreadTo(level, look, struck, step, floor);
            if (to != null && spreading.size() < MOST_SPREAD) {
                spreading.addLast(to);
            }
        }
    }

    @Nullable
    private BlockPos spreadTo(Level level, Lookout look, BlockPos struck, BlockPos step, double floor) {
        for (int reach : SPREAD_REACHES) {
            BlockPos at = struck.offset(step.multiply(reach));
            if (at.getY() + 1 > floor && underOrInWay(look, Vec3.atCenterOf(at)) && !level.getBlockState(at).isAir()) {
                return at;
            }
        }
        return null;
    }

    private boolean underOrInWay(Lookout look, Vec3 point) {
        return inWay(look, point) || inWay(look, point.add(look.up().scale(STUMPS)));
    }

    void forget() {
        spreading.clear();
        found.clear();
        obstacles = List.of();
        next = 0;
    }

    @Nullable
    private BlockPos nearest(Level level) {
        List<Obstacle> queue = new ArrayList<>(obstacles);
        BlockPos found = null;
        while (!queue.isEmpty() && found == null) {
            BlockPos pos = queue.removeFirst().pos();
            if (!level.getBlockState(pos).isAir()) {
                found = pos;
            }
        }
        obstacles = List.copyOf(queue);
        return found;
    }
}
