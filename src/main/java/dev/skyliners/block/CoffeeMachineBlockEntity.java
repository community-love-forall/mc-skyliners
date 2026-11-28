package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CoffeeMachineBlock.Brew;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class CoffeeMachineBlockEntity extends BlockEntity {
    private static final double WAND_X = 13;
    private static final double WAND_Y = 3;
    private static final double WAND_Z = 2.5;
    private static final double CUP_X = 8;
    private static final double CUP_Z = 5;
    private static final double ESPRESSO_TOP = 3.5;
    private static final double CAPPUCCINO_TOP = 4.5;
    private static final double MOCHA_TOP = 5.5;
    private static final double BABYCINO_TOP = 4;
    private static final float POURING_WISP = 0.3F;
    private static final float DONE_WISP = 0.08F;
    private static final int WAND_PUFFS = 2;
    private static final double RISE = 0.03;
    private static final double SPREAD = 0.02;

    private int ticks;

    public CoffeeMachineBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.COFFEE_MACHINE_ENTITY.get(), pos, state);
    }

    public boolean canBeUsedBy(Player player) {
        return !player.isSpectator() && Container.stillValidBlockEntity(this, player);
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, CoffeeMachineBlockEntity machine) {
        Brew brew = state.getValue(CoffeeMachineBlock.BREW);
        if (!brew.busy()) {
            machine.ticks = 0;
            return;
        }
        machine.setChanged();
        if (++machine.ticks >= brew.ticks()) {
            machine.ticks = 0;
            CoffeeMachineBlock.advance((ServerLevel) level, pos, state);
        }
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, CoffeeMachineBlockEntity machine) {
        RandomSource random = level.getRandom();
        Direction facing = state.getValue(CoffeeMachineBlock.FACING);
        double top = switch (state.getValue(CoffeeMachineBlock.DRINK)) {
            case ESPRESSO -> ESPRESSO_TOP;
            case CAPPUCCINO -> CAPPUCCINO_TOP;
            case MOCHA -> MOCHA_TOP;
            case BABYCINO -> BABYCINO_TOP;
        };
        switch (state.getValue(CoffeeMachineBlock.BREW)) {
            case POURING -> wisp(level, CoffeeMachineBlock.at(pos, facing, CUP_X, top, CUP_Z), random, POURING_WISP);
            case DONE -> wisp(level, CoffeeMachineBlock.at(pos, facing, CUP_X, top, CUP_Z), random, DONE_WISP);
            case STEAMING -> {
                Vec3 wand = CoffeeMachineBlock.at(pos, facing, WAND_X, WAND_Y, WAND_Z);
                for (int i = 0; i < WAND_PUFFS; i++) {
                    level.addParticle(ParticleTypes.WHITE_SMOKE, wand.x, wand.y, wand.z,
                        random.triangle(0, SPREAD), RISE, random.triangle(0, SPREAD));
                }
                wisp(level, CoffeeMachineBlock.at(pos, facing, CUP_X, top, CUP_Z), random, POURING_WISP);
            }
            case READY, GRINDING -> {
            }
        }
    }

    private static void wisp(Level level, Vec3 at, RandomSource random, float chance) {
        if (random.nextFloat() < chance) {
            level.addParticle(ParticleTypes.WHITE_SMOKE, at.x + random.triangle(0, 0.03), at.y, at.z + random.triangle(0, 0.03), 0, RISE, 0);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("ticks", ticks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ticks = tag.getInt("ticks");
    }
}
