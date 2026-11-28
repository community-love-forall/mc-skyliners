package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.FreighterLayout;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.FreighterFlight;
import dev.skyliners.block.AutopilotBlock;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;

public final class FreighterEngineGlow {
    private static final ResourceLocation GLOW = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/misc/exhaust_glow.png");
    private static final double SEEN = 320;
    private static final double IDLE = 0.45;
    private static final double MAINS_FULL = 0.5;
    private static final double EASE_TICKS = 12;
    private static final double LONGEST_STEP = 5;
    private static final float CORE_IDLE = 1.8F;
    private static final float CORE_FULL = 3.4F;
    private static final float HALO_IDLE = 4.5F;
    private static final float HALO_FULL = 10F;
    private static final double NEAREST = 1;
    private static final float SHIMMER = 0.08F;
    private static final double SHIMMER_SPEED = 1.3;
    private static final double SHIMMER_APART = 2.1;
    private static final double OUT = 0.02;
    private static final float[] CORE = {0.85F, 0.95F, 1.0F};
    private static final float[] HALO = {0.3F, 0.6F, 1.0F};
    private static final List<Vec3> NOZZLES = FreighterLayout.mainNozzles();
    private static final double REACH = NOZZLES.stream().mapToDouble(nozzle -> nozzle.distanceTo(NOZZLES.get(NOZZLES.size() / 2))).max()
        .orElse(0) + HALO_FULL / 2;
    private static final Map<AutopilotBlockEntity, Shown> SHOWN = new WeakHashMap<>();

    private FreighterEngineGlow() {
    }

    private static final class Shown {
        double brightness;
        double drawnAt = Double.NaN;
    }

    public static void stage(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || level == null || !SkylinersConfig.FREIGHTER_ENGINE_GLOW.get()) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = DrawingClock.ticks(partialTick);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(RenderType.eyes(GLOW));
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        for (AutopilotBlockEntity autopilot : AutopilotBlockEntity.loaded(level)) {
            if (autopilot.craft() == Craft.FREIGHTER && autopilot.built()) {
                glow(consumer, pose, event.getFrustum(), autopilot, camera, now, partialTick);
            }
        }
        pose.popPose();
        buffers.endBatch(RenderType.eyes(GLOW));
    }

    private static void glow(VertexConsumer consumer, PoseStack pose, Frustum frustum, AutopilotBlockEntity autopilot, Vec3 camera, double now,
                             float partialTick) {
        float brightness = (float) brightness(SHOWN.computeIfAbsent(autopilot, ignored -> new Shown()), autopilot, now);
        Vec3 middle = FreighterFlight.middleOf(autopilot);
        if (brightness <= 0 || middle == null) {
            return;
        }
        Direction nose = autopilot.getBlockState().getValue(AutopilotBlock.FACING);
        SableClient.Placing placing = SableClient.placing(middle, partialTick);
        Vec3 stern = LaserBolts.inWorld(placing, aboard(middle, nose, NOZZLES.get(NOZZLES.size() / 2)));
        if (stern.distanceTo(camera) > SEEN || frustum != null && !frustum.isVisible(new AABB(stern, stern).inflate(REACH))) {
            return;
        }
        Quaternionf facingCamera = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        for (int i = 0; i < NOZZLES.size(); i++) {
            float shimmer = 1 + SHIMMER * (float) Math.sin((now * SHIMMER_SPEED + i * SHIMMER_APART) % (2 * Math.PI));
            float shown = brightness * shimmer;
            float throttle = (float) Mth.clamp((brightness - IDLE) / (1 - IDLE), 0, 1);
            float halo = Mth.lerp(throttle, HALO_IDLE, HALO_FULL);
            Vec3 at = toward(LaserBolts.inWorld(placing, aboard(middle, nose, NOZZLES.get(i))), camera, halo / 2);
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.mulPose(facingCamera);
            flare(consumer, pose.last(), halo, HALO, shown);
            flare(consumer, pose.last(), Mth.lerp(throttle, CORE_IDLE, CORE_FULL), CORE, shown);
            pose.popPose();
        }
    }

    private static double brightness(Shown shown, AutopilotBlockEntity autopilot, double now) {
        float lift = FreighterFlight.liftOf(autopilot);
        float mains = FreighterFlight.mainsOf(autopilot);
        double wanted = lift <= 0 && mains <= 0 ? 0 : IDLE + (1 - IDLE) * Mth.clamp(mains / MAINS_FULL, 0, 1);
        double step = Double.isNaN(shown.drawnAt) ? LONGEST_STEP : Mth.clamp(now - shown.drawnAt, 0, LONGEST_STEP);
        shown.drawnAt = now;
        shown.brightness += (wanted - shown.brightness) * Math.min(1, step / EASE_TICKS);
        if (wanted == 0 && shown.brightness < OUT) {
            shown.brightness = 0;
        }
        return shown.brightness;
    }

    private static Vec3 toward(Vec3 point, Vec3 camera, double by) {
        Vec3 way = camera.subtract(point);
        double distance = way.length();
        return distance <= NEAREST ? point : point.add(way.scale(Math.min(by, distance - NEAREST) / distance));
    }

    private static Vec3 aboard(Vec3 middle, Direction nose, Vec3 offset) {
        Vec3 right = Vec3.atLowerCornerOf(nose.getClockWise().getNormal()).scale(offset.x);
        Vec3 astern = Vec3.atLowerCornerOf(nose.getOpposite().getNormal()).scale(offset.z);
        return middle.add(right).add(astern).add(0, offset.y, 0);
    }

    private static void flare(VertexConsumer consumer, PoseStack.Pose pose, float size, float[] colour, float brightness) {
        float half = size / 2;
        float red = colour[0] * brightness;
        float green = colour[1] * brightness;
        float blue = colour[2] * brightness;
        vertex(consumer, pose, -half, -half, 0, 1, red, green, blue);
        vertex(consumer, pose, half, -half, 1, 1, red, green, blue);
        vertex(consumer, pose, half, half, 1, 0, red, green, blue);
        vertex(consumer, pose, -half, half, 0, 0, red, green, blue);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float u, float v, float red, float green, float blue) {
        consumer.addVertex(pose, x, y, 0).setColor(red, green, blue, 1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 0, 1);
    }
}
