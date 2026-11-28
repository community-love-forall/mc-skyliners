package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class FogMachineBlockEntity extends BlockEntity {
    public static Consumer<FogMachineBlockEntity> clientHiss = machine -> { };
    private static final double NOZZLE_X = 8;
    private static final double NOZZLE_Y = 3.5;
    private static final double NOZZLE_Z = 1;
    private static final int JETS = 2;
    private static final double JET_SPEED = 0.25;
    private static final double SPREAD = 0.04;
    private static final double ROLL_SLOWEST = 0.08;
    private static final double ROLL_FASTEST = 0.4;
    private static final double FAN = 2.6;
    private static final double ROLL_LIFT = 0.6;
    private static final double RISE = 0.008;

    private boolean seenIdle;

    public FogMachineBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.FOG_MACHINE_ENTITY.get(), pos, state);
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, FogMachineBlockEntity machine) {
        if (state.getValue(FogMachineBlock.FOG) != FogMachineBlock.Fog.FOGGING) {
            machine.seenIdle = true;
            return;
        }
        if (machine.seenIdle) {
            machine.seenIdle = false;
            clientHiss.accept(machine);
        }
        RandomSource random = level.getRandom();
        Direction facing = state.getValue(FogMachineBlock.FACING);
        Vec3 nozzle = Vec3.atLowerCornerOf(pos).add(TurnedShapes.point(facing, NOZZLE_X, NOZZLE_Z)).add(0, NOZZLE_Y / 16, 0);
        for (int jet = 0; jet < JETS; jet++) {
            level.addParticle(ParticleTypes.CLOUD, nozzle.x, nozzle.y, nozzle.z, facing.getStepX() * JET_SPEED + random.triangle(0, SPREAD),
                random.triangle(0, SPREAD), facing.getStepZ() * JET_SPEED + random.triangle(0, SPREAD));
        }
        double round = random.triangle(0, FAN);
        double speed = ROLL_SLOWEST + random.nextDouble() * (ROLL_FASTEST - ROLL_SLOWEST);
        double ahead = Math.cos(round) * speed;
        double aside = Math.sin(round) * speed;
        level.addParticle(SkylinersRegistry.FOG_PUFF.get(), nozzle.x, nozzle.y + ROLL_LIFT, nozzle.z, facing.getStepX() * ahead - facing.getStepZ() * aside, RISE,
            facing.getStepZ() * ahead + facing.getStepX() * aside);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, FogMachineBlockEntity machine) {
        if (state.getValue(FogMachineBlock.FOG) != FogMachineBlock.Fog.READY) {
            LostTicks.resume(level, pos, state);
        }
    }
}
