package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class LiftDoorBlockEntity extends BlockEntity {
    private long setOff = Long.MIN_VALUE;

    public LiftDoorBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LIFT_DOOR_ENTITY.get(), pos, state);
    }

    @Override
    public void setBlockState(BlockState state) {
        BlockState was = getBlockState();
        boolean settingOff = state.getValue(LiftDoorBlock.SLIDING)
            && (!was.getValue(LiftDoorBlock.SLIDING) || was.getValue(LiftDoorBlock.OPEN) != state.getValue(LiftDoorBlock.OPEN));
        super.setBlockState(state);
        if (settingOff && level != null) {
            setOff = level.getGameTime();
        }
    }

    public double openness(double time) {
        BlockState state = getBlockState();
        boolean opening = state.getValue(LiftDoorBlock.OPEN);
        if (!state.getValue(LiftDoorBlock.SLIDING) || level == null) {
            return opening ? 1 : 0;
        }
        if (setOff == Long.MIN_VALUE) {
            setOff = level.getGameTime();
        }
        double done = Mth.clamp((time - setOff) / LiftMachineBlockEntity.DOOR_TICKS, 0, 1);
        double eased = done * done * (3 - 2 * done);
        return opening ? eased : 1 - eased;
    }
}
