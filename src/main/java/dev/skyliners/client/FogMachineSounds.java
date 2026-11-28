package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.FogMachineBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class FogMachineSounds {
    private FogMachineSounds() {
    }

    public static void hiss(FogMachineBlockEntity machine) {
        Minecraft.getInstance().getSoundManager().play(new Hiss(machine));
    }

    private static final class Hiss extends AbstractTickableSoundInstance {
        private final FogMachineBlockEntity machine;

        Hiss(FogMachineBlockEntity machine) {
            super(SkylinersRegistry.FOG_HISS.get(), SoundSource.BLOCKS, RandomSource.create());
            this.machine = machine;
            Vec3 centre = Vec3.atCenterOf(machine.getBlockPos());
            this.x = centre.x;
            this.y = centre.y;
            this.z = centre.z;
        }

        @Override
        public void tick() {
            if (machine.isRemoved()) {
                stop();
            }
        }
    }
}
