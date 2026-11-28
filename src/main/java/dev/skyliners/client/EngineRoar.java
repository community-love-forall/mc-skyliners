package dev.skyliners.client;

import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

public final class EngineRoar extends AbstractTickableSoundInstance {
    static final float ABOARD_SHARE = 0.7F;
    static final float FADE = 0.1F;
    static final float PITCH_RATE = 0.01F;
    static final float CUT_PITCH = 0.7F;
    static final int SHAKE_KEPT = 20;
    static final float UNHEARD = -1;

    private final AutopilotBlockEntity ship;
    private float wanted;
    private float wantedPitch;
    private float step;
    private float pitchStep;

    private EngineRoar(AutopilotBlockEntity ship, SoundEvent sound, boolean aboard, float pitch, Vec3 at) {
        super(sound, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.ship = ship;
        looping = true;
        delay = 0;
        volume = 0;
        this.pitch = pitch;
        wantedPitch = pitch;
        relative = aboard;
        attenuation = aboard ? Attenuation.NONE : Attenuation.LINEAR;
        Vec3 from = aboard ? Vec3.ZERO : at;
        x = from.x;
        y = from.y;
        z = from.z;
    }

    static <T> void forEach(Map<AutopilotBlockEntity, T> heard, Craft craft, Supplier<T> fresh, BiConsumer<AutopilotBlockEntity, T> each) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || minecraft.player == null) {
            heard.clear();
            return;
        }
        heard.keySet().removeIf(ship -> ship.isRemoved() || ship.getLevel() != level);
        for (AutopilotBlockEntity autopilot : AutopilotBlockEntity.loaded(level)) {
            if (autopilot.craft() == craft && autopilot.built()) {
                each.accept(autopilot, heard.computeIfAbsent(autopilot, ship -> fresh.get()));
            }
        }
    }

    @Nullable
    static EngineRoar keep(Minecraft minecraft, AutopilotBlockEntity ship, @Nullable EngineRoar roar, SoundEvent sound, Vec3 at, boolean aboard,
                           float volume, float pitch, float step, float pitchStep) {
        EngineRoar kept = roar != null && roar.isStopped() ? null : roar;
        if (kept == null && volume > 0) {
            kept = new EngineRoar(ship, sound, aboard, pitch, at);
            minecraft.getSoundManager().play(kept);
        }
        if (kept != null) {
            kept.toward(volume, pitch, step, pitchStep);
        }
        return kept;
    }

    static void once(Minecraft minecraft, Vec3 at, SoundEvent outside, SoundEvent aboard, float volume, boolean inside, float aboardShare) {
        if (inside) {
            minecraft.getSoundManager().play(new SimpleSoundInstance(aboard.getLocation(), SoundSource.BLOCKS, volume * aboardShare, 1.0F,
                RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
            return;
        }
        minecraft.getSoundManager().play(new SimpleSoundInstance(outside, SoundSource.BLOCKS, volume, 1.0F, RandomSource.create(), at.x, at.y, at.z));
    }

    static float lowness(ClientLevel level, Vec3 point, double low, double high) {
        double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(point.x), Mth.floor(point.z));
        return (float) Mth.clamp(1 - (point.y - ground - low) / (high - low), 0, 1);
    }

    static void shakeGround(Minecraft minecraft, Vec3 point, float low, float hardest, double felt) {
        double off = minecraft.player.position().distanceTo(point);
        float near = (float) Mth.clamp(1 - off / felt, 0, 1);
        if (near * low > 0) {
            CameraShake.turbulence(hardest * near * low, SHAKE_KEPT);
        }
    }

    @Override
    public boolean canStartSilent() {
        return true;
    }

    private void toward(float volume, float pitch, float step, float pitchStep) {
        wanted = volume;
        wantedPitch = pitch;
        this.step = step;
        this.pitchStep = pitchStep;
    }

    @Override
    public void tick() {
        if (ship.isRemoved()) {
            stop();
            return;
        }
        volume = volume < wanted ? Math.min(wanted, volume + step) : Math.max(wanted, volume - step);
        pitch = pitch < wantedPitch ? Math.min(wantedPitch, pitch + pitchStep) : Math.max(wantedPitch, pitch - pitchStep);
        if (wanted <= 0 && volume <= 0) {
            stop();
        }
    }
}
