package dev.skyliners.block;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class TouchPanel {
    private TouchPanel() {
    }

    public record Tile(double left, double bottom, double right, double top) {
        public boolean holds(double across, double up) {
            return across >= left && across < right && up >= bottom && up < top;
        }

        public double width() {
            return right - left;
        }

        public double height() {
            return top - bottom;
        }

        public double middleX() {
            return (left + right) / 2;
        }

        public double middleY() {
            return (bottom + top) / 2;
        }

        public double side() {
            return Math.min(width(), height());
        }

        public Tile inset(double by) {
            return new Tile(left + by, bottom + by, right - by, top - by);
        }
    }

    public record Toggle<A>(A whenOff, A whenOn) {
        public A action(boolean on) {
            return on ? whenOn : whenOff;
        }
    }

    public record Layout(List<Tile> tiles) {
        public Layout {
            tiles = List.copyOf(tiles);
        }

        public int at(double across, double up) {
            for (int tile = 0; tile < tiles.size(); tile++) {
                if (tiles.get(tile).holds(across, up)) {
                    return tile;
                }
            }
            return -1;
        }

        public int at(@Nullable WideScreenBlock.Touch touch) {
            return touch == null ? -1 : at(touch.across(), touch.up());
        }

        public Tile get(int tile) {
            return tiles.get(tile);
        }

        public int size() {
            return tiles.size();
        }

        public static Layout grid(int count, int columns, Tile area, boolean fromTop) {
            int rows = Math.max(1, Math.ceilDiv(count, columns));
            double rowHeight = area.height() / rows;
            List<Tile> tiles = new ArrayList<>();
            for (int tile = 0; tile < count; tile++) {
                int row = tile / columns;
                int inRow = Math.min(columns, count - row * columns);
                double width = area.width() / inRow;
                double left = area.left() + tile % columns * width;
                double bottom = fromTop ? area.top() - (row + 1) * rowHeight : area.bottom() + row * rowHeight;
                tiles.add(new Tile(left, bottom, left + width, bottom + rowHeight));
            }
            return new Layout(tiles);
        }

        public static Layout row(int count, Tile area) {
            return grid(count, count, area, false);
        }

        public static Layout column(int count, Tile area) {
            return grid(count, 1, area, true);
        }

        public static Layout crossings(double[][] columns, double[][] rows, double perBlock) {
            List<Tile> tiles = new ArrayList<>();
            for (double[] row : rows) {
                for (double[] column : columns) {
                    tiles.add(new Tile(column[0] / perBlock, row[0] / perBlock, column[1] / perBlock, row[1] / perBlock));
                }
            }
            return new Layout(tiles);
        }
    }

    @Nullable
    public static WideScreenBlock.Touch touched(Direction facing, BlockPos pos, BlockHitResult hit) {
        if (hit.getDirection() != facing) {
            return null;
        }
        Vec3 at = hit.getLocation().subtract(Vec3.atCenterOf(pos));
        Direction right = facing.getCounterClockWise();
        return new WideScreenBlock.Touch(at.x * right.getStepX() + at.z * right.getStepZ() + 0.5, at.y + 0.5);
    }
}
