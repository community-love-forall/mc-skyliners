package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class FlatSmallOvalWindowBlock extends FlatWindowBlock {
    private static final MapCodec<FlatSmallOvalWindowBlock> CODEC = simpleCodec(FlatSmallOvalWindowBlock::new);

    public FlatSmallOvalWindowBlock(Properties properties) {
        super(properties, SmallOvalWindowBlock.PIECES.getFirst().span().size());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.UP).setValue(ALONG, Direction.NORTH).setValue(DIM, 0)
            .setValue(SmallOvalWindowBlock.PIECE, 0));
    }

    Stream<BlockState> spans(Direction facing, Direction along) {
        return SmallOvalWindowBlock.atEachSpan(defaultBlockState().setValue(FACING, facing).setValue(ALONG, along));
    }

    @Override
    protected MapCodec<? extends TransparentBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ALONG, DIM, SmallOvalWindowBlock.PIECE);
    }

    @Override
    public Size size(BlockState piece) {
        return SmallOvalWindowBlock.piece(piece).span().size();
    }

    @Override
    public int column(BlockState piece) {
        return SmallOvalWindowBlock.piece(piece).column();
    }

    @Override
    public int row(BlockState piece) {
        return SmallOvalWindowBlock.piece(piece).row();
    }

    @Override
    public BlockState at(BlockState piece, int column, int row) {
        return SmallOvalWindowBlock.pieceAt(piece, column, row);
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
    protected StandingWindowBlock standing() {
        return SkylinersRegistry.OVAL_WINDOW.get();
    }
}
