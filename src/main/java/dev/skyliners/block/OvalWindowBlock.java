package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class OvalWindowBlock extends StandingWindowBlock {
    private static final MapCodec<OvalWindowBlock> CODEC = simpleCodec(OvalWindowBlock::new);
    public static final int COLUMNS = Size.ROCKET.columns();
    public static final int ROWS = Size.ROCKET.rows();
    public static final IntegerProperty COLUMN = IntegerProperty.create("column", 0, COLUMNS - 1);
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, ROWS - 1);
    public static final EnumProperty<Wall> WALL = EnumProperty.create("wall", Wall.class);

    public enum Span {
        THREE_BY_FOUR(3, 4), THREE_BY_THREE(3, 3), TWO_BY_FOUR(2, 4), TWO_BY_THREE(2, 3), THREE_BY_TWO(3, 2),
        ONE_BY_FOUR(1, 4), TWO_BY_TWO(2, 2), ONE_BY_THREE(1, 3), THREE_BY_ONE(3, 1), ONE_BY_TWO(1, 2), TWO_BY_ONE(2, 1);

        private final Size size;

        Span(int columns, int rows) {
            this.size = Size.ofBlocks(columns, rows);
        }

        public Size size() {
            return size;
        }
    }

    public enum Wall implements StringRepresentable {
        COVER, ENTRY, CARGO, MESS, BUNKS, GREENHOUSE, POOL, CLUB, LAB, LOUNGE, COCKPIT,
        MATCHED;

        public static Wall of(RocketFinish finish) {
            for (Wall wall : values()) {
                if (wall.name().equals(finish.name())) {
                    return wall;
                }
            }
            return COVER;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public OvalWindowBlock(Properties properties) {
        super(properties, Size.ROCKET);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(COLUMN, 0).setValue(ROW, 0)
            .setValue(DIM, 0).setValue(WALL, Wall.COVER));
    }

    @Override
    protected MapCodec<? extends TransparentBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, COLUMN, ROW, DIM, WALL);
    }

    @Override
    protected List<BlockState> sizes(BlockState piece) {
        return Stream.concat(Stream.of(piece), SkylinersRegistry.SMALL_OVAL_WINDOW.get().spans(piece.getValue(FACING))).toList();
    }

    @Override
    protected IntegerProperty columnProperty() {
        return COLUMN;
    }

    @Override
    protected IntegerProperty rowProperty() {
        return ROW;
    }

    @Override
    protected FlatWindowBlock lyingFlat() {
        return SkylinersRegistry.FLAT_OVAL_WINDOW.get();
    }

    @Override
    protected BlockState handSet(BlockState piece) {
        return piece.setValue(WALL, Wall.MATCHED);
    }

    @Override
    public boolean setByHand(BlockState piece) {
        return piece.getValue(WALL) == Wall.MATCHED;
    }
}
