package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.TechnoDeckBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

public final class TechnoRoom {
    static final int TRACK_TICKS = 1200;
    static final int DROP_TICK = 600;
    static final float BEAT_TICKS = 20 * 60 / 128F;
    private static final int SHAKE_TICKS = 40;
    private static final float SHAKE_DEGREES = 3;
    private static final float FADE = 0.1F;

    private static final RandomSource RANDOM = RandomSource.create();
    @Nullable
    private static Music music;

    private TechnoRoom() {
    }

    private static final class Music extends AbstractTickableSoundInstance {
        private final TechnoDeckBlockEntity deck;
        private int ticks;
        private boolean leaving;

        Music(TechnoDeckBlockEntity deck) {
            super(SkylinersRegistry.TECHNO_TRACK.get(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            this.deck = deck;
            looping = true;
            delay = 0;
            attenuation = Attenuation.LINEAR;
            volume = 1;
            follow();
        }

        @Override
        public void tick() {
            if (deck.isRemoved()) {
                stop();
                return;
            }
            ticks++;
            follow();
            volume = Math.min(1, volume + (leaving ? -FADE : FADE));
            if (volume <= 0) {
                stop();
            }
        }

        private void follow() {
            Vec3 middle = SableClient.toWorld(deck.getLevel(), middle(deck));
            x = middle.x;
            y = middle.y;
            z = middle.z;
        }
    }

    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        LocalPlayer player = Minecraft.getInstance().player;
        TechnoDeckBlockEntity inside = level == null || player == null ? null : roomAround(level, player.position().add(0, player.getBbHeight() / 2, 0));
        if (music != null && (music.isStopped() || !Minecraft.getInstance().getSoundManager().isActive(music) && music.leaving)) {
            music = null;
        }
        if (music != null) {
            music.leaving = inside != music.deck;
            return;
        }
        if (inside != null) {
            music = new Music(inside);
            Minecraft.getInstance().getSoundManager().play(music);
        }
    }

    @Nullable
    private static TechnoDeckBlockEntity roomAround(ClientLevel level, Vec3 point) {
        for (TechnoDeckBlockEntity deck : TechnoDeckBlockEntity.loaded(level)) {
            if (contains(deck, point)) {
                return deck;
            }
        }
        return null;
    }

    private static boolean contains(TechnoDeckBlockEntity deck, Vec3 point) {
        BlockPos from = deck.roomFrom();
        BlockPos to = deck.roomTo();
        if (from == null || to == null || deck.getLevel() == null) {
            return false;
        }
        Vec3 middle = middle(deck);
        Vec3 centre = SableClient.toWorld(deck.getLevel(), middle);
        Vec3 off = point.subtract(centre);
        Vec3 across = SableClient.toWorld(deck.getLevel(), middle.add(1, 0, 0)).subtract(centre);
        Vec3 up = SableClient.toWorld(deck.getLevel(), middle.add(0, 1, 0)).subtract(centre);
        Vec3 along = SableClient.toWorld(deck.getLevel(), middle.add(0, 0, 1)).subtract(centre);
        return Math.abs(off.dot(across)) <= (to.getX() - from.getX() + 1) / 2.0 && Math.abs(off.dot(up)) <= (to.getY() - from.getY() + 1) / 2.0
            && Math.abs(off.dot(along)) <= (to.getZ() - from.getZ() + 1) / 2.0;
    }

    private static Vec3 middle(TechnoDeckBlockEntity deck) {
        BlockPos from = deck.roomFrom();
        BlockPos to = deck.roomTo();
        Vec3 base = Vec3.atLowerCornerOf(deck.getBlockPos());
        return from == null || to == null ? base.add(0.5, 0.5, 0.5)
            : base.add((from.getX() + to.getX() + 1) / 2.0, (from.getY() + to.getY() + 1) / 2.0, (from.getZ() + to.getZ() + 1) / 2.0);
    }

    static float playing(TechnoDeckBlockEntity deck, float partialTick) {
        if (music == null || music.deck != deck || music.leaving) {
            return -1;
        }
        return (music.ticks + partialTick) % TRACK_TICKS;
    }

    public static void shake(ViewportEvent.ComputeCameraAngles event) {
        if (music == null || music.leaving) {
            return;
        }
        float since = (music.ticks + (float) event.getPartialTick()) % TRACK_TICKS - DROP_TICK;
        if (since < 0 || since >= SHAKE_TICKS) {
            return;
        }
        float hard = SHAKE_DEGREES * (1 - since / SHAKE_TICKS) * (1 - since / SHAKE_TICKS);
        event.setPitch(event.getPitch() + (RANDOM.nextFloat() * 2 - 1) * hard);
        event.setYaw(event.getYaw() + (RANDOM.nextFloat() * 2 - 1) * hard);
        event.setRoll(event.getRoll() + (RANDOM.nextFloat() * 2 - 1) * hard);
    }
}
