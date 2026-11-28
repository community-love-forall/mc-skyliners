package dev.skyliners.block;

import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class LinedShellBlock extends ShellBlock {
    public static final EnumProperty<Side> LINED = EnumProperty.create("lined", Side.class);

    public enum Side implements StringRepresentable {
        BACK,
        CUT,
        CUT_ALONG;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public LinedShellBlock(Properties properties, Supplier<? extends ItemLike> part) {
        super(properties, part);
        registerDefaultState(defaultBlockState().setValue(LINED, Side.BACK));
    }

    public BlockState lined(int shape, Side side) {
        return cut(defaultBlockState(), shape).setValue(LINED, side);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LINED);
    }
}
