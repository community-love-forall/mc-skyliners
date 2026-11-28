package dev.skyliners.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LaserBolt;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

public final class LaserBolts {
    private static final int LIFE_TICKS = 4;
    private static final float CORE = 0.05F;
    private static final float GLOW = 0.16F;
    private static final int CORE_COLOUR = 0xFFFFE8E8;
    private static final double BOLT_LENGTH = 2;
    private static final double FADE_BLOCKS = 8;
    private static final int MOST_HELD_TICKS = 40;
    private static final double MOST_REACH = 96;
    private static final double FLASH_TICKS = 2;
    private static final float FLASH_REACH = 0.1F;
    private static final float FLASH_WIDTH = 0.02F;
    private static final float FLASH_HEART = 0.035F;
    private static final double BURST_TICKS = 3;
    private static final float BURST_SIZE = 3;
    private static final int SPARKS = 10;
    private static final int CRACKLES = 6;
    private static final double SPARK_SPEED = 0.6;
    private static final double CRACKLE_SPEED = 0.25;
    private static final int SMOKE = 2;
    private static final int MOUNTED_SPARKS = 12;
    private static final double MOUNTED_SPREAD = 0.2;
    private static final double MOUNTED_SPARK_SPEED = 0.15;
    private static final float HIT_VOLUME = 0.7F;
    private static final float HIT_PITCH = 0.9F;
    private static final float HIT_PITCH_SPREAD = 0.25F;
    private static final double HALO_HEAD = 0.18;
    private static final double HALO_TAIL = 0.06;
    private static final double GLOW_HEAD = 0.11;
    private static final double GLOW_TAIL = 0.04;
    private static final double CORE_HEAD = 0.045;
    private static final double CORE_TAIL = 0.015;
    private static final float TAIL_STRENGTH = 0.35F;
    private static final double FAINTEST = 0.002;
    private static final double BOLDEST = 0.02;
    private static final int HOT_CORE = 0xFFFFF4D8;
    private static final int HALO_ALPHA = 0x60;
    private static final double MOST_LAG_TICKS = 6;
    private static final double AT_MUZZLE = 2;
    private static final RenderType HALO = RenderType.create(Skyliners.MOD_ID + "_laser_halo", DefaultVertexFormat.POSITION_COLOR,
        VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE, false, true, RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.POSITION_COLOR_SHADER)
            .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
            .setCullState(RenderStateShard.NO_CULL)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .createCompositeState(false));
    private static final RenderType GLOWING = RenderType.create(Skyliners.MOD_ID + "_laser_glow", DefaultVertexFormat.POSITION_COLOR,
        VertexFormat.Mode.QUADS, RenderType.TRANSIENT_BUFFER_SIZE, false, true, RenderType.CompositeState.builder()
            .setShaderState(RenderStateShard.RENDERTYPE_LIGHTNING_SHADER)
            .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
            .setCullState(RenderStateShard.NO_CULL)
            .setWriteMaskState(RenderStateShard.COLOR_WRITE)
            .createCompositeState(false));

    private static final List<Bolt> BOLTS = new ArrayList<>();
    private static int now;
    private static int received;
    @Nullable
    private static LaserBolt.Seen seen;

    static final class Bolt {
        private final Vec3 from;
        private final Vec3 to;
        private final int glow;
        private final int holder;
        private final boolean strikes;
        private final int fired;
        @Nullable
        private Vec3 tip;
        @Nullable
        private Vec3 start;
        private boolean fromMuzzle;
        private double length = Double.NaN;
        private boolean burst;
        private int frames;

        private Bolt(LaserBolt bolt, int fired) {
            this.from = bolt.from();
            this.to = bolt.to();
            this.glow = bolt.glow();
            this.holder = bolt.holder();
            this.strikes = bolt.strikes();
            this.fired = fired;
        }

        Vec3 to() {
            ClientLevel level = Minecraft.getInstance().level;
            return level == null ? to : SableClient.toWorld(level, to);
        }

        private boolean held() {
            return holder != LaserBolt.NO_HOLDER;
        }

        private double arrives() {
            return Double.isNaN(length) ? Double.POSITIVE_INFINITY : length / LaserBolt.HELD_SPEED;
        }

        private boolean over() {
            int age = now - fired;
            if (!held()) {
                return age > LIFE_TICKS;
            }
            return age > MOST_HELD_TICKS || age > arrives() + Math.max(BOLT_LENGTH / LaserBolt.HELD_SPEED, BURST_TICKS);
        }
    }

    private LaserBolts() {
    }

    public static void add(LaserBolt bolt) {
        received++;
        Bolt drawn = new Bolt(bolt, now);
        BOLTS.add(drawn);
        if (!drawn.held()) {
            sparks(drawn.to());
        }
        seen = new LaserBolt.Seen(received, bolt.holder(), 0, 0, false, null, 0, 0);
    }

    public static void tick(ClientTickEvent.Post event) {
        now++;
        for (Bolt bolt : BOLTS) {
            if (bolt.held() && bolt.strikes && !bolt.burst && now - bolt.fired >= bolt.arrives()) {
                bolt.burst = true;
                burst(bolt);
            }
        }
        BOLTS.removeIf(Bolt::over);
    }

    private static void burst(Bolt bolt) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        RandomSource random = level.getRandom();
        spray(level, ParticleTypes.ELECTRIC_SPARK, bolt.to, SPARKS, SPARK_SPEED, random);
        spray(level, ParticleTypes.CRIT, bolt.to, CRACKLES, CRACKLE_SPEED, random);
        spray(level, ParticleTypes.SMOKE, bolt.to, SMOKE, 0, random);
        Vec3 heard = SableClient.toWorld(level, bolt.to);
        float pitch = HIT_PITCH + random.nextFloat() * HIT_PITCH_SPREAD;
        level.playLocalSound(heard.x, heard.y, heard.z, SkylinersRegistry.LASER_CROSSBOW_HIT.get(), SoundSource.PLAYERS, HIT_VOLUME, pitch, false);
    }

    private static void sparks(Vec3 at) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        RandomSource random = level.getRandom();
        for (int i = 0; i < MOUNTED_SPARKS; i++) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x + random.nextGaussian() * MOUNTED_SPREAD, at.y + random.nextGaussian() * MOUNTED_SPREAD,
                at.z + random.nextGaussian() * MOUNTED_SPREAD, random.nextGaussian() * MOUNTED_SPARK_SPEED, random.nextGaussian() * MOUNTED_SPARK_SPEED,
                random.nextGaussian() * MOUNTED_SPARK_SPEED);
        }
    }

    private static void spray(ClientLevel level, ParticleOptions particle, Vec3 at, int count, double speed, RandomSource random) {
        for (int i = 0; i < count; i++) {
            level.addParticle(particle, at.x, at.y, at.z, random.triangle(0, speed), random.triangle(0, speed), random.triangle(0, speed));
        }
    }

    static boolean none() {
        return BOLTS.isEmpty();
    }

    @Nullable
    public static LaserBolt.Seen seen() {
        return seen;
    }

    static List<Bolt> from(Vec3 muzzle, Vec3 velocity) {
        Vec3 lag = velocity.scale(MOST_LAG_TICKS / SharedConstants.TICKS_PER_SECOND);
        List<Bolt> found = new ArrayList<>();
        for (Bolt bolt : BOLTS) {
            if (!bolt.held() && offStretch(bolt.from, muzzle, lag) <= AT_MUZZLE) {
                found.add(bolt);
            }
        }
        return found;
    }

    private static double offStretch(Vec3 point, Vec3 start, Vec3 along) {
        double length = along.lengthSqr();
        double share = length == 0 ? 0 : Mth.clamp(point.subtract(start).dot(along) / length, 0, 1);
        return point.distanceTo(start.add(along.scale(share)));
    }

    static void drawFrom(List<Bolt> bolts, Vec3 tip) {
        for (Bolt bolt : bolts) {
            bolt.tip = tip;
        }
    }

    static Vec3 inWorld(@Nullable SableClient.Placing placing, Vec3 point) {
        if (placing == null) {
            return point;
        }
        Vector3d placed = placing.transform().transformPosition(new Vector3d(point.x, point.y, point.z));
        return new Vec3(placed.x, placed.y, placed.z);
    }

    public static void stage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || BOLTS.isEmpty()) {
            return;
        }
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        List<Flight> flights = new ArrayList<>();
        Map<Integer, Vec3> muzzles = new HashMap<>();
        for (Bolt bolt : BOLTS) {
            if (bolt.held()) {
                Vec3 muzzle = bolt.start != null ? null
                    : muzzles.computeIfAbsent(bolt.holder, holder -> muzzle(holder, camera, event.getProjectionMatrix(), partial));
                flights.add(flightOf(bolt, muzzle, camera, partial));
            }
        }
        flights.removeIf(flight -> flight.length() > MOST_REACH);
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        Matrix4f matrix = pose.last().pose();
        VertexConsumer beams = buffers.getBuffer(RenderType.lightning());
        for (Bolt bolt : BOLTS) {
            if (!bolt.held()) {
                mounted(beams, matrix, bolt, camera, partial);
            }
        }
        buffers.endBatch(RenderType.lightning());
        if (!flights.isEmpty()) {
            VertexConsumer halos = buffers.getBuffer(HALO);
            for (Flight flight : flights) {
                streak(halos, matrix, eye, flight, HALO_HEAD, HALO_TAIL, HALO_ALPHA << 24 | flight.glow() & 0xFFFFFF);
            }
            buffers.endBatch(HALO);
            VertexConsumer glows = buffers.getBuffer(GLOWING);
            for (Flight flight : flights) {
                flight(glows, matrix, camera, flight);
            }
            buffers.endBatch(GLOWING);
        }
        pose.popPose();
    }

    private static void mounted(VertexConsumer beams, Matrix4f matrix, Bolt bolt, Camera camera, float partial) {
        float fade = 1 - Math.min(1, (now - bolt.fired + partial) / LIFE_TICKS);
        Vec3 from = bolt.tip == null ? bolt.from : inWorld(SableClient.placing(bolt.tip, partial), bolt.tip);
        Vec3 to = inWorld(SableClient.placing(bolt.to, partial), bolt.to);
        drawn(bolt, camera, from, 0, 0);
        beam(beams, matrix, from, to, GLOW, fade(bolt.glow, fade));
        beam(beams, matrix, from, to, CORE, fade(CORE_COLOUR, fade));
    }

    private record Flight(Vec3 from, Vec3 to, double length, double age, int glow, boolean strikes) {
        Vec3 at(double along) {
            return length == 0 ? from : from.add(to.subtract(from).scale(Mth.clamp(along / length, 0, 1)));
        }

        double flown() {
            return age * LaserBolt.HELD_SPEED;
        }

        Vec3 head() {
            return at(flown());
        }

        Vec3 tail() {
            return at(flown() - BOLT_LENGTH);
        }

        float strength() {
            if (strikes) {
                return flown() < length + BOLT_LENGTH ? 1 : 0;
            }
            return (float) (1 - Mth.clamp((flown() - (length - FADE_BLOCKS)) / FADE_BLOCKS, 0, 1));
        }

        double sinceStruck() {
            return age - length / LaserBolt.HELD_SPEED;
        }
    }

    @Nullable
    private static Vec3 muzzle(int holder, Camera camera, Matrix4f projection, float partial) {
        ClientLevel level = Minecraft.getInstance().level;
        Entity entity = level == null ? null : level.getEntity(holder);
        return entity == null ? null : LaserCrossbowHands.muzzle(entity, camera, projection, partial);
    }

    private static Flight flightOf(Bolt bolt, @Nullable Vec3 muzzle, Camera camera, float partial) {
        SableClient.Placing leaving = SableClient.placing(bolt.from, partial);
        if (bolt.start == null) {
            bolt.fromMuzzle = muzzle != null;
            bolt.start = muzzle == null ? bolt.from : SableClient.toDrawnPlot(bolt.from, muzzle, partial);
        }
        Vec3 from = inWorld(leaving, bolt.start);
        Vec3 to = inWorld(SableClient.placing(bolt.to, partial), bolt.to);
        bolt.length = from.distanceTo(to);
        Flight flight = new Flight(from, to, bolt.length, now - bolt.fired + partial, bolt.glow, bolt.strikes);
        double tailFlown = Mth.clamp(flight.flown() - BOLT_LENGTH, 0, bolt.length);
        drawn(bolt, camera, from, tailFlown, Math.min(flight.flown(), bolt.length) - tailFlown);
        return flight;
    }

    private static void drawn(Bolt bolt, Camera camera, Vec3 from, double flown, double streak) {
        bolt.frames++;
        if (bolt == BOLTS.get(BOLTS.size() - 1)) {
            seen = new LaserBolt.Seen(received, bolt.holder, bolt.frames, now - bolt.fired, bolt.fromMuzzle, fromCamera(camera, from), flown, streak);
        }
    }

    private static Vec3 fromCamera(Camera camera, Vec3 point) {
        Vec3 offset = point.subtract(camera.getPosition());
        Vector3f view = new Quaternionf(camera.rotation()).conjugate().transform(new Vector3f((float) offset.x, (float) offset.y, (float) offset.z));
        return new Vec3(view.x, view.y, -view.z);
    }

    private static void flight(VertexConsumer beams, Matrix4f matrix, Camera camera, Flight flight) {
        Vec3 eye = camera.getPosition();
        streak(beams, matrix, eye, flight, GLOW_HEAD, GLOW_TAIL, flight.glow());
        streak(beams, matrix, eye, flight, CORE_HEAD, CORE_TAIL, HOT_CORE);
        if (flight.age() < FLASH_TICKS) {
            flash(beams, matrix, camera, flight.from(), flight.glow(), 1, (float) (1 - flight.age() / FLASH_TICKS));
        }
        double sinceStruck = flight.sinceStruck();
        if (flight.strikes() && sinceStruck >= 0 && sinceStruck < BURST_TICKS) {
            flash(beams, matrix, camera, flight.to(), flight.glow(), BURST_SIZE, (float) (1 - sinceStruck / BURST_TICKS));
        }
    }

    private static void streak(VertexConsumer beams, Matrix4f matrix, Vec3 eye, Flight flight, double head, double tail, int colour) {
        float strength = flight.strength();
        if (strength <= 0) {
            return;
        }
        int bright = fade(colour, strength);
        ribbon(beams, matrix, eye, flight.tail(), flight.head(), tail, head, fade(bright, TAIL_STRENGTH), bright);
    }

    private static void ribbon(VertexConsumer beams, Matrix4f matrix, Vec3 eye, Vec3 from, Vec3 to, double halfFrom, double halfTo, int colourFrom,
        int colourTo) {
        Vec3 along = to.subtract(from);
        if (along.lengthSqr() < 1.0E-6) {
            return;
        }
        Vec3 nearSide = across(along, eye, from, halfFrom);
        Vec3 farSide = across(along, eye, to, halfTo);
        vertex(beams, matrix, from.subtract(nearSide), colourFrom);
        vertex(beams, matrix, from.add(nearSide), colourFrom);
        vertex(beams, matrix, to.add(farSide), colourTo);
        vertex(beams, matrix, to.subtract(farSide), colourTo);
    }

    private static Vec3 across(Vec3 along, Vec3 eye, Vec3 point, double half) {
        Vec3 view = point.subtract(eye);
        double away = view.length();
        Vec3 side = along.cross(view);
        if (side.lengthSqr() < 1.0E-9) {
            side = along.cross(Math.abs(along.normalize().y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0));
        }
        return side.normalize().scale(Mth.clamp(half, away * FAINTEST, away * BOLDEST));
    }

    private static void flash(VertexConsumer beams, Matrix4f matrix, Camera camera, Vec3 at, int glow, float size, float strength) {
        Vector3f left = camera.getLeftVector();
        Vector3f up = camera.getUpVector();
        diamond(beams, matrix, at, left, up, FLASH_REACH * size, FLASH_WIDTH * size, fade(glow, strength));
        diamond(beams, matrix, at, up, left, FLASH_REACH * size, FLASH_WIDTH * size, fade(glow, strength));
        diamond(beams, matrix, at, left, up, FLASH_HEART * size, FLASH_HEART * size, fade(HOT_CORE, strength));
    }

    private static void diamond(VertexConsumer beams, Matrix4f matrix, Vec3 at, Vector3f along, Vector3f across, float reach, float width,
        int colour) {
        vertex(beams, matrix, at.add(along.x * reach, along.y * reach, along.z * reach), colour);
        vertex(beams, matrix, at.add(across.x * width, across.y * width, across.z * width), colour);
        vertex(beams, matrix, at.add(-along.x * reach, -along.y * reach, -along.z * reach), colour);
        vertex(beams, matrix, at.add(-across.x * width, -across.y * width, -across.z * width), colour);
    }

    private static void beam(VertexConsumer beams, Matrix4f matrix, Vec3 from, Vec3 to, float half, int colour) {
        Vec3 along = to.subtract(from).normalize();
        Vec3 side = along.cross(Math.abs(along.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize().scale(half);
        Vec3 other = along.cross(side).normalize().scale(half);
        strip(beams, matrix, from, to, side, colour);
        strip(beams, matrix, from, to, other, colour);
    }

    private static void strip(VertexConsumer beams, Matrix4f matrix, Vec3 from, Vec3 to, Vec3 half, int colour) {
        vertex(beams, matrix, from.subtract(half), colour);
        vertex(beams, matrix, from.add(half), colour);
        vertex(beams, matrix, to.add(half), colour);
        vertex(beams, matrix, to.subtract(half), colour);
    }

    private static void vertex(VertexConsumer beams, Matrix4f matrix, Vec3 at, int colour) {
        beams.addVertex(matrix, (float) at.x, (float) at.y, (float) at.z).setColor(colour);
    }

    private static int fade(int colour, float share) {
        int alpha = Math.round((colour >>> 24) * share);
        return alpha << 24 | colour & 0xFFFFFF;
    }
}
