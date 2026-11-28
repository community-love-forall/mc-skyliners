package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.EngineCoreBlock;
import dev.skyliners.block.EngineCoreBlockEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class EngineSounds {
    private static final Map<EngineCoreBlockEntity, EngineSound> PLAYING = new WeakHashMap<>();
    private static final float AUDIBLE = 0.02F;
    private static final float IDLE_VOLUME = 0.3F;
    private static final float ABOARD_VOLUME = 0.35F;
    private static final double CONTRAIL_HEIGHT = 120;
    private static final float CONTRAIL_SPOOL = 0.05F;
    private static final double CONTRAIL_SPACING = 1.4;
    private static final int CONTRAIL_PUFFS = 4;
    private static final double EXHAUST_BEHIND = 2.5;
    private static final Map<EngineCoreBlockEntity, Vec3> LAST_EXHAUST = new WeakHashMap<>();

    private EngineSounds() {
    }

    public static void tick(EngineCoreBlockEntity engine) {
        Minecraft minecraft = Minecraft.getInstance();
        if (engine.spool() > AUDIBLE) {
            EngineSound sound = PLAYING.get(engine);
            if (sound == null || sound.isStopped()) {
                sound = new EngineSound(engine);
                PLAYING.values().removeIf(EngineSound::isStopped);
                PLAYING.put(engine, sound);
                minecraft.getSoundManager().play(sound);
            }
        }
        contrail(engine);
    }

    private static void contrail(EngineCoreBlockEntity engine) {
        if (engine.getLevel() == null) {
            return;
        }
        Direction nose = engine.getBlockState().getValue(EngineCoreBlock.FACING);
        Vec3 exhaust = SableClient.toWorld(engine.getLevel(), Vec3.atCenterOf(engine.getBlockPos())
            .add(Vec3.atLowerCornerOf(nose.getOpposite().getNormal()).scale(EXHAUST_BEHIND)));
        Vec3 last = LAST_EXHAUST.put(engine, exhaust);
        if (last == null || engine.spool() < CONTRAIL_SPOOL || exhaust.y < CONTRAIL_HEIGHT) {
            return;
        }
        int puffs = Mth.clamp(Mth.ceil(exhaust.distanceTo(last) / CONTRAIL_SPACING), 1, CONTRAIL_PUFFS);
        double standsFor = CONTRAIL_PUFFS / (double) puffs;
        for (int i = 0; i < puffs; i++) {
            Vec3 at = last.lerp(exhaust, (i + 1) / (double) puffs);
            engine.getLevel().addParticle(SkylinersRegistry.CONTRAIL.get(), at.x, at.y, at.z, standsFor, 0, 0);
        }
    }

    private static final class EngineSound extends AbstractTickableSoundInstance {
        private final EngineCoreBlockEntity engine;

        EngineSound(EngineCoreBlockEntity engine) {
            super(SkylinersRegistry.ENGINE_SOUND.get(), SoundSource.BLOCKS, RandomSource.create());
            this.engine = engine;
            this.looping = true;
            this.delay = 0;
            Vec3 centre = Vec3.atCenterOf(engine.getBlockPos());
            this.x = centre.x;
            this.y = centre.y;
            this.z = centre.z;
            update();
        }

        @Override
        public void tick() {
            if (engine.isRemoved() || engine.spool() <= AUDIBLE) {
                stop();
                return;
            }
            update();
        }

        private void update() {
            float spool = engine.spool();
            boolean aboard = SableClient.isAboard(Minecraft.getInstance().player, engine);
            volume = Mth.lerp(spool, IDLE_VOLUME, 1F) * (aboard ? ABOARD_VOLUME : 1F);
            pitch = 0.55F + 0.85F * spool;
        }
    }
}
