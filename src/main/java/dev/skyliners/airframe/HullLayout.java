package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.OvalWindowPieceBlock;
import dev.skyliners.block.ShellBlock;
import dev.skyliners.block.ShellGeometry;
import dev.skyliners.block.SteelGirderBlock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

abstract class HullLayout implements Layout {
    final Map<BlockPos, BlockState> cells = new HashMap<>();
    private final Map<BlockPos, Fitting> fittings = new HashMap<>();
    private int air = -1;

    abstract SurfaceCut.Surface surface();

    abstract Box airBox();

    abstract int handedBack();

    record Box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
    }

    void set(int x, int y, int z, BlockState state) {
        cells.put(new BlockPos(x, y, z), state);
    }

    void keepClear(int x, int y, int z) {
        set(x, y, z, Blocks.AIR.defaultBlockState());
    }

    BlockState stateAt(int x, int y, int z) {
        return stateAt(new BlockPos(x, y, z));
    }

    private BlockState stateAt(BlockPos at) {
        return cells.getOrDefault(at, Blocks.AIR.defaultBlockState());
    }

    void joinGirders() {
        Map<BlockPos, BlockState> joined = new HashMap<>();
        for (Map.Entry<BlockPos, BlockState> cell : cells.entrySet()) {
            BlockPos at = cell.getKey();
            if (cell.getValue().getBlock() instanceof SteelGirderBlock) {
                joined.put(at, SteelGirderBlock.joined(cell.getValue(), way -> stateAt(at.relative(way))));
            }
        }
        cells.putAll(joined);
    }

    boolean isOpen(int x, int y, int z) {
        return !cells.containsKey(new BlockPos(x, y, z));
    }

    boolean inside(int x, int y, int z) {
        return surface().depth(x, y + 0.5, z) < -1;
    }

    boolean inFrom(int x, int y, int z, double blocks) {
        return surface().depth(x, y + 0.5, z) < -blocks;
    }

    boolean withinSurface(BlockPos at) {
        return surface().depth(at.getX(), at.getY() + 0.5, at.getZ()) < 0;
    }

    void fit(BlockPos at, Fitting fitting) {
        fittings.put(at, fitting);
    }

    static boolean skin(BlockState state) {
        return state.getBlock() instanceof ShellBlock || state.getBlock() instanceof OvalWindowPieceBlock;
    }

    boolean seenFromInside(BlockPos at, @Nullable Direction side) {
        if (side == null) {
            for (Direction any : Direction.values()) {
                if (seenFromInside(at, any)) {
                    return true;
                }
            }
            return false;
        }
        BlockPos next = at.relative(side);
        if (surface().depth(next.getX(), next.getY() + 0.5, next.getZ()) >= 0) {
            return false;
        }
        if (isOpen(next.getX(), next.getY(), next.getZ())) {
            return true;
        }
        BlockState there = stateAt(next.getX(), next.getY(), next.getZ());
        return !there.canOcclude() && !skin(there);
    }

    void glaze(int x, int y, int z, BlockState glass) {
        int shape = SurfaceCut.shape(surface(), x - 0.5, y, z - 0.5);
        if (shape == ShellGeometry.WHOLE && !touchesSky(x, y, z)) {
            cells.remove(new BlockPos(x, y, z));
            return;
        }
        set(x, y, z, shape == ShellGeometry.NONE ? glass : ShellBlock.withShape(glass, shape));
    }

    boolean touchesSky(int x, int y, int z) {
        for (Direction side : Direction.values()) {
            if (sky(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ())) {
                return true;
            }
        }
        return false;
    }

    private boolean sky(int x, int y, int z) {
        return SurfaceCut.shape(surface(), x - 0.5, y, z - 0.5) == ShellGeometry.NONE && surface().depth(x, y + 0.5, z) > 0;
    }

    BlockPos thruster(BlockState engine, int x, int y, int z, Direction pushes, EngineFlames flames) {
        return thruster(engine, x, y, z, pushes, flames, 1);
    }

    BlockPos thruster(BlockState engine, int x, int y, int z, Direction pushes, EngineFlames flames, double setting) {
        set(x, y, z, AirframePalette.with(engine, "facing", pushes.getSerializedName()));
        fittings.put(new BlockPos(x, y, z), Thrusters.thrust(flames, setting));
        BlockPos relay = new BlockPos(x, y, z).relative(pushes);
        cells.put(relay, SkylinersRegistry.THRUST_RELAY.get().defaultBlockState());
        return relay;
    }

    static List<BlockPos> offsets(BlockPos from, List<BlockPos> positions, Rotation rotation) {
        return positions.stream().map(pos -> pos.subtract(from).rotate(rotation)).toList();
    }

    void countAir() {
        int[] count = {0};
        forEachAir((x, y, z) -> count[0]++);
        air = count[0];
    }

    @FunctionalInterface
    private interface Cell {
        void at(int x, int y, int z);
    }

    void forEachInterior(Consumer<BlockPos> each) {
        forEachAir((x, y, z) -> each.accept(new BlockPos(x, y, z)));
    }

    private void forEachAir(Cell cell) {
        Box box = airBox();
        for (int y = box.minY(); y <= box.maxY(); y++) {
            for (int x = box.minX(); x <= box.maxX(); x++) {
                airRow(cell, box, x, y);
            }
        }
    }

    private void airRow(Cell cell, Box box, int x, int y) {
        for (int z = box.minZ(); z <= box.maxZ(); z++) {
            if (surface().depth(x, y + 0.5, z) < 0 && isOpen(x, y, z)) {
                cell.at(x, y, z);
            }
        }
    }

    @Override
    public void inOrder(BiConsumer<BlockPos, BlockState> cell) {
        BlockState open = Blocks.AIR.defaultBlockState();
        forEachAir((x, y, z) -> cell.accept(handed(new BlockPos(x, y, z)), open));
        List<Map.Entry<BlockPos, BlockState>> sorted = new ArrayList<>(cells.entrySet());
        sorted.sort((a, b) -> Integer.compare(a.getKey().getY(), b.getKey().getY()));
        sorted.forEach(entry -> cell.accept(handed(entry.getKey()), entry.getValue()));
    }

    private BlockPos handed(BlockPos inFrame) {
        return inFrame.offset(0, 0, handedBack());
    }

    @Override
    public int size() {
        return air + cells.size();
    }

    @Override
    public Map<BlockPos, Fitting> fittings() {
        Map<BlockPos, Fitting> handed = new HashMap<>();
        fittings.forEach((at, fitting) -> handed.put(handed(at), fitting));
        return handed;
    }

    @Override
    public boolean glued() {
        return false;
    }
}
