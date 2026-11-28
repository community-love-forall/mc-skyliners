package dev.skyliners.selfdestruct;

import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Blast {
    private static final int MOST = 4;
    private static final double VIEW_DISTANCE = 512;
    private static final int FIREBALL_TICKS = 30;
    private static final double SPOT_FIRE = 5;
    private static final double CORE_START = 3;
    private static final double CORE = 13;
    private static final int FIRE_PUFFS = 40;
    private static final double CORE_SHARE = 0.3;
    private static final int BANGS = 4;
    private static final int FLAMES = 20;
    private static final int LAVA = 6;
    private static final double FIRE_OUT = 0.08;
    private static final double FIRE_RISE = 0.05;
    private static final int EMBER_TICKS = 40;
    private static final int EMBERS = 8;
    private static final double EMBER_SPEED = 0.2;
    private static final int WAVE_TICKS = 40;
    private static final double WAVE_RADIUS = 70;
    private static final int WAVE_PUFFS = 32;
    private static final double GROUND_NEAR = 12;
    private static final double GROUND_DUST = 4;
    private static final double SKY_RING = 3;
    private static final double WAVE_TURN = 0.37;
    private static final double WAVE_LIFT = 0.08;
    private static final double WAVE_TOSS = 0.28;
    private static final int SMOKE_TICKS = 200;
    private static final int SMOKE_FADE = 60;
    private static final double SMOKE_PUFFS = 10;
    private static final int RISE_TICKS = 160;
    private static final double STEM_HEIGHT = 40;
    private static final double STEM_FOOT = 4;
    private static final double STEM_TOP = 6;
    private static final double CAP_RADIUS = 20;
    private static final double CAP_HEIGHT = 0.42;
    private static final int CAP_START = 20;
    private static final int GLOW_TICKS = 3 * FIREBALL_TICKS;
    private static final double CAP_SHOWS = 3;
    private static final double CAP_SHARE = 0.55;
    private static final double CROWN_SHARE = 0.6;
    private static final double GLOWING_FOOT = 0.4;
    private static final double STEM_SPREAD = 0.006;
    private static final double STEM_SWIRL = 0.012;
    private static final double SHAKE_RADIUS = 90;
    private static final double FLASH_RADIUS = 130;
    private static final double LOOK = 0.35;
    private static final float LOOKING_AWAY = 0.45F;
    private static final float HIDDEN = 0.3F;
    private static final double BANG_HEARD = 300;
    private static final double RUMBLE_HEARD = 200;
    private static final double SOUND_SPEED = 8;
    private static final int RUMBLE_LAG = 25;
    private static final float RUMBLE_NEAR = 0.45F;
    private static final float RUMBLE_FAR = 1.2F;

    private static final Map<ServerLevel, List<Blast>> GOING_ON = new HashMap<>();

    private final Vec3 centre;
    private final List<Vec3> spots;
    private final double size;
    private final List<Heard> heard = new ArrayList<>();
    private final List<ClientboundLevelParticlesPacket> outgoing = new ArrayList<>();
    private int age;
    private double smokeOwed;

    private record Heard(ServerPlayer player, int tick, Holder<SoundEvent> sound, float volume, float pitch, boolean atEar) {
    }

    private Blast(Vec3 centre, List<Vec3> spots, double size) {
        this.centre = centre;
        this.spots = spots.isEmpty() ? List.of(centre) : List.copyOf(spots);
        this.size = size;
    }

    public static void start(ServerLevel level, Vec3 centre, List<Vec3> spots, double size) {
        List<Blast> blasts = GOING_ON.computeIfAbsent(level, ignored -> new ArrayList<>());
        if (blasts.size() >= MOST) {
            return;
        }
        Blast blast = new Blast(centre, spots, size);
        blast.flash(level);
        blast.listen(level);
        blasts.add(blast);
    }

    static void tick(ServerLevel level) {
        List<Blast> blasts = GOING_ON.get(level);
        if (blasts != null && blasts.removeIf(blast -> blast.playOn(level)) && blasts.isEmpty()) {
            GOING_ON.remove(level);
        }
    }

    static void drop(ServerLevel level) {
        GOING_ON.remove(level);
    }

    private void flash(ServerLevel level) {
        double shakeRadius = SHAKE_RADIUS * size;
        double flashRadius = FLASH_RADIUS * size;
        for (ServerPlayer player : level.players()) {
            Vec3 eyes = player.getEyePosition();
            double distance = eyes.distanceTo(centre);
            if (player.isSpectator() || distance >= Math.max(shakeRadius, flashRadius)) {
                continue;
            }
            float shake = (float) Math.max(0, 1 - distance / shakeRadius);
            float flash = (float) Math.max(0, 1 - distance / flashRadius) * seen(level, player, eyes, distance);
            PacketDistributor.sendToPlayer(player, new BlastPayload(shake, flash));
        }
    }

    private float seen(ServerLevel level, ServerPlayer player, Vec3 eyes, double distance) {
        if (distance < 1) {
            return 1;
        }
        if (player.getLookAngle().dot(centre.subtract(eyes).scale(1 / distance)) < LOOK) {
            return LOOKING_AWAY;
        }
        return canSee(level, eyes, centre) ? 1 : HIDDEN;
    }

    private static boolean canSee(ServerLevel level, Vec3 from, Vec3 to) {
        Boolean blocked = BlockGetter.traverseBlocks(from, to, null, (ignored, pos) -> solid(level, pos), ignored -> Boolean.FALSE);
        return !blocked;
    }

    private static Boolean solid(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() ? Boolean.TRUE : null;
    }

    private void listen(ServerLevel level) {
        RandomSource random = level.getRandom();
        double bangHeard = BANG_HEARD * size;
        double rumbleHeard = RUMBLE_HEARD * size;
        for (ServerPlayer player : level.players()) {
            double distance = player.position().distanceTo(centre);
            int delay = (int) Math.ceil(distance / SOUND_SPEED);
            if (distance <= bangHeard) {
                heard.add(new Heard(player, delay, SkylinersRegistry.SELF_DESTRUCT_BLAST, 1.0F, 0.9F + random.nextFloat() * 0.2F, false));
            }
            if (distance <= rumbleHeard) {
                float volume = Mth.lerp((float) (distance / rumbleHeard), RUMBLE_NEAR, RUMBLE_FAR);
                heard.add(new Heard(player, delay + RUMBLE_LAG, SkylinersRegistry.SELF_DESTRUCT_RUMBLE, volume, 0.9F + random.nextFloat() * 0.2F, true));
            }
        }
    }

    private boolean playOn(ServerLevel level) {
        age++;
        heard.removeIf(sound -> sound.tick() <= age && play(level, sound));
        List<ServerPlayer> viewers = level.players().stream().filter(player -> player.position().closerThan(centre, VIEW_DISTANCE)).toList();
        if (!viewers.isEmpty()) {
            emit(level, level.getRandom());
            send(viewers);
        }
        return age >= SMOKE_TICKS && heard.isEmpty();
    }

    private boolean play(ServerLevel level, Heard sound) {
        ServerPlayer player = sound.player();
        if (player.level() == level && !player.isRemoved()) {
            Vec3 at = sound.atEar() ? player.getEyePosition() : centre;
            player.connection.send(new ClientboundSoundPacket(sound.sound(), SoundSource.BLOCKS, at.x, at.y, at.z, sound.volume(), sound.pitch(),
                level.getRandom().nextLong()));
        }
        return true;
    }

    private void emit(ServerLevel level, RandomSource random) {
        if (age == 1) {
            burst();
        }
        if (age <= FIREBALL_TICKS) {
            for (int i = 0; i < FIRE_PUFFS; i++) {
                fire(random);
            }
            sparks();
        }
        if (age <= EMBER_TICKS) {
            for (int i = 0; i < EMBERS; i++) {
                ember(random);
            }
        }
        if (age <= WAVE_TICKS) {
            wave(level, random);
        }
        smokeOwed += SMOKE_PUFFS * Math.min(1, (SMOKE_TICKS - age) / (double) SMOKE_FADE);
        for (; smokeOwed >= 1; smokeOwed--) {
            smoke(random);
        }
    }

    private void burst() {
        batch(ParticleTypes.FLASH, centre, 1, 0, 0, 0);
        batch(ParticleTypes.EXPLOSION_EMITTER, centre, 1, 0, 0, 0);
        for (int i = 0; i < spots.size(); i += Math.max(1, spots.size() / BANGS)) {
            batch(ParticleTypes.EXPLOSION_EMITTER, spots.get(i), 1, 0, 0, 0);
        }
    }

    private void fire(RandomSource random) {
        double grow = age / (double) FIREBALL_TICKS;
        Vec3 way = direction(random);
        if (random.nextDouble() < CORE_SHARE) {
            Vec3 up = new Vec3(way.x, Math.abs(way.y), way.z);
            double radius = Mth.lerp(grow, CORE_START, CORE) * size * (0.85 + 0.15 * random.nextDouble());
            puff(SkylinersRegistry.BLAST_FIRE.get(), centre.add(up.scale(radius)), up.scale(FIRE_OUT).add(0, FIRE_RISE, 0));
            return;
        }
        Vec3 spot = spots.get(random.nextInt(spots.size()));
        double radius = SPOT_FIRE * size * (0.3 + 0.7 * grow) * (0.6 + 0.4 * random.nextDouble());
        puff(SkylinersRegistry.BLAST_FIRE.get(), spot.add(way.scale(radius)), way.scale(FIRE_OUT).add(0, FIRE_RISE, 0));
    }

    private void sparks() {
        if (age % 2 != 0) {
            return;
        }
        double radius = Mth.lerp(age / (double) FIREBALL_TICKS, CORE_START, CORE) * size;
        batch(ParticleTypes.FLAME, centre.add(0, radius * 0.4, 0), FLAMES, radius * 0.5, radius * 0.35, 0.1);
        if (age % 4 == 0) {
            batch(ParticleTypes.LAVA, centre, LAVA, radius * 0.4, 1, 0);
        }
    }

    private void ember(RandomSource random) {
        Vec3 spot = spots.get(random.nextInt(spots.size()));
        Vec3 way = direction(random);
        Vec3 thrown = new Vec3(way.x, Math.abs(way.y) * 0.6 + 0.2, way.z).scale(EMBER_SPEED * size * (0.5 + random.nextDouble()));
        puff(SkylinersRegistry.BLAST_EMBER.get(), spot, thrown);
    }

    private void wave(ServerLevel level, RandomSource random) {
        double radius = WAVE_RADIUS * size * reach(age);
        double speed = WAVE_RADIUS * size * reachPerTick(age);
        double turn = age * WAVE_TURN;
        for (int i = 0; i < WAVE_PUFFS; i++) {
            double angle = (i + random.nextDouble()) * Mth.TWO_PI / WAVE_PUFFS + turn;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double distance = radius * (0.95 + 0.07 * random.nextDouble());
            double x = centre.x + cos * distance;
            double z = centre.z + sin * distance;
            double outward = speed * (0.85 + 0.3 * random.nextDouble());
            double lift = i % 3 == 0 ? WAVE_TOSS : WAVE_LIFT * (1 + random.nextDouble());
            puff(SkylinersRegistry.BLAST_WAVE.get(), new Vec3(x, ringHeight(level, x, z, random), z),
                new Vec3(cos * outward - sin * 0.02, lift, sin * outward + cos * 0.02));
        }
    }

    private double ringHeight(ServerLevel level, double x, double z, RandomSource random) {
        BlockPos column = BlockPos.containing(x, centre.y, z);
        if (level.isLoaded(column)) {
            int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
            if (centre.y - ground <= GROUND_NEAR * size) {
                return ground + 0.5 + random.nextDouble() * GROUND_DUST;
            }
        }
        return centre.y + (random.nextDouble() - 0.5) * SKY_RING;
    }

    private static double reach(int age) {
        double t = Math.min(1, age / (double) WAVE_TICKS);
        return 1 - (1 - t) * (1 - t);
    }

    private static double reachPerTick(int age) {
        double t = Math.min(1, age / (double) WAVE_TICKS);
        return 2 * (1 - t) / WAVE_TICKS;
    }

    private void smoke(RandomSource random) {
        double rise = Math.min(1, age / (double) RISE_TICKS);
        double top = STEM_HEIGHT * size * (1 - (1 - rise) * (1 - rise));
        double cap = CAP_RADIUS * size * spread();
        if (cap >= CAP_SHOWS && random.nextDouble() < CAP_SHARE) {
            capPuff(random, top, cap);
            return;
        }
        double along = random.nextBoolean() ? 0.82 + 0.18 * random.nextDouble() : random.nextDouble();
        double radius = Mth.lerp(along, STEM_FOOT, STEM_TOP) * size * (0.7 + 0.3 * random.nextDouble());
        double angle = random.nextDouble() * Mth.TWO_PI;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        boolean glowing = age < GLOW_TICKS && along < GLOWING_FOOT;
        puff(glowing ? SkylinersRegistry.BLAST_FIRE.get() : SkylinersRegistry.BLAST_SMOKE.get(),
            new Vec3(centre.x + cos * radius, centre.y + top * along, centre.z + sin * radius),
            new Vec3(cos * STEM_SPREAD - sin * STEM_SWIRL, 0.02 + 0.09 * along, sin * STEM_SPREAD + cos * STEM_SWIRL));
    }

    private double spread() {
        double t = Mth.clamp((age - CAP_START) / (double) (SMOKE_TICKS - CAP_START), 0, 1);
        return t * (2 - t);
    }

    private void capPuff(RandomSource random, double top, double radius) {
        double angle = random.nextDouble() * Mth.TWO_PI;
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        double base = centre.y + top;
        double lift = STEM_HEIGHT * size * 2 * (1 - Math.min(1, age / (double) RISE_TICKS)) / RISE_TICKS * 0.9;
        double distance;
        double y;
        double outward;
        double up;
        if (random.nextDouble() < CROWN_SHARE) {
            distance = radius * Math.sqrt(random.nextDouble());
            double out = distance / radius;
            y = base + radius * CAP_HEIGHT * Math.pow(Math.max(0, 1 - out * out), 0.8);
            outward = 0.015 + 0.03 * out;
            up = lift + 0.012;
        } else {
            double phi = Math.PI + random.nextDouble() * Math.PI;
            distance = radius * 0.62 + radius * 0.38 * Math.cos(phi);
            y = base + radius * 0.38 * Math.sin(phi) * 0.7;
            outward = 0.03;
            up = lift - 0.012;
        }
        puff(SkylinersRegistry.BLAST_SMOKE.get(), new Vec3(centre.x + cos * distance, y, centre.z + sin * distance),
            new Vec3(cos * outward - sin * 0.008, up, sin * outward + cos * 0.008));
    }

    private static Vec3 direction(RandomSource random) {
        double y = random.nextDouble() * 2 - 1;
        double across = Math.sqrt(1 - y * y);
        double angle = random.nextDouble() * Mth.TWO_PI;
        return new Vec3(Math.cos(angle) * across, y, Math.sin(angle) * across);
    }

    private void puff(ParticleOptions type, Vec3 at, Vec3 velocity) {
        outgoing.add(new ClientboundLevelParticlesPacket(type, true, at.x, at.y, at.z, (float) velocity.x, (float) velocity.y, (float) velocity.z, 1, 0));
    }

    private void batch(ParticleOptions type, Vec3 at, int count, double across, double upDown, double speed) {
        outgoing.add(new ClientboundLevelParticlesPacket(type, true, at.x, at.y, at.z, (float) across, (float) upDown, (float) across, (float) speed, count));
    }

    private void send(List<ServerPlayer> viewers) {
        for (ServerPlayer player : viewers) {
            List<Packet<? super ClientGamePacketListener>> near = near(player);
            if (!near.isEmpty()) {
                player.connection.send(new ClientboundBundlePacket(near));
            }
        }
        outgoing.clear();
    }

    private List<Packet<? super ClientGamePacketListener>> near(ServerPlayer player) {
        List<Packet<? super ClientGamePacketListener>> near = new ArrayList<>(outgoing.size());
        for (ClientboundLevelParticlesPacket packet : outgoing) {
            if (player.distanceToSqr(packet.getX(), packet.getY(), packet.getZ()) <= VIEW_DISTANCE * VIEW_DISTANCE) {
                near.add(packet);
            }
        }
        return near;
    }
}
