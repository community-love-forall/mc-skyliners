package dev.skyliners.airframe;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CabinWindowBlock;
import dev.skyliners.block.LinedShellBlock;
import dev.skyliners.block.Lining;
import dev.skyliners.block.ShellBlock;
import dev.skyliners.block.ShellGeometry;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

final class HullLining {
    private static final double PAST_CUT = 0.75;

    private enum Way {
        IN, OUT, SKIN
    }

    private final AirframeLayout layout;

    HullLining(AirframeLayout layout) {
        this.layout = layout;
    }

    void apply() {
        Map<BlockPos, BlockState> lined = new HashMap<>();
        for (Map.Entry<BlockPos, BlockState> cell : layout.cells().entrySet()) {
            BlockPos pos = cell.getKey();
            BlockState state = cell.getValue();
            BlockState lining = Lining.keepsSides(state) ? faced(pos, state)
                : state.is(SkylinersRegistry.AIRFRAME_SHELL.get()) ? shell(pos, state) : state;
            if (lining != state) {
                lined.put(pos, lining);
            }
        }
        lined.forEach((pos, state) -> layout.set(pos.getX(), pos.getY(), pos.getZ(), state));
    }

    private BlockState shell(BlockPos pos, BlockState state) {
        int shape = ShellBlock.shape(state);
        LinedShellBlock linedShell = SkylinersRegistry.AIRFRAME_LINED_SHELL.get();
        if (shape == ShellGeometry.WHOLE) {
            BlockState panel = layout.palette().hull();
            BlockState faced = faced(pos, panel);
            return faced != panel ? faced : state;
        }
        if (cutLooksIn(pos, shape)) {
            int along = Lining.faces(shape, LinedShellBlock.Side.CUT_ALONG) & ~Lining.faces(shape, LinedShellBlock.Side.CUT);
            return linedShell.lined(shape, onlyIn(pos, shape, along) ? LinedShellBlock.Side.CUT_ALONG : LinedShellBlock.Side.CUT);
        }
        boolean back = onlyIn(pos, shape, Lining.faces(shape, LinedShellBlock.Side.BACK));
        return back ? linedShell.lined(shape, LinedShellBlock.Side.BACK) : state;
    }

    private BlockState faced(BlockPos pos, BlockState state) {
        BlockState faced = state;
        for (Direction side : Direction.values()) {
            faced = faced.setValue(Lining.side(side), way(pos, side) == Way.IN);
        }
        return faced;
    }

    private boolean onlyIn(BlockPos pos, int shape, int faces) {
        List<ShellGeometry.Face> all = ShellGeometry.faces(shape);
        boolean in = false;
        for (int i = 0; i < all.size(); i++) {
            Direction side = all.get(i).side();
            if ((faces & 1 << i) == 0 || side == null) {
                continue;
            }
            Way way = way(pos, side);
            if (way == Way.OUT) {
                return false;
            }
            in |= way == Way.IN;
        }
        return in;
    }

    private Way way(BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side);
        BlockState there = layout.cells().get(next);
        if (there == null) {
            return Way.OUT;
        }
        boolean inside = layout.inFuselage(next.getX(), next.getY(), next.getZ());
        if (CabinWindowBlock.isPane(there)) {
            return inside ? Way.IN : Way.OUT;
        }
        if (there.getBlock() instanceof ShellBlock) {
            int shape = ShellBlock.shape(there);
            boolean open = shape != ShellGeometry.WHOLE && !ShellGeometry.whole(shape, side.getOpposite());
            return open && cutLooksIn(next, shape) ? Way.IN : Way.SKIN;
        }
        if (!inside) {
            return there.canOcclude() ? Way.SKIN : Way.OUT;
        }
        return layout.inSkin(next) ? Way.SKIN : Way.IN;
    }

    private boolean cutLooksIn(BlockPos pos, int shape) {
        for (ShellGeometry.Face face : ShellGeometry.faces(shape)) {
            if (face.side() != null) {
                continue;
            }
            double x = 0;
            double y = 0;
            double z = 0;
            for (float[] corner : face.corners()) {
                x += corner[0];
                y += corner[1];
                z += corner[2];
            }
            int corners = face.corners().size();
            return layout.inFuselageAt(pos.getX() + x / corners + face.nx() * PAST_CUT, pos.getY() + y / corners + face.ny() * PAST_CUT,
                pos.getZ() + z / corners + face.nz() * PAST_CUT);
        }
        return false;
    }
}
