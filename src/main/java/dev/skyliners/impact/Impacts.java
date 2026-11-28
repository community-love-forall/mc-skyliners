package dev.skyliners.impact;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Impacts {
    private static final double TICKS = SharedConstants.TICKS_PER_SECOND;
    private static final double CONTACT = 2.5;
    private static final double BUMP = 4;
    private static final double HARD = 10;
    private static final double SMASH = 30;
    private static final int HIT_LONGEST = 4;
    private static final int QUIET_TICKS = 10;
    private static final double CRUNCH_HEARD = 96;
    private static final double THUD_HEARD = 32;
    private static final double SCRAPE_HEARD = 64;
    private static final double GROAN_HEARD = 48;
    private static final float CRUNCH_LOUD = 1;
    private static final float CRUNCH_LOUDEST = 2.5F;
    private static final float CRUNCH_HIGH = 1;
    private static final float CRUNCH_LOW = 0.7F;
    private static final float THUD_SOFT = 0.5F;
    private static final float THUD_LOUD = 1;
    private static final float THUD_HIGH = 1.15F;
    private static final float THUD_LOW = 0.95F;
    private static final int GROAN_AFTER = 15;
    private static final float GROAN_HIGH = 0.9F;
    private static final float GROAN_LOW = 0.7F;
    private static final double SCRAPE_SPEED = 3;
    private static final double SCRAPE_DRAG = 0.25;
    private static final double DRAG_SMOOTHING = 0.3;
    private static final int SCRAPE_TICKS = 4;
    private static final int SCRAPE_WITHIN = 10;
    private static final int SCRAPE_EVERY = 20;
    private static final double SCRAPE_FASTEST = 25;
    private static final float SCRAPE_SOFT = 0.5F;
    private static final float SCRAPE_LOUD = 1;
    private static final float SCRAPE_LOW = 0.85F;
    private static final float SCRAPE_HIGH = 1.1F;
    private static final double BY_EAR = 6;
    private static final double JUMPED = 4;
    private static final long NEVER = Long.MAX_VALUE;

    private Vec3 lastVelocity;
    private Vec3 lastCentre;
    private Vec3 hit = Vec3.ZERO;
    private int hitTicks;
    private int quiet;
    private double drag;
    private Vec3 push = Vec3.ZERO;
    private int sliding;
    private int touched;
    private long groanAt = NEVER;
    private float groanVolume;

    public void tick(ServerLevel level, BlockEntity anchor) {
        SableFlight.Body body = SkylinersConfig.IMPACT_SOUNDS.get() ? SableFlight.body(anchor) : null;
        if (body == null) {
            forget();
            return;
        }
        if (lastVelocity == null || jumped(body)) {
            remember(body);
            return;
        }
        Vec3 pushed = body.velocity().subtract(lastVelocity).add(0, SableFlight.gravity(level, body.centre()) / TICKS, 0);
        quiet = Math.max(0, quiet - 1);
        touched = Math.max(0, touched - 1);
        feelHit(level, anchor, body, pushed);
        feelSlide(level, anchor, body, pushed);
        if (level.getGameTime() >= groanAt) {
            groanAt = NEVER;
            float pitch = Mth.lerp(level.getRandom().nextFloat(), GROAN_LOW, GROAN_HIGH);
            play(level, SkylinersRegistry.IMPACT_GROAN, body.centre(), groanVolume, pitch, GROAN_HEARD, Aboard.players(anchor));
        }
        remember(body);
    }

    private void feelHit(ServerLevel level, BlockEntity anchor, SableFlight.Body body, Vec3 pushed) {
        boolean pushedBack = pushed.length() >= CONTACT;
        if (pushedBack) {
            touched = SCRAPE_WITHIN;
        }
        if (hitTicks > 0 && (!pushedBack || hitTicks >= HIT_LONGEST)) {
            struck(level, anchor, body, hit);
            hit = Vec3.ZERO;
            hitTicks = 0;
        }
        if (pushedBack) {
            hit = hit.add(pushed);
            hitTicks++;
        }
    }

    private void struck(ServerLevel level, BlockEntity anchor, SableFlight.Body body, Vec3 blow) {
        double hard = blow.length();
        if (quiet > 0 || hard < BUMP || (hard < HARD && sliding >= SCRAPE_TICKS)) {
            return;
        }
        quiet = QUIET_TICKS;
        Vec3 at = where(body, blow);
        List<ServerPlayer> aboard = Aboard.players(anchor);
        if (hard >= HARD) {
            float share = (float) Mth.clamp((hard - HARD) / (SMASH - HARD), 0, 1);
            groanVolume = Mth.lerp(share, CRUNCH_LOUD, CRUNCH_LOUDEST);
            play(level, SkylinersRegistry.IMPACT_CRUNCH, at, groanVolume, Mth.lerp(share, CRUNCH_HIGH, CRUNCH_LOW), CRUNCH_HEARD, aboard);
            groanAt = level.getGameTime() + GROAN_AFTER;
        } else {
            float share = (float) Mth.clamp((hard - BUMP) / (HARD - BUMP), 0, 1);
            play(level, SkylinersRegistry.IMPACT_THUD, at, Mth.lerp(share, THUD_SOFT, THUD_LOUD), Mth.lerp(share, THUD_HIGH, THUD_LOW), THUD_HEARD, aboard);
        }
        ImpactJolt jolt = new ImpactJolt((float) Math.min(1, hard / SMASH));
        aboard.forEach(player -> PacketDistributor.sendToPlayer(player, jolt));
    }

    private void feelSlide(ServerLevel level, BlockEntity anchor, SableFlight.Body body, Vec3 pushed) {
        drag += DRAG_SMOOTHING * (slowed(body.velocity()) - drag);
        push = push.lerp(pushed, DRAG_SMOOTHING);
        double speed = body.velocity().horizontalDistance();
        sliding = speed >= SCRAPE_SPEED && drag >= SCRAPE_DRAG && (sliding > 0 || touched > 0) ? sliding + 1 : 0;
        if (sliding < SCRAPE_TICKS || (sliding - SCRAPE_TICKS) % SCRAPE_EVERY != 0) {
            return;
        }
        float share = (float) Mth.clamp((speed - SCRAPE_SPEED) / (SCRAPE_FASTEST - SCRAPE_SPEED), 0, 1);
        play(level, SkylinersRegistry.IMPACT_SCRAPE, where(body, push), Mth.lerp(share, SCRAPE_SOFT, SCRAPE_LOUD), Mth.lerp(share, SCRAPE_LOW, SCRAPE_HIGH),
            SCRAPE_HEARD, Aboard.players(anchor));
    }

    private double slowed(Vec3 velocity) {
        double speed = lastVelocity.horizontalDistance();
        if (speed < SCRAPE_SPEED) {
            return 0;
        }
        return ((lastVelocity.x - velocity.x) * lastVelocity.x + (lastVelocity.z - velocity.z) * lastVelocity.z) / speed;
    }

    private boolean jumped(SableFlight.Body body) {
        double fastest = Math.max(body.velocity().length(), lastVelocity.length());
        return body.centre().distanceTo(lastCentre) > fastest / TICKS + JUMPED;
    }

    private void remember(SableFlight.Body body) {
        lastVelocity = body.velocity();
        lastCentre = body.centre();
    }

    private void forget() {
        lastVelocity = null;
        lastCentre = null;
        hit = Vec3.ZERO;
        hitTicks = 0;
        quiet = 0;
        drag = 0;
        push = Vec3.ZERO;
        sliding = 0;
        touched = 0;
        groanAt = NEVER;
    }

    private static Vec3 where(SableFlight.Body body, Vec3 pushed) {
        if (pushed.lengthSqr() < 1e-6) {
            return body.centre();
        }
        Vec3 way = pushed.normalize().reverse();
        Vec3 from = body.centre();
        AABB box = body.bounds();
        double out = Math.min(outTo(from.x, way.x, box.minX, box.maxX), Math.min(outTo(from.y, way.y, box.minY, box.maxY), outTo(from.z, way.z, box.minZ, box.maxZ)));
        return from.add(way.scale(out));
    }

    private static double outTo(double from, double way, double min, double max) {
        if (Math.abs(way) < 1e-6) {
            return Double.POSITIVE_INFINITY;
        }
        return Math.max(0, ((way > 0 ? max : min) - from) / way);
    }

    private static void play(ServerLevel level, Holder<SoundEvent> sound, Vec3 at, float volume, float pitch, double heard, List<ServerPlayer> aboard) {
        double reach = heard * Math.max(1, volume);
        long seed = level.getRandom().nextLong();
        for (ServerPlayer player : level.players()) {
            Vec3 ear = player.getEyePosition();
            double away = ear.distanceTo(at);
            boolean broughtNear = aboard.contains(player) && away > BY_EAR;
            if (!broughtNear && away > reach) {
                continue;
            }
            Vec3 from = broughtNear ? ear.add(at.subtract(ear).scale(BY_EAR / away)) : at;
            player.connection.send(new ClientboundSoundPacket(sound, SoundSource.BLOCKS, from.x, from.y, from.z, volume, pitch, seed));
        }
    }
}
