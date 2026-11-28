package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.turret.LaserCannonBlockEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

public final class CannonServo extends AbstractTickableSoundInstance {
    private static final float HEARD_FROM = 1.5F;
    private static final float FULL_AT = 12;
    private static final float LOUDEST = 0.7F;
    private static final float QUIETEST = 0.3F;
    private static final float FADE = 0.15F;
    private static final Map<LaserCannonBlockEntity, CannonServo> WHIRRING = new WeakHashMap<>();

    private static final float LOCKS_AFTER = 25;
    private static final float HISS_VOLUME = 0.6F;
    private static final float LOCK_VOLUME = 0.7F;
    private static final Map<LaserCannonBlockEntity, Float> SWUNG = new WeakHashMap<>();

    private final LaserCannonBlockEntity cannon;
    private float wanted;

    private CannonServo(LaserCannonBlockEntity cannon, float loudness) {
        super(SkylinersRegistry.BALL_TURRET_SERVO.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.cannon = cannon;
        looping = true;
        delay = 0;
        volume = loudness;
        wanted = loudness;
        place();
    }

    public static void listen(LaserCannonBlockEntity cannon) {
        float swing = cannon.swing();
        hydraulics(cannon, swing);
        float loudness = swing < HEARD_FROM ? 0 : LOUDEST * Mth.clamp(swing / FULL_AT, QUIETEST, 1);
        CannonServo whirring = WHIRRING.get(cannon);
        if ((whirring == null || whirring.isStopped()) && loudness > 0) {
            whirring = new CannonServo(cannon, loudness);
            WHIRRING.values().removeIf(CannonServo::isStopped);
            WHIRRING.put(cannon, whirring);
            Minecraft.getInstance().getSoundManager().play(whirring);
        } else if (whirring != null) {
            whirring.wanted = loudness;
        }
    }

    @Override
    public void tick() {
        if (cannon.isRemoved() || cannon.getLevel() != Minecraft.getInstance().level) {
            stop();
            return;
        }
        volume += Mth.clamp(wanted - volume, -FADE, FADE);
        place();
        if (volume <= 0 && wanted <= 0) {
            stop();
        }
    }

    private static void hydraulics(LaserCannonBlockEntity cannon, float swing) {
        Float swung = SWUNG.get(cannon);
        boolean moving = swing >= HEARD_FROM;
        if (moving && swung == null) {
            SWUNG.put(cannon, swing);
            play(cannon, SkylinersRegistry.BALL_TURRET_HISS.get(), HISS_VOLUME);
        } else if (moving) {
            SWUNG.put(cannon, swung + swing);
        } else if (swung != null) {
            SWUNG.remove(cannon);
            if (swung >= LOCKS_AFTER) {
                play(cannon, SkylinersRegistry.BALL_TURRET_LOCK.get(), LOCK_VOLUME);
            }
        }
    }

    private static void play(LaserCannonBlockEntity cannon, SoundEvent sound, float volume) {
        Vec3 at = SableClient.toWorld(cannon.getLevel(), Vec3.atCenterOf(cannon.getBlockPos()));
        float pitch = 0.95F + RandomSource.create().nextFloat() * 0.1F;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.BLOCKS, volume, pitch,
            SoundInstance.createUnseededRandom(), at.x, at.y, at.z));
    }

    private void place() {
        Vec3 at = SableClient.toWorld(cannon.getLevel(), Vec3.atCenterOf(cannon.getBlockPos()));
        x = at.x;
        y = at.y;
        z = at.z;
    }
}
