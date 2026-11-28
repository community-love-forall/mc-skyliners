package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import java.util.function.UnaryOperator;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public class CabinLightsBlock extends CabinControlBlock {
    private static final MapCodec<CabinLightsBlock> CODEC = simpleCodec(CabinLightsBlock::new);

    public CabinLightsBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(Brightness.PROPERTY, Brightness.BRIGHT)
            .setValue(Brightness.ALARM, false).setValue(MountedModule.MOUNT, Mount.FLOOR));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, Brightness.PROPERTY, Brightness.ALARM, MountedModule.MOUNT);
    }

    @Override
    protected BlockState next(BlockState control) {
        return control.setValue(Brightness.PROPERTY, control.getValue(Brightness.PROPERTY).next());
    }

    @Override
    protected Component describe(BlockState control) {
        return Component.translatable("message.skyliners.cabin_lights." + control.getValue(Brightness.PROPERTY).getSerializedName());
    }

    @Override
    public boolean works(BlockState target) {
        return target.hasProperty(Brightness.PROPERTY);
    }

    public static void alarm(ServerLevel level, BlockEntity autopilot, boolean on) {
        setDimmer(level, autopilot, state -> state.setValue(Brightness.ALARM, on));
    }

    public static void set(ServerLevel level, BlockEntity autopilot, Brightness brightness) {
        setDimmer(level, autopilot, state -> state.setValue(Brightness.PROPERTY, brightness));
    }

    private static void setDimmer(ServerLevel level, BlockEntity autopilot, UnaryOperator<BlockState> change) {
        for (CabinControlBlockEntity control : CabinControlBlockEntity.all(level)) {
            BlockState state = control.getBlockState();
            if (!(state.getBlock() instanceof CabinLightsBlock) || !control.getBlockPos().closerThan(autopilot.getBlockPos(), AutopilotBlockEntity.FLIGHT_DECK)) {
                continue;
            }
            BlockState changed = change.apply(state);
            if (changed != state) {
                level.setBlock(control.getBlockPos(), changed, Block.UPDATE_ALL);
                control.sweep();
            }
        }
    }

    @Override
    public BlockState applyTo(BlockState control, BlockState target) {
        if (!works(target)) {
            return target;
        }
        return target.setValue(Brightness.PROPERTY, control.getValue(Brightness.PROPERTY)).trySetValue(Brightness.ALARM, control.getValue(Brightness.ALARM));
    }
}
