package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.PropellerBlockEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class ZeppelinEngineSounds {
    private static final Map<PropellerBlockEntity, EngineSound> PLAYING = new WeakHashMap<>();
    private static final float AUDIBLE = 0.02F;
    private static final float IDLE_VOLUME = 0.35F;
    private static final float FULL_VOLUME = 1.0F;
    private static final float ABOARD_VOLUME = 0.4F;
    private static final float IDLE_PITCH = 0.7F;
    private static final float FULL_PITCH = 1.15F;

    private ZeppelinEngineSounds() {
    }

    public static void tick(PropellerBlockEntity propeller) {
        if (propeller.spin() <= AUDIBLE) {
            return;
        }
        EngineSound sound = PLAYING.get(propeller);
        if (sound == null || sound.isStopped()) {
            sound = new EngineSound(propeller);
            PLAYING.values().removeIf(EngineSound::isStopped);
            PLAYING.put(propeller, sound);
            Minecraft.getInstance().getSoundManager().play(sound);
        }
    }

    private static final class EngineSound extends AbstractTickableSoundInstance {
        private final PropellerBlockEntity propeller;

        EngineSound(PropellerBlockEntity propeller) {
            super(SkylinersRegistry.ZEPPELIN_ENGINE.get(), SoundSource.BLOCKS, RandomSource.create());
            this.propeller = propeller;
            this.looping = true;
            this.delay = 0;
            Vec3 hub = Vec3.atCenterOf(propeller.getBlockPos());
            this.x = hub.x;
            this.y = hub.y;
            this.z = hub.z;
            update();
        }

        @Override
        public void tick() {
            if (propeller.isRemoved() || propeller.spin() <= AUDIBLE) {
                stop();
                return;
            }
            update();
        }

        private void update() {
            float spin = propeller.spin();
            boolean aboard = SableClient.isAboard(Minecraft.getInstance().player, propeller);
            volume = Mth.lerp(spin, IDLE_VOLUME, FULL_VOLUME) * (aboard ? ABOARD_VOLUME : 1F);
            pitch = Mth.lerp(spin, IDLE_PITCH, FULL_PITCH);
        }
    }
}
