package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.RocketControls;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RocketBoostButtonBlock extends RocketControlBlock {
    private static final MapCodec<RocketBoostButtonBlock> CODEC = simpleCodec(RocketBoostButtonBlock::new);
    public static final EnumProperty<Look> LOOK = EnumProperty.create("look", Look.class);
    private static final VoxelShape SHAPE = ConsoleModule.behindPlate(4.5, 5.5);
    private static final int SEGMENTS = 4;
    private static final float READY_VOLUME = 0.7F;
    private static final int BOOSTING_LIGHT = 9;
    private static final int LAMP_LIGHT = 4;

    public enum Look implements StringRepresentable {
        DARK, READY, BOOSTING, COOLING_0, COOLING_1, COOLING_2, COOLING_3, REFUSED;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        static Look cooling(double rested) {
            return values()[COOLING_0.ordinal() + Mth.clamp((int) (rested * SEGMENTS), 0, SEGMENTS - 1)];
        }

        boolean resting() {
            return ordinal() >= COOLING_0.ordinal() && ordinal() <= COOLING_3.ordinal();
        }
    }

    public RocketBoostButtonBlock(Properties properties) {
        super(properties, SHAPE);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(LOOK, Look.DARK));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LOOK);
    }

    @Override
    RocketControls.Control control() {
        return RocketControls.Control.BOOST;
    }

    @Override
    BlockState shown(BlockState state, RocketControls.Panel panel, boolean blinking) {
        Look look = blinking ? Look.REFUSED : switch (panel.boost()) {
            case DARK -> Look.DARK;
            case READY -> Look.READY;
            case BOOSTING -> Look.BOOSTING;
            case COOLING -> Look.cooling(panel.rested());
        };
        return state.setValue(LOOK, look);
    }

    @Override
    void changed(ServerLevel level, BlockPos pos, BlockState was, BlockState now) {
        if (was.getValue(LOOK).resting() && now.getValue(LOOK) == Look.READY) {
            level.playSound(null, pos, SkylinersRegistry.ROCKET_BOOST_READY.get(), SoundSource.BLOCKS, READY_VOLUME, 1.0F);
        }
    }

    public static int light(BlockState state) {
        return switch (state.getValue(LOOK)) {
            case DARK -> 0;
            case BOOSTING -> BOOSTING_LIGHT;
            default -> LAMP_LIGHT;
        };
    }
}
