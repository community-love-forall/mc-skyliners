package dev.skyliners.block;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ShellBlock extends Block {
    public static final Cuts CUTS = Cuts.of(ShellGeometry.COUNT);
    private final Supplier<? extends ItemLike> part;

    public record Cuts(int count, int split, IntegerProperty high, IntegerProperty low) {
        public static Cuts of(int count) {
            int split = (int) Math.ceil(Math.sqrt(count));
            return new Cuts(count, split, IntegerProperty.create("shape_high", 0, (count - 1) / split),
                IntegerProperty.create("shape_low", 0, split - 1));
        }
    }

    public ShellBlock(Properties properties, Supplier<? extends ItemLike> part) {
        super(properties.forceSolidOn());
        this.part = part;
        registerDefaultState(cut(stateDefinition.any(), ShellGeometry.WHOLE));
    }

    protected Cuts cuts() {
        return CUTS;
    }

    protected int shapeOf(BlockState state) {
        Cuts cuts = cuts();
        int shape = state.getValue(cuts.high()) * cuts.split() + state.getValue(cuts.low());
        return shape < cuts.count() ? shape : ShellGeometry.WHOLE;
    }

    protected BlockState cut(BlockState state, int shape) {
        Cuts cuts = cuts();
        return state.setValue(cuts.high(), shape / cuts.split()).setValue(cuts.low(), shape % cuts.split());
    }

    protected boolean canTake(int shape) {
        return shape >= 0 && shape < cuts().count();
    }

    public static int shape(BlockState state) {
        return state.getBlock() instanceof ShellBlock shell ? shell.shapeOf(state) : ShellGeometry.WHOLE;
    }

    public static boolean takes(BlockState state, int shape) {
        return state.getBlock() instanceof ShellBlock shell && shell.canTake(shape);
    }

    public static BlockState withShape(BlockState state, int shape) {
        return ((ShellBlock) state.getBlock()).cut(state, shape);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(cuts().high(), cuts().low());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return ShellGeometry.shape(shape(state));
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.canOcclude() ? ShellGeometry.occlusion(shape(state)) : ShellGeometry.shape(shape(state));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return withShape(state, ShellGeometry.rotate(shape(state), rotation));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return withShape(state, ShellGeometry.mirror(shape(state), mirror));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(part.get());
    }
}
