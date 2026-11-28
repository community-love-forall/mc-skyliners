package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ParcelScannerBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<ParcelScannerBlock> CODEC = simpleCodec(ParcelScannerBlock::new);
    public static final EnumProperty<Scan> SCAN = EnumProperty.create("scan", Scan.class);
    private static final int SCAN_TICKS = 30;
    private static final int VERDICT_TICKS = 60;
    private static final float BUSY_VOLUME = 0.4F;
    private static final int READY_GLOW = 3;
    private static final int BUSY_GLOW = 7;
    private static final Map<Direction, VoxelShape> SHAPES = TurnedShapes.of(Shapes.or(Block.box(0, 0, 0, 16, 16, 16),
        Block.box(-1.5, 13, 7, 0, 30, 9), Block.box(16, 13, 7, 17.5, 30, 9), Block.box(-1.5, 28, 6.5, 17.5, 30, 9.5)));

    public enum Scan implements StringRepresentable {
        READY,
        SCANNING,
        PACKED,
        EMPTY;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public ParcelScannerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SCAN, Scan.READY));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SCAN);
    }

    public static int glow(BlockState state) {
        return state.getValue(SCAN) == Scan.READY ? READY_GLOW : BUSY_GLOW;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || player.isSpectator()) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (state.getValue(SCAN) == Scan.READY) {
            scan(server, pos, state);
            return InteractionResult.SUCCESS;
        }
        server.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, BUSY_VOLUME, 1.0F);
        if (!server.getBlockTicks().hasScheduledTick(pos, this)) {
            server.scheduleTick(pos, this, 1);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbour, BlockPos from, boolean moving) {
        super.neighborChanged(state, level, pos, neighbour, from, moving);
        boolean crateOn = from.equals(pos.above()) && level.getBlockState(from).getBlock() instanceof CargoCrateBlock;
        if (level instanceof ServerLevel server && crateOn && state.getValue(SCAN) == Scan.READY) {
            scan(server, pos, state);
        }
    }

    private void scan(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(SCAN, Scan.SCANNING), Block.UPDATE_ALL);
        level.playSound(null, pos, SkylinersRegistry.SCANNER_SWEEP.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        level.scheduleTick(pos, this, SCAN_TICKS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(SCAN) != Scan.SCANNING) {
            level.setBlock(pos, state.setValue(SCAN, Scan.READY), Block.UPDATE_ALL);
            return;
        }
        boolean packed = level.getBlockEntity(pos.above()) instanceof CargoCrateBlockEntity crate && !crate.isEmpty();
        level.setBlock(pos, state.setValue(SCAN, packed ? Scan.PACKED : Scan.EMPTY), Block.UPDATE_ALL);
        level.playSound(null, pos, (packed ? SkylinersRegistry.SCANNER_PASS : SkylinersRegistry.SCANNER_FAIL).get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        level.scheduleTick(pos, this, VERDICT_TICKS);
    }
}
