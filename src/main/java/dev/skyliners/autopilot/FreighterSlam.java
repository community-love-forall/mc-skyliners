package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LegBayBlockEntity;
import dev.skyliners.cabin.TurbulencePayload;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.impact.ImpactJolt;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class FreighterSlam {
    private static final double STRUCK = 0.6;
    private static final int LONGEST_TICKS = 4 * 60 * 20;
    private static final float ROAR_VOLUME = 3;
    private static final float ROAR_PITCH = 0.7F;
    private static final double EXHAUST_FROM_SINK = 4;
    private static final double EXHAUST_ABOVE = 1;
    private static final int EXHAUST_PUFFS = 4;
    private static final double EXHAUST_SPREAD = 1;
    private static final double EXHAUST_SCATTER = 0.08;
    private static final float CRASH_VOLUME = 10;
    private static final float JOLT = 1;
    private static final float SHAKE = 2;
    private static final int SHAKE_TICKS = 25;
    private static final double FELT_WITHIN = 64;
    private static final int RING_TICKS = 24;
    private static final double RING_FROM = 12;
    private static final double RING_TO = 48;
    private static final int DEBRIS = 40;
    private static final double DEBRIS_SPREAD = 1.2;
    private static final double DEBRIS_SPEED = 0.35;
    private static final int PUFFS = 6;

    public enum Answer implements StringRepresentable {
        SLAMMING,
        BUSY,
        NOT_FLYING,
        HELD,
        SWITCHED_OFF,
        NO_SHIP;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Stage {
        UNAVAILABLE, READY, FIRING
    }

    private boolean firing;
    private boolean ready;
    private boolean struck;
    private int ticks;
    private int sinceStruck;
    private Vec3 struckAt = Vec3.ZERO;
    private boolean begun;

    boolean firing() {
        return firing;
    }

    double legsDueIn() {
        return Math.max(0, LegBayBlockEntity.LOWER_TICKS - ticks) / (double) SharedConstants.TICKS_PER_SECOND;
    }

    Answer start(ServerLevel level, AutopilotBlockEntity autopilot, double radio, @Nullable String held) {
        Answer refused = refusal(autopilot, radio, held);
        if (refused != null) {
            return refused;
        }
        firing = true;
        begun = true;
        struck = false;
        ticks = 0;
        Vec3 at = heardAt(autopilot);
        level.playSound(null, at.x, at.y, at.z, SkylinersRegistry.SPEED_BOOST.get(), SoundSource.BLOCKS, ROAR_VOLUME,
            ROAR_PITCH);
        autopilot.changed();
        return Answer.SLAMMING;
    }

    void tick(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight, Vec3 middle, double radio,
              List<List<BlockPos>> clusters, List<BlockPos> feet, @Nullable String held) {
        boolean could = refusal(autopilot, radio, held) == null;
        if (could != ready) {
            ready = could;
            autopilot.changed();
        }
        if (firing && !begun) {
            firing = false;
            autopilot.changed();
        }
        if (!firing) {
            return;
        }
        ticks++;
        if (!struck) {
            driveDown(level, autopilot, flight, clusters);
        }
        if (!struck && radio < STRUCK) {
            strike(level, autopilot, middle, radio, feet);
        }
        if (struck && sinceStruck++ < RING_TICKS) {
            rollDust(level);
        }
        if (!comingDown(autopilot) || ticks > LONGEST_TICKS) {
            firing = false;
            begun = false;
            autopilot.changed();
        }
    }

    @Nullable
    private Answer refusal(AutopilotBlockEntity autopilot, double radio, @Nullable String held) {
        if (!SkylinersConfig.FREIGHTER_SLAM_LANDING.get()) {
            return Answer.SWITCHED_OFF;
        }
        if (firing) {
            return Answer.BUSY;
        }
        if (!FreighterJump.flyingAlong(autopilot)) {
            return Answer.NOT_FLYING;
        }
        return held != null ? Answer.HELD : null;
    }

    private static boolean comingDown(AutopilotBlockEntity autopilot) {
        return autopilot.phase == AutopilotBlockEntity.Phase.DESCENT || autopilot.phase == AutopilotBlockEntity.Phase.LAND;
    }

    private void driveDown(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight,
                           List<List<BlockPos>> clusters) {
        BoundingBox frame = autopilot.frame();
        if (flight.velocity().y < -EXHAUST_FROM_SINK && !clusters.isEmpty() && frame != null) {
            List<BlockPos> cluster = clusters.get(ticks % clusters.size());
            Vec3 under = Vec3.atBottomCenterOf(autopilot.getBlockPos()).add(middleOf(cluster));
            Vec3 world = SableFlight.toWorld(level, new Vec3(under.x, frame.maxY() + 1 + EXHAUST_ABOVE, under.z));
            RocketPlumes.send(level, SkylinersRegistry.ROCKET_EXHAUST.get(), world, EXHAUST_PUFFS, EXHAUST_SPREAD,
                EXHAUST_SCATTER);
        }
        Aboard.players(autopilot).forEach(ServerPlayer::resetFallDistance);
    }

    private static Vec3 middleOf(List<BlockPos> cluster) {
        Vec3 sum = Vec3.ZERO;
        for (BlockPos relay : cluster) {
            sum = sum.add(relay.getX(), relay.getY(), relay.getZ());
        }
        return cluster.isEmpty() ? Vec3.ZERO : sum.scale(1.0 / cluster.size());
    }

    private void strike(ServerLevel level, AutopilotBlockEntity autopilot, Vec3 middle, double radio, List<BlockPos> feet) {
        struck = true;
        sinceStruck = 0;
        List<ServerPlayer> aboard = Aboard.players(autopilot);
        level.playSound(null, middle.x, middle.y, middle.z, SkylinersRegistry.FREIGHTER_SLAM.get(), SoundSource.BLOCKS,
            CRASH_VOLUME, 1);
        for (ServerPlayer player : level.players()) {
            double away = player.position().distanceTo(middle);
            if (aboard.contains(player)) {
                PacketDistributor.sendToPlayer(player, new ImpactJolt(JOLT));
                PacketDistributor.sendToPlayer(player, new TurbulencePayload(SHAKE, SHAKE_TICKS));
            } else if (away < FELT_WITHIN) {
                PacketDistributor.sendToPlayer(player, new ImpactJolt((float) (JOLT * (1 - away / FELT_WITHIN))));
            }
        }
        double ground = Double.MAX_VALUE;
        for (BlockPos foot : feet) {
            BlockPos plot = autopilot.getBlockPos().offset(foot);
            Vec3 world = SableFlight.toWorld(level, new Vec3(plot.getX() + 0.5, plot.getY(), plot.getZ() + 0.5));
            throwEarth(level, world.subtract(0, radio, 0));
            ground = Math.min(ground, world.y - radio);
        }
        struckAt = new Vec3(middle.x, ground == Double.MAX_VALUE ? middle.y : ground, middle.z);
    }

    private static void throwEarth(ServerLevel level, Vec3 foot) {
        BlockState ground = level.getBlockState(BlockPos.containing(foot.x, foot.y - 0.5, foot.z));
        BlockState thrown = ground.isAir() ? Blocks.DIRT.defaultBlockState() : ground;
        Vec3 over = foot.add(0, DEBRIS_SPREAD / 2, 0);
        RocketPlumes.send(level, new BlockParticleOption(ParticleTypes.BLOCK, thrown), over, DEBRIS, DEBRIS_SPREAD, DEBRIS_SPEED);
        RocketPlumes.send(level, ParticleTypes.EXPLOSION, over, PUFFS, DEBRIS_SPREAD, 0);
    }

    private void rollDust(ServerLevel level) {
        double front = frontAt(sinceStruck);
        double speed = front - frontAt(sinceStruck - 1);
        RocketPlumes.tell(level, struckAt, new RocketDustRing(struckAt.x, struckAt.y, struckAt.z, (float) front, (float) speed));
    }

    private static double frontAt(int age) {
        double share = Math.min(1, Math.max(0, (double) age / RING_TICKS));
        return RING_FROM + (RING_TO - RING_FROM) * (1 - (1 - share) * (1 - share));
    }

    Stage stage() {
        if (firing) {
            return Stage.FIRING;
        }
        return ready ? Stage.READY : Stage.UNAVAILABLE;
    }

    private static Vec3 heardAt(AutopilotBlockEntity autopilot) {
        Vec3 middle = FreighterFlight.middleOf(autopilot);
        return middle == null ? Vec3.atCenterOf(autopilot.getBlockPos()) : middle;
    }

    void saveShown(CompoundTag tag) {
        tag.putBoolean("FreighterSlamFiring", firing);
        tag.putBoolean("FreighterSlamReady", ready);
    }

    void loadShown(CompoundTag tag) {
        firing = tag.getBoolean("FreighterSlamFiring");
        ready = tag.getBoolean("FreighterSlamReady");
    }
}
