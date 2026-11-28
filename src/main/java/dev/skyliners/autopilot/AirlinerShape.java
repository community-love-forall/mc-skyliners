package dev.skyliners.autopilot;

import dev.skyliners.block.RetractableLegBlockEntity;
import dev.skyliners.compat.SableFlight;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

final class AirlinerShape {
    private static final int COLUMNS_PER_TICK = 1500;
    private static final int GEAR_LAYER = 1;
    static final int NOTHING = Integer.MAX_VALUE;

    @Nullable
    private BoundingBox box;
    private int wheels;
    private int nextX;
    private int nextZ;
    private boolean measured;
    private BlockPos autopilot = BlockPos.ZERO;
    private Direction forward = Direction.NORTH;
    private Direction right = Direction.EAST;
    private int[] body = new int[0];
    private int reach;
    private int left = Integer.MAX_VALUE;
    private int rightmost = Integer.MIN_VALUE;
    private int front = Integer.MIN_VALUE;
    private int rear = Integer.MAX_VALUE;
    private int gearLeft = Integer.MAX_VALUE;
    private int gearRight = Integer.MIN_VALUE;
    private int gearFront = Integer.MIN_VALUE;
    private int gearRear = Integer.MAX_VALUE;

    boolean measured() {
        return measured && gearLeft <= gearRight;
    }

    void measure(Level level, BlockPos at, Direction nose) {
        if (measured) {
            return;
        }
        if (box == null && !start(level, at, nose)) {
            return;
        }
        BlockPos.MutableBlockPos column = new BlockPos.MutableBlockPos();
        for (int done = 0; done < COLUMNS_PER_TICK && !measured; done++) {
            lookDown(level, column.set(nextX, box.minY(), nextZ));
            advance();
        }
    }

    private boolean start(Level level, BlockPos at, Direction nose) {
        BoundingBox blocks = SableFlight.blocks(level, Vec3.atCenterOf(at));
        if (blocks == null) {
            return false;
        }
        box = blocks;
        autopilot = at;
        forward = nose;
        right = nose.getClockWise();
        List<BlockPos> stowed = RetractableLegBlockEntity.stowedWithin(level, blocks);
        wheels = Math.min(blocks.minY(), stowed.stream().mapToInt(BlockPos::getY).min().orElse(blocks.minY()));
        nextX = blocks.minX();
        nextZ = blocks.minZ();
        reach = Math.max(Math.max(Math.abs(blocks.minX() - at.getX()), Math.abs(blocks.maxX() - at.getX())),
            Math.max(Math.abs(blocks.minZ() - at.getZ()), Math.abs(blocks.maxZ() - at.getZ())));
        body = new int[2 * reach + 1];
        Arrays.fill(body, NOTHING);
        stowed.forEach(pos -> note(pos.getX(), pos.getZ(), pos.getY() - wheels));
        return true;
    }

    private void advance() {
        nextX++;
        if (nextX <= box.maxX()) {
            return;
        }
        nextX = box.minX();
        nextZ++;
        measured = nextZ > box.maxZ();
    }

    private void lookDown(Level level, BlockPos.MutableBlockPos column) {
        for (int y = box.minY(); y <= box.maxY(); y++) {
            if (!level.getBlockState(column.setY(y)).isAir()) {
                note(column.getX(), column.getZ(), y - wheels);
                return;
            }
        }
    }

    private void note(int x, int z, int height) {
        int dx = x - autopilot.getX();
        int dz = z - autopilot.getZ();
        int out = dx * right.getStepX() + dz * right.getStepZ();
        int ahead = dx * forward.getStepX() + dz * forward.getStepZ();
        left = Math.min(left, out);
        rightmost = Math.max(rightmost, out);
        front = Math.max(front, ahead);
        rear = Math.min(rear, ahead);
        if (height > GEAR_LAYER) {
            body[out + reach] = Math.min(body[out + reach], height);
            return;
        }
        gearLeft = Math.min(gearLeft, out);
        gearRight = Math.max(gearRight, out);
        gearFront = Math.max(gearFront, ahead);
        gearRear = Math.min(gearRear, ahead);
    }

    int halfSpan() {
        return Math.max(-left, rightmost);
    }

    int ahead() {
        return Math.max(0, front);
    }

    int behind() {
        return Math.max(0, -rear);
    }

    int gearLeft() {
        return gearLeft;
    }

    int gearRight() {
        return gearRight;
    }

    int gearFront() {
        return gearFront;
    }

    int gearRear() {
        return gearRear;
    }

    int body(int out) {
        int index = out + reach;
        return index < 0 || index >= body.length ? NOTHING : body[index];
    }
}
