package dev.skyliners.block;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class Lining {
    private static final BooleanProperty[] SIDES = new BooleanProperty[Direction.values().length];
    private static final int CONTEXT_BITS = 4;
    private static final int[][] LINED = new int[LinedShellBlock.Side.values().length][ShellGeometry.COUNT];
    private static final float FLOOR_CUT = 0.95F;
    private static final float CEILING_CUT = -0.5F;
    private static final double ALONG = 1e-3;

    static {
        for (Direction side : Direction.values()) {
            SIDES[side.get3DDataValue()] = BooleanProperty.create("lined_" + side.getSerializedName());
        }
        for (int shape = 0; shape < ShellGeometry.COUNT; shape++) {
            double[] out = ShellGeometry.outward(shape);
            List<ShellGeometry.Face> faces = ShellGeometry.faces(shape);
            for (int i = 0; i < faces.size(); i++) {
                Direction side = faces.get(i).side();
                double way = side == null ? 1 : side.getStepX() * out[0] + side.getStepY() * out[1] + side.getStepZ() * out[2];
                if (way < -ALONG) {
                    LINED[LinedShellBlock.Side.BACK.ordinal()][shape] |= 1 << i;
                }
                if (way > ALONG) {
                    LINED[LinedShellBlock.Side.CUT.ordinal()][shape] |= 1 << i;
                }
                if (way >= -ALONG) {
                    LINED[LinedShellBlock.Side.CUT_ALONG.ordinal()][shape] |= 1 << i;
                }
            }
        }
    }

    private Lining() {
    }

    public enum Look {
        SKIN, SIDEWALL, CEILING, FLOOR, DADO, REVEAL, REVEAL_LEFT, REVEAL_PAIR, REVEAL_HEAD, REVEAL_SILL, DADO_SILL
    }

    private static final Look[] LOOKS = Look.values();

    public static BooleanProperty side(Direction side) {
        return SIDES[side.get3DDataValue()];
    }

    public static void define(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIDES);
    }

    public static BlockState plated(BlockState state) {
        for (BooleanProperty side : SIDES) {
            state = state.setValue(side, false);
        }
        return state;
    }

    public static boolean keepsSides(BlockState state) {
        return state.hasProperty(SIDES[0]);
    }

    public static BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            turned = turned.setValue(side(rotation.rotate(side)), state.getValue(side(side)));
        }
        return turned;
    }

    public static BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            mirrored = mirrored.setValue(side(mirror.mirror(side)), state.getValue(side(side)));
        }
        return mirrored;
    }

    public static int faces(BlockState state) {
        if (state.getBlock() instanceof LinedShellBlock) {
            return faces(ShellBlock.shape(state), state.getValue(LinedShellBlock.LINED));
        }
        if (state.getBlock() instanceof RocketLinedCoverBlock) {
            return faces(ShellBlock.shape(state), LinedShellBlock.Side.BACK);
        }
        if (!keepsSides(state)) {
            return 0;
        }
        int lined = 0;
        List<ShellGeometry.Face> faces = ShellGeometry.faces(ShellGeometry.WHOLE);
        for (int i = 0; i < faces.size(); i++) {
            if (state.getValue(side(faces.get(i).side()))) {
                lined |= 1 << i;
            }
        }
        return lined;
    }

    public static int faces(int shape, LinedShellBlock.Side side) {
        return LINED[side.ordinal()][shape];
    }

    public static int context(BlockGetter level, BlockPos pos, BlockState state) {
        int lined = faces(state);
        if (lined == 0) {
            return 0;
        }
        int context = 0;
        List<ShellGeometry.Face> faces = ShellGeometry.faces(ShellBlock.shape(state));
        for (int i = 0; i < faces.size(); i++) {
            Direction side = faces.get(i).side();
            if ((lined & 1 << i) != 0 && side != null) {
                Look look = around(level, pos, side);
                if (look != null) {
                    context |= look.ordinal() << CONTEXT_BITS * side.get3DDataValue();
                }
            }
        }
        return context;
    }

    public static Look look(ShellGeometry.Face face, boolean lined, int context) {
        if (!lined) {
            return Look.SKIN;
        }
        Direction side = face.side();
        if (side == null) {
            return face.ny() >= FLOOR_CUT ? Look.FLOOR : face.ny() <= CEILING_CUT ? Look.CEILING : Look.SIDEWALL;
        }
        int around = context >> CONTEXT_BITS * side.get3DDataValue() & (1 << CONTEXT_BITS) - 1;
        if (around != 0) {
            return LOOKS[around];
        }
        return side == Direction.UP ? Look.FLOOR : side == Direction.DOWN ? Look.CEILING : Look.SIDEWALL;
    }

    private static Look around(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos front = pos.relative(side);
        if (CabinWindowBlock.isPane(level.getBlockState(front))) {
            return Look.SIDEWALL;
        }
        if (side.getAxis().isVertical()) {
            return null;
        }
        Direction right = side.getCounterClockWise();
        boolean onRight = CabinWindowBlock.isPane(level.getBlockState(pos.relative(right)));
        boolean onLeft = CabinWindowBlock.isPane(level.getBlockState(pos.relative(right.getOpposite())));
        if (onRight || onLeft) {
            return onRight && onLeft ? Look.REVEAL_PAIR : onRight ? Look.REVEAL : Look.REVEAL_LEFT;
        }
        if (CabinWindowBlock.isPane(level.getBlockState(pos.below()))) {
            return Look.REVEAL_HEAD;
        }
        BlockPos floor = front.below();
        BlockState under = level.getBlockState(floor);
        boolean dado = under.isSolidRender(level, floor) && !keepsSides(under) && !(under.getBlock() instanceof ShellBlock);
        if (CabinWindowBlock.isPane(level.getBlockState(pos.above()))) {
            return dado ? Look.DADO_SILL : Look.REVEAL_SILL;
        }
        return dado ? Look.DADO : null;
    }
}
