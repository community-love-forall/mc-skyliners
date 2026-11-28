package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class Thrusters {
    public static final double CREATIVE_PUSH = 10_000;

    private Thrusters() {
    }

    static Fitting fullThrust(EngineFlames flames) {
        return thrust(flames, 1);
    }

    static Fitting thrust(EngineFlames flames, double share) {
        int setting = Math.max(1, (int) Math.round(SkylinersConfig.THRUST_SETTING.get() * share));
        return (blockEntity, rotation) -> set(blockEntity, setting, flames);
    }

    public static void leavePlumeOut(Level level, BlockPos relay) {
        plume(level, relay, EngineFlames.NONE, Direction.Plane.HORIZONTAL);
    }

    public static void plume(Level level, BlockPos relay, EngineFlames flames, Iterable<Direction> ways) {
        for (Direction pushes : ways) {
            BlockPos at = relay.relative(pushes.getOpposite());
            BlockState state = level.getBlockState(at);
            if (state.hasProperty(BlockStateProperties.FACING) && state.getValue(BlockStateProperties.FACING) == pushes) {
                setPlume(level, at, state, flames);
            }
        }
    }

    private static void setPlume(Level level, BlockPos at, BlockState state, EngineFlames flames) {
        BlockEntity thruster = level.getBlockEntity(at);
        if (thruster == null) {
            return;
        }
        HolderLookup.Provider registries = level.registryAccess();
        CompoundTag data = thruster.saveWithoutMetadata(registries);
        int plume = flames.thrusterPlume();
        if (data.getInt("plumeType") != plume) {
            data.putInt("plumeType", plume);
            thruster.loadWithComponents(data, registries);
            thruster.setChanged();
            level.sendBlockUpdated(at, state, state, Block.UPDATE_CLIENTS);
        }
    }

    private static void set(BlockEntity blockEntity, int setting, EngineFlames flames) {
        if (blockEntity.getLevel() == null) {
            return;
        }
        HolderLookup.Provider registries = blockEntity.getLevel().registryAccess();
        CompoundTag data = blockEntity.saveWithoutMetadata(registries);
        data.putInt("ScrollValue", setting);
        data.putInt("plumeType", flames.thrusterPlume());
        blockEntity.loadWithComponents(data, registries);
    }
}
