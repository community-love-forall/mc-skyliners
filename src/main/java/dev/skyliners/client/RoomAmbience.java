package dev.skyliners.client;

import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.airframe.RocketSilhouette;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.RocketFlight;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class RoomAmbience {
    private static final int LOOK_TICKS = 20;
    private static final int FADE_TICKS = 40;
    private static final double SLACK = 0.5;
    private static final double NEAR = 3;
    private static final double FAR = 9;
    private static final float STRAY = 0.08F;

    private enum Room {
        GREENHOUSE(SkylinersRegistry.GREENHOUSE_AIR, 0.3F, SkylinersRegistry.GREENHOUSE_BEE, 0.5F, 160, 480, 1.5),
        POOL(SkylinersRegistry.POOL_WATER, 0.5F, SkylinersRegistry.POOL_SLAP, 0.6F, 120, 360, -1.5);

        private final Supplier<SoundEvent> loop;
        private final float loopVolume;
        private final Supplier<SoundEvent> occasional;
        private final float occasionalVolume;
        private final int least;
        private final int most;
        private final double rise;

        Room(Supplier<SoundEvent> loop, float loopVolume, Supplier<SoundEvent> occasional, float occasionalVolume, int least, int most,
             double rise) {
            this.loop = loop;
            this.loopVolume = loopVolume;
            this.occasional = occasional;
            this.occasionalVolume = occasionalVolume;
            this.least = least;
            this.most = most;
            this.rise = rise;
        }
    }

    private static final RandomSource RANDOM = RandomSource.create();
    private static final Map<Room, Loop> LOOPS = new EnumMap<>(Room.class);
    @Nullable
    private static Room here;
    private static long nextOccasional = Long.MIN_VALUE;

    private RoomAmbience() {
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private final float step;
        private float wanted;

        Loop(Room room) {
            super(room.loop.get(), SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            step = room.loopVolume / FADE_TICKS;
            looping = true;
            delay = 0;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = 0;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            volume = volume < wanted ? Math.min(wanted, volume + step) : Math.max(wanted, volume - step);
            if (wanted <= 0 && volume <= 0) {
                stop();
            }
        }
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null) {
            here = null;
            nextOccasional = Long.MIN_VALUE;
            LOOPS.clear();
            return;
        }
        if (level.getGameTime() % LOOK_TICKS == 0) {
            here = SkylinersClientConfig.ROOM_AMBIENCE.get() ? roomOf(player) : null;
        }
        SoundManager sounds = minecraft.getSoundManager();
        LOOPS.values().removeIf(loop -> loop.isStopped() || !sounds.isActive(loop));
        if (here != null && !LOOPS.containsKey(here)) {
            Loop loop = new Loop(here);
            LOOPS.put(here, loop);
            sounds.play(loop);
        }
        LOOPS.forEach((room, loop) -> loop.wanted = room == here ? room.loopVolume : 0);
        if (here == null) {
            nextOccasional = Long.MIN_VALUE;
        } else {
            occasional(level, player, here);
        }
    }

    @Nullable
    private static Room roomOf(LocalPlayer player) {
        AutopilotBlockEntity autopilot = rocketAround(player);
        if (autopilot == null || !RocketFlight.roomsOf(autopilot)) {
            return null;
        }
        int story = storyOf(player, autopilot);
        if (story == RocketSilhouette.GREENHOUSE_STORY) {
            return Room.GREENHOUSE;
        }
        return story == RocketSilhouette.POOL_STORY ? Room.POOL : null;
    }

    @Nullable
    private static AutopilotBlockEntity rocketAround(LocalPlayer player) {
        AutopilotBlockEntity ridden = SableClient.autopilot(player);
        if (ridden != null) {
            return ridden.craft() == Craft.ROCKET ? ridden : null;
        }
        for (AutopilotBlockEntity autopilot : AutopilotBlockEntity.loaded(player.level())) {
            BoundingBox frame = autopilot.frame();
            if (autopilot.craft() == Craft.ROCKET && frame != null && within(autopilot, frame, player)) {
                return autopilot;
            }
        }
        return null;
    }

    private static boolean within(AutopilotBlockEntity autopilot, BoundingBox frame, LocalPlayer player) {
        int[] floors = RocketFlight.storiesOf(autopilot);
        if (floors.length == 0 || !frame.isInside(player.blockPosition())) {
            return false;
        }
        double axisX = (frame.minX() + frame.maxX() + 1) / 2.0;
        double axisZ = (frame.minZ() + frame.maxZ() + 1) / 2.0;
        double body = RocketSilhouette.body(RocketSilhouette.height() / 2) * RocketSilhouette.scaleOf(floors[floors.length - 1] + 1);
        return Math.hypot(player.getX() - axisX, player.getZ() - axisZ) <= body;
    }

    private static int storyOf(LocalPlayer player, AutopilotBlockEntity autopilot) {
        int[] floors = RocketFlight.storiesOf(autopilot);
        Level level = autopilot.getLevel();
        if (floors.length < 2 || level == null) {
            return -1;
        }
        Vec3 head = Vec3.atBottomCenterOf(autopilot.getBlockPos());
        Vec3 onCockpitFloor = SableClient.toWorld(level, head);
        Vec3 up = SableClient.toWorld(level, head.add(0, 1, 0)).subtract(onCockpitFloor);
        double swum = player.isInWater() ? RocketSilhouette.POOL_DEPTH : 0;
        double feet = floors[floors.length - 1] + 1 + player.position().subtract(onCockpitFloor).dot(up) + SLACK + swum;
        for (int story = floors.length - 1; story >= 0; story--) {
            if (feet >= floors[story] + 1) {
                return story == floors.length - 1 ? -1 : story;
            }
        }
        return -1;
    }

    private static void occasional(ClientLevel level, LocalPlayer player, Room room) {
        long time = level.getGameTime();
        if (time < nextOccasional) {
            return;
        }
        if (nextOccasional != Long.MIN_VALUE) {
            double away = Mth.lerp(RANDOM.nextDouble(), NEAR, FAR);
            double round = RANDOM.nextDouble() * 2 * Math.PI;
            float pitch = 1 + (RANDOM.nextFloat() * 2 - 1) * STRAY;
            level.playLocalSound(player.getX() + Math.cos(round) * away, player.getEyeY() + room.rise, player.getZ() + Math.sin(round) * away,
                room.occasional.get(), SoundSource.AMBIENT, room.occasionalVolume, pitch, false);
        }
        nextOccasional = time + room.least + RANDOM.nextInt(room.most - room.least);
    }
}
