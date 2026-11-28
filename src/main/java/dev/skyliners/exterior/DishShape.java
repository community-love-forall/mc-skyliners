package dev.skyliners.exterior;

import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.BitSetDiscreteVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class DishShape {
    private static final double CELL = 0.25;
    private static final int PER_BLOCK = 4;
    private static final int CELLS = (2 * SatelliteDishBlockEntity.REACH_BLOCKS + 1) * PER_BLOCK;
    private static final double GRID_FROM = -SatelliteDishBlockEntity.REACH_BLOCKS;
    private static final double LEAST_HALF = 0.13;
    private static final double MIDDLE = 8;
    private static final double[][] PARTS = {{9, 7.5, 10.1}, {1.7, 10, 12}, {0.6, 1, 9}, {1.5, -1.6, 1}};

    private DishShape() {
    }

    static VoxelShape of(Matrix4f pose, float scale) {
        Matrix4f toModel = new Matrix4f(pose).invert();
        double least = LEAST_HALF * 16 / scale;
        boolean[] taken = new boolean[CELLS * CELLS * CELLS];
        int[] low = {CELLS, CELLS, CELLS};
        int[] high = {-1, -1, -1};
        Vector3f at = new Vector3f();
        for (int cell = 0; cell < taken.length; cell++) {
            int[] index = {cell % CELLS, cell / CELLS % CELLS, cell / (CELLS * CELLS)};
            at.set(middleOf(index[0]), middleOf(index[1]), middleOf(index[2]));
            toModel.transformPosition(at).mul(16);
            taken[cell] = inDish(at, least);
            for (int axis = 0; taken[cell] && axis < 3; axis++) {
                low[axis] = Math.min(low[axis], index[axis]);
                high[axis] = Math.max(high[axis], index[axis]);
            }
        }
        return high[0] < 0 ? Shapes.empty() : grid(taken, low, high);
    }

    private static VoxelShape grid(boolean[] taken, int[] low, int[] high) {
        BitSetDiscreteVoxelShape cells = new BitSetDiscreteVoxelShape(high[0] - low[0] + 1, high[1] - low[1] + 1, high[2] - low[2] + 1);
        for (int cell = 0; cell < taken.length; cell++) {
            if (taken[cell]) {
                cells.fill(cell % CELLS - low[0], cell / CELLS % CELLS - low[1], cell / (CELLS * CELLS) - low[2]);
            }
        }
        return new ArrayVoxelShape(cells, lines(low[0], high[0]), lines(low[1], high[1]), lines(low[2], high[2])) {
        };
    }

    private static double[] lines(int low, int high) {
        double[] lines = new double[high - low + 2];
        for (int line = 0; line < lines.length; line++) {
            lines[line] = GRID_FROM + (low + line) * CELL;
        }
        return lines;
    }

    private static float middleOf(int index) {
        return (float) (GRID_FROM + (index + 0.5) * CELL);
    }

    private static boolean inDish(Vector3f at, double least) {
        double across = Math.hypot(at.x - MIDDLE, at.y - MIDDLE);
        for (double[] part : PARTS) {
            double middle = (part[1] + part[2]) / 2;
            boolean along = Math.abs(at.z - middle) <= Math.max((part[2] - part[1]) / 2, least);
            if (along && across <= Math.max(part[0], least)) {
                return true;
            }
        }
        return false;
    }
}
