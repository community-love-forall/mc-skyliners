package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class JumpLightBlock extends Block {
    private static final MapCodec<JumpLightBlock> CODEC = simpleCodec(JumpLightBlock::new);
    public static final EnumProperty<Signal> SIGNAL = EnumProperty.create("signal", Signal.class);
    public static final EnumProperty<Signal> SWITCHED = EnumProperty.create("switched", Signal.class);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty PLATED = BooleanProperty.create("plated");

    public enum Signal implements StringRepresentable {
        OFF(0, 0), RED(7, 9), GREEN(15, 13);

        private final int power;
        private final int light;

        Signal(int power, int light) {
            this.power = power;
            this.light = light;
        }

        public int power() {
            return power;
        }

        public int light() {
            return light;
        }

        static Signal of(int power) {
            return power <= 0 ? OFF : power <= 7 ? RED : GREEN;
        }

        public Signal next() {
            return values()[(ordinal() + 1) % values().length];
        }

        Signal brighter(Signal other) {
            return other.power > power ? other : this;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public JumpLightBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SIGNAL, Signal.OFF).setValue(SWITCHED, Signal.OFF).setValue(FACING, Direction.NORTH)
            .setValue(PLATED, false));
    }

    public static BlockState facingInto(BlockState light, Direction cabin) {
        return light.setValue(PLATED, true).setValue(FACING, cabin);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIGNAL, SWITCHED, FACING, PLATED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(SIGNAL, Signal.of(context.getLevel().getBestNeighborSignal(context.getClickedPos())));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos from, boolean moving) {
        if (level instanceof ServerLevel serverLevel) {
            Signal switched = state.getValue(SWITCHED);
            show(serverLevel, pos, state, switched != Signal.OFF && wired(level, pos) ? Signal.OFF : switched);
        }
    }

    static void show(ServerLevel level, BlockPos pos, BlockState state, Signal switched) {
        Signal signal = Signal.of(level.getBestNeighborSignal(pos)).brighter(switched);
        BlockState shown = state.setValue(SIGNAL, signal).setValue(SWITCHED, switched);
        if (shown == state) {
            return;
        }
        level.setBlock(pos, shown, Block.UPDATE_CLIENTS);
        if (signal == Signal.GREEN && state.getValue(SIGNAL) != Signal.GREEN) {
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 2.0F, 1.2F);
        }
    }

    static boolean wired(BlockGetter level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (Relays.isRelay(level.getBlockState(pos.relative(side)))) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected int getLightBlock(BlockState state, BlockGetter level, BlockPos pos) {
        return level.getMaxLightLevel();
    }
}
