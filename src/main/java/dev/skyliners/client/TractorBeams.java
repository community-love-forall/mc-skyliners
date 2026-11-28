package dev.skyliners.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.beam.TractorBeamBlockEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class TractorBeams {
    private static final double SEEN = 192;
    private static final float AT_LENS = 0.45F;
    private static final float AT_END = (float) TractorBeamBlockEntity.RADIUS;
    private static final int SIDES = 20;
    private static final int RINGS = 7;
    private static final double RING_TALL = 0.18;
    private static final double RING_SPEED = 0.12;
    private static final float RING_PROUD = 0.03F;
    private static final float POOL_WIDER = 1.5F;
    private static final double POOL_LIFT = 0.05;
    private static final int BEAM = 0x3058FF8C;
    private static final int RING = 0x8098FFB8;
    private static final int POOL = 0x6058FF8C;
    private static final float HUM_VOLUME = 0.7F;
    private static final Map<TractorBeamBlockEntity, Hum> HUMS = new HashMap<>();

    private TractorBeams() {
    }

    public static void tick(TractorBeamBlockEntity beam) {
        SoundManager sounds = Minecraft.getInstance().getSoundManager();
        HUMS.entrySet().removeIf(hum -> hum.getValue().isStopped() || hum.getKey().isRemoved());
        if (!HUMS.containsKey(beam)) {
            Hum hum = new Hum(beam);
            HUMS.put(beam, hum);
            sounds.play(hum);
        }
    }

    public static void stage(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || level == null) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(RenderType.lightning());
        Matrix4f pose = event.getPoseStack().last().pose();
        double ticks = DrawingClock.ticks(partialTick);
        for (TractorBeamBlockEntity beam : TractorBeamBlockEntity.loaded(level)) {
            if (beam.lit()) {
                draw(level, consumer, pose, camera, beam, partialTick, ticks);
            }
        }
        buffers.endBatch(RenderType.lightning());
    }

    private static void draw(ClientLevel level, VertexConsumer consumer, Matrix4f pose, Vec3 camera, TractorBeamBlockEntity beam,
        float partialTick, double ticks) {
        SableClient.View seen = SableClient.view(beam.lens(), beam.way(), new Vec3(0, 0, 1), partialTick);
        Vec3 from = seen != null ? seen.eye() : beam.lens();
        Vec3 way = seen != null ? seen.forward() : beam.way();
        if (from.distanceTo(camera) > SEEN) {
            return;
        }
        Vec3 ground = beam.shinesDown() ? SearchlightBeams.ground(level, from, way, TractorBeamBlockEntity.DOWN_REACH) : null;
        double length = beam.shinesDown() ? (ground != null ? ground.distanceTo(from) : TractorBeamBlockEntity.DOWN_REACH)
            : TractorBeamBlockEntity.UP_REACH;
        Vector3f side = new Vector3f((float) way.z, 0, (float) -way.x);
        if (side.lengthSquared() < 1.0E-4F) {
            side.set(1, 0, 0);
        }
        side.normalize();
        Vector3f across = new Vector3f((float) way.x, (float) way.y, (float) way.z).cross(side).normalize();
        Frame frame = new Frame(from, way, side, across, length);
        band(consumer, pose, camera, frame, 0, length, BEAM, BEAM & 0x00FFFFFF, 0);
        rings(consumer, pose, camera, frame, beam.shinesDown(), ticks);
        if (ground != null) {
            pool(consumer, pose, camera, ground.add(0, POOL_LIFT, 0), AT_END * POOL_WIDER);
        }
    }

    private record Frame(Vec3 from, Vec3 way, Vector3f side, Vector3f across, double length) {
        float width(double along) {
            return AT_LENS + (AT_END - AT_LENS) * (float) Math.min(1, along / Math.max(1, length));
        }
    }

    private static void rings(VertexConsumer consumer, Matrix4f pose, Vec3 camera, Frame frame, boolean shinesDown, double ticks) {
        double spacing = frame.length() / RINGS;
        double risen = (ticks * RING_SPEED) % spacing;
        for (int k = 0; k < RINGS; k++) {
            double up = k * spacing + risen;
            double along = shinesDown ? frame.length() - up : up;
            float fade = (float) Math.min(1, Math.min(up, frame.length() - up) / spacing);
            int alpha = Math.round((RING >>> 24) * Math.max(0, fade));
            int colour = alpha << 24 | RING & 0x00FFFFFF;
            band(consumer, pose, camera, frame, along, along + RING_TALL, colour, colour, RING_PROUD);
        }
    }

    private static void band(VertexConsumer consumer, Matrix4f pose, Vec3 camera, Frame frame, double near, double far, int nearColour,
        int farColour, float proud) {
        Vec3 nearMiddle = frame.from().add(frame.way().scale(near));
        Vec3 farMiddle = frame.from().add(frame.way().scale(far));
        float nearWidth = frame.width(near) + proud;
        float farWidth = frame.width(far) + proud;
        for (int k = 0; k < SIDES; k++) {
            double a = 2 * Math.PI * k / SIDES;
            double b = 2 * Math.PI * (k + 1) / SIDES;
            Vec3[] corners = {ring(nearMiddle, frame, a, nearWidth), ring(nearMiddle, frame, b, nearWidth),
                ring(farMiddle, frame, b, farWidth), ring(farMiddle, frame, a, farWidth)};
            int[] colours = {nearColour, nearColour, farColour, farColour};
            quad(consumer, pose, camera, corners, colours, false);
            quad(consumer, pose, camera, corners, colours, true);
        }
    }

    private static void pool(VertexConsumer consumer, Matrix4f pose, Vec3 camera, Vec3 middle, float radius) {
        Frame flat = new Frame(middle, new Vec3(0, 1, 0), new Vector3f(1, 0, 0), new Vector3f(0, 0, 1), 0);
        for (int k = 0; k < SIDES; k++) {
            double a = 2 * Math.PI * k / SIDES;
            double b = 2 * Math.PI * (k + 1) / SIDES;
            Vec3[] corners = {middle, middle, ring(middle, flat, b, radius), ring(middle, flat, a, radius)};
            int[] colours = {POOL, POOL, POOL & 0x00FFFFFF, POOL & 0x00FFFFFF};
            quad(consumer, pose, camera, corners, colours, false);
            quad(consumer, pose, camera, corners, colours, true);
        }
    }

    private static Vec3 ring(Vec3 middle, Frame frame, double angle, float radius) {
        double cos = Math.cos(angle) * radius;
        double sin = Math.sin(angle) * radius;
        Vector3f one = frame.side();
        Vector3f other = frame.across();
        return middle.add(one.x * cos + other.x * sin, one.y * cos + other.y * sin, one.z * cos + other.z * sin);
    }

    private static void quad(VertexConsumer consumer, Matrix4f pose, Vec3 camera, Vec3[] corners, int[] colours, boolean backward) {
        for (int k = 0; k < corners.length; k++) {
            int at = backward ? corners.length - 1 - k : k;
            Vec3 corner = corners[at];
            Vec3 seen = corner.subtract(camera);
            consumer.addVertex(pose, (float) seen.x, (float) seen.y, (float) seen.z).setColor(colours[at]);
        }
    }

    private static final class Hum extends AbstractTickableSoundInstance {
        private final TractorBeamBlockEntity beam;

        Hum(TractorBeamBlockEntity beam) {
            super(SkylinersRegistry.TRACTOR_BEAM_HUM.get(), SoundSource.BLOCKS, RandomSource.create());
            this.beam = beam;
            Vec3 at = beam.lens();
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
            this.looping = true;
            this.delay = 0;
            this.volume = HUM_VOLUME;
            this.attenuation = SoundInstance.Attenuation.LINEAR;
        }

        @Override
        public void tick() {
            if (beam.isRemoved() || !beam.lit()) {
                stop();
            }
        }
    }
}
