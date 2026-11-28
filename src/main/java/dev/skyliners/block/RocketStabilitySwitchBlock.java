package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.autopilot.RocketControls;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class RocketStabilitySwitchBlock extends RocketControlBlock {
    private static final MapCodec<RocketStabilitySwitchBlock> CODEC = simpleCodec(RocketStabilitySwitchBlock::new);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public static final EnumProperty<Lamp> LAMP = EnumProperty.create("lamp", Lamp.class);
    private static final float CLICK_VOLUME = 0.8F;
    private static final float COVER_PITCH = 1.5F;
    private static final int OFF_LIGHT = 6;

    public enum Lamp implements StringRepresentable {
        HOLDING, OFF, LOCKED, REFUSED;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public RocketStabilitySwitchBlock(Properties properties) {
        super(properties, ConsoleModule.behindPlate(3, 4.75));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(OPEN, false).setValue(LAMP, Lamp.HOLDING));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, LAMP);
    }

    @Override
    RocketControls.Control control() {
        return RocketControls.Control.STABILITY;
    }

    @Override
    void use(ServerLevel level, BlockPos pos, BlockState state, RocketControlBlockEntity control, ServerPlayer player) {
        if (player.isShiftKeyDown()) {
            shut(level, pos, state, control, player);
        } else if (!state.getValue(OPEN) && state.getValue(LAMP) != Lamp.LOCKED) {
            level.setBlock(pos, state.setValue(OPEN, true), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, CLICK_VOLUME, COVER_PITCH);
            player.displayClientMessage(Component.translatable("message.skyliners.rocket_controls.stability_cover"), true);
        } else {
            control.ask(level, player);
        }
    }

    private static void shut(ServerLevel level, BlockPos pos, BlockState state, RocketControlBlockEntity control, ServerPlayer player) {
        if (state.getValue(LAMP) == Lamp.OFF) {
            control.ask(level, player);
        }
        BlockState now = level.getBlockState(pos);
        if (now.getBlock() instanceof RocketStabilitySwitchBlock && now.getValue(OPEN)) {
            level.setBlock(pos, now.setValue(OPEN, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, CLICK_VOLUME, COVER_PITCH);
        }
    }

    @Override
    BlockState shown(BlockState state, RocketControls.Panel panel, boolean blinking) {
        Lamp lamp = blinking ? Lamp.REFUSED : switch (panel.stability()) {
            case HOLDING -> Lamp.HOLDING;
            case OFF -> Lamp.OFF;
            case LOCKED -> Lamp.LOCKED;
        };
        BlockState shown = state.setValue(LAMP, lamp);
        return lamp == Lamp.LOCKED ? shown.setValue(OPEN, false) : shown;
    }

    @Override
    void changed(ServerLevel level, BlockPos pos, BlockState was, BlockState now) {
        if (was.getValue(OPEN) && !now.getValue(OPEN)) {
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, CLICK_VOLUME, COVER_PITCH);
        }
    }

    public static int light(BlockState state) {
        return state.getValue(LAMP) == Lamp.OFF ? OFF_LIGHT : 0;
    }
}
