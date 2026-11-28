package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class SmallOvalWindowBlock extends StandingWindowBlock {
    private static final MapCodec<SmallOvalWindowBlock> CODEC = simpleCodec(SmallOvalWindowBlock::new);
    static final List<Piece> PIECES = pieces();
    private static final Map<Piece, Integer> NUMBERS = numbers();
    public static final IntegerProperty PIECE = IntegerProperty.create("piece", 0, PIECES.size() - 1);

    record Piece(OvalWindowBlock.Span span, int column, int row) {
    }

    public SmallOvalWindowBlock(Properties properties) {
        super(properties, PIECES.getFirst().span().size());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(DIM, 0).setValue(PIECE, 0));
    }

    private static List<Piece> pieces() {
        List<Piece> pieces = new ArrayList<>();
        Arrays.stream(OvalWindowBlock.Span.values()).skip(1).forEach(span -> addPieces(pieces, span));
        return List.copyOf(pieces);
    }

    private static void addPieces(List<Piece> pieces, OvalWindowBlock.Span span) {
        for (int column = 0; column < span.size().columns(); column++) {
            for (int row = 0; row < span.size().rows(); row++) {
                pieces.add(new Piece(span, column, row));
            }
        }
    }

    private static Map<Piece, Integer> numbers() {
        Map<Piece, Integer> numbers = new HashMap<>();
        for (int i = 0; i < PIECES.size(); i++) {
            numbers.put(PIECES.get(i), i);
        }
        return Map.copyOf(numbers);
    }

    static Piece piece(BlockState state) {
        return PIECES.get(state.getValue(PIECE));
    }

    static BlockState pieceAt(BlockState state, int column, int row) {
        return state.setValue(PIECE, NUMBERS.get(new Piece(piece(state).span(), column, row)));
    }

    static Stream<BlockState> atEachSpan(BlockState looking) {
        return Arrays.stream(OvalWindowBlock.Span.values()).skip(1).map(span -> looking.setValue(PIECE, NUMBERS.get(new Piece(span, 0, 0))));
    }

    Stream<BlockState> spans(Direction facing) {
        return atEachSpan(defaultBlockState().setValue(FACING, facing));
    }

    @Override
    protected MapCodec<? extends TransparentBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DIM, PIECE);
    }

    @Override
    public Size size(BlockState piece) {
        return piece(piece).span().size();
    }

    @Override
    public int column(BlockState piece) {
        return piece(piece).column();
    }

    @Override
    public int row(BlockState piece) {
        return piece(piece).row();
    }

    @Override
    public BlockState at(BlockState piece, int column, int row) {
        return pieceAt(piece, column, row);
    }

    @Nullable
    @Override
    protected IntegerProperty columnProperty() {
        return null;
    }

    @Nullable
    @Override
    protected IntegerProperty rowProperty() {
        return null;
    }

    @Override
    protected FlatWindowBlock lyingFlat() {
        return SkylinersRegistry.FLAT_SMALL_OVAL_WINDOW.get();
    }

    @Override
    protected BlockState handSet(BlockState piece) {
        return piece;
    }

    @Override
    public boolean setByHand(BlockState piece) {
        return true;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(SkylinersRegistry.OVAL_WINDOW_ITEM.get());
    }
}
