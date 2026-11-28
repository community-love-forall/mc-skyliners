package dev.skyliners.block;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;

public final class Turning {
    private static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final String FRAME = "Frame";
    private static final Rotation[] TURNS = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};

    private Turning() {
    }

    public static void save(CompoundTag tag, BlockState state) {
        if (state.hasProperty(FACING)) {
            tag.putString(FRAME, state.getValue(FACING).getSerializedName());
        }
    }

    public static Rotation since(CompoundTag tag, BlockState state) {
        Direction then = Direction.byName(tag.getString(FRAME));
        return then == null || !state.hasProperty(FACING) ? Rotation.NONE : between(then, state.getValue(FACING));
    }

    static Rotation between(Direction from, Direction to) {
        for (Rotation turn : TURNS) {
            if (turn.rotate(from) == to) {
                return turn;
            }
        }
        return Rotation.NONE;
    }

    @Nullable
    public static BlockPos turn(@Nullable BlockPos offset, Rotation turn) {
        return offset == null ? null : offset.rotate(turn);
    }

    public static List<BlockPos> turn(List<BlockPos> offsets, Rotation turn) {
        return turn == Rotation.NONE ? offsets : offsets.stream().map(offset -> offset.rotate(turn)).toList();
    }

    public static void mend(Level level, BlockPos origin, Collection<BlockPos> offsets, Predicate<BlockState> right, Consumer<Rotation> turn) {
        if (level.isClientSide) {
            return;
        }
        int[] leading = new int[TURNS.length];
        for (int i = 0; i < TURNS.length; i++) {
            for (BlockPos offset : offsets) {
                BlockPos at = origin.offset(offset.rotate(TURNS[i]));
                if (level.isLoaded(at) && right.test(level.getBlockState(at))) {
                    leading[i]++;
                }
            }
            if (i == 0 && leading[0] == offsets.size()) {
                return;
            }
        }
        int best = 0;
        for (int i = 1; i < TURNS.length; i++) {
            if (leading[i] > leading[best]) {
                best = i;
            }
        }
        if (best == 0) {
            return;
        }
        for (int i = 1; i < TURNS.length; i++) {
            if (i != best && leading[i] == leading[best]) {
                return;
            }
        }
        turn.accept(TURNS[best]);
    }
}
