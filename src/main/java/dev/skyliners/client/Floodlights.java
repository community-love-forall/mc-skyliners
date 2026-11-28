package dev.skyliners.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.block.FloodlightBlockEntity;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.slf4j.Logger;

public final class Floodlights {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double SEEN = 384;
    private static final int MOST_LIGHTS = 8;
    private static final double LENS = 0.3;
    private static final double LENS_DROP = 0.32;
    private static final float SPREAD = (float) Math.toRadians(36);
    private static final double REACH = 192;
    private static final double PAST = 3;
    private static final float BRIGHTNESS = 1.3F;
    private static final float RED = 1.0F;
    private static final float GREEN = 0.94F;
    private static final float BLUE = 0.8F;
    private static final float GAIN = (float) Math.pow(PAST / (PAST - 1), 3);
    private static final float NIGHT_SKY = 0.2F;
    private static final float POOL = 0.35F;
    private static final double POOL_LIFT = 0.003;
    private static final double LIFTS_SHADOW = 64;
    private static final Map<FloodlightBlockEntity, Lit> LIT = new HashMap<>();
    private static final VeilLights.Buffers BUFFERS = new VeilLights.Buffers("floodlights");
    private static final Vector3d LENS_AT = new Vector3d();
    private static final Vector3d ACROSS = new Vector3d();
    private static final Vector3d OUT = new Vector3d();
    private static boolean failed;

    private Floodlights() {
    }

    private static final class Lit {
        final Object light = VeilLights.add(LENS, LENS, SPREAD);
        double before = Double.NaN;
        double now = Double.NaN;
        long lookedAt = Long.MIN_VALUE;
    }

    public record Pool(double x, double z, double radius, double lift) {
        public double liftAt(double atX, double atZ) {
            double off = Math.hypot(atX - x, atZ - z) / radius;
            return off >= 1 ? 0 : lift * (1 - off * off);
        }
    }

    public static List<Pool> pools(ClientLevel level, Vec3 camera) {
        List<Pool> pools = new ArrayList<>();
        for (FloodlightBlockEntity light : near(level, camera)) {
            SableClient.View seen = SableClient.view(lens(light), light.aim(), new Vec3(0, 1, 0), 1);
            Vec3 from = seen != null ? seen.eye() : lens(light);
            Vec3 ground = SearchlightBeams.ground(level, from, seen != null ? seen.forward() : light.aim(), REACH);
            if (ground != null) {
                double reach = ground.distanceTo(from);
                pools.add(new Pool(ground.x, ground.z, reach * POOL, Math.min(1, LIFTS_SHADOW / reach)));
            }
        }
        return pools;
    }

    public static void frame(RenderFrameEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !available() || !VeilLights.settled(minecraft)) {
            forget();
            return;
        }
        try {
            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            List<FloodlightBlockEntity> near = near(minecraft.level, minecraft.gameRenderer.getMainCamera().getPosition());
            Iterator<Map.Entry<FloodlightBlockEntity, Lit>> lit = LIT.entrySet().iterator();
            while (lit.hasNext()) {
                Map.Entry<FloodlightBlockEntity, Lit> light = lit.next();
                if (!near.contains(light.getKey())) {
                    VeilLights.remove(light.getValue().light);
                    lit.remove();
                }
            }
            for (FloodlightBlockEntity light : near) {
                shine(minecraft.level, light, LIT.computeIfAbsent(light, key -> new Lit()), partialTick);
            }
            BUFFERS.keep(!LIT.isEmpty(), Util.getMillis());
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LOGGER.error("The zeppelins' floodlights could not be drawn; their pools are drawn instead until the game is restarted", e);
            forget();
        }
    }

    public static void stage(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || level == null || available()) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(RenderType.lightning());
        Matrix4f pose = event.getPoseStack().last().pose();
        for (FloodlightBlockEntity light : near(level, camera)) {
            SableClient.View seen = SableClient.view(lens(light), light.aim(), new Vec3(0, 1, 0), partialTick);
            Vec3 from = seen != null ? seen.eye() : lens(light);
            Vec3 ground = SearchlightBeams.ground(level, from, seen != null ? seen.forward() : light.aim(), REACH);
            float share = seen == null ? night(level, partialTick) : 1;
            if (ground != null && share > 0) {
                Vec3 lifted = ground.add(0, ground.distanceTo(camera) * POOL_LIFT, 0);
                SearchlightBeams.pool(consumer, pose, camera, lifted, (float) ground.distanceTo(from) * POOL, share);
            }
        }
        buffers.endBatch(RenderType.lightning());
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        forget();
    }

    private static boolean available() {
        return VeilLights.USABLE && !failed && SkylinersClientConfig.FLOODLIGHT_LIGHT.get();
    }

    private static List<FloodlightBlockEntity> near(ClientLevel level, Vec3 camera) {
        record Near(FloodlightBlockEntity light, double distance) {
        }
        return FloodlightBlockEntity.loaded(level).stream()
            .filter(light -> !light.isRemoved() && light.lit())
            .map(light -> new Near(light, SableClient.toWorld(level, lens(light)).distanceTo(camera)))
            .filter(light -> light.distance() <= SEEN)
            .sorted(Comparator.comparingDouble(Near::distance))
            .limit(MOST_LIGHTS)
            .map(Near::light)
            .toList();
    }

    private static Vec3 lens(FloodlightBlockEntity light) {
        return Vec3.atCenterOf(light.getBlockPos()).add(0, -LENS_DROP, 0);
    }

    private static void shine(ClientLevel level, FloodlightBlockEntity light, Lit lit, float partialTick) {
        look(level, light, lit);
        double ground = Double.isNaN(lit.before) ? lit.now : Mth.lerp(partialTick, lit.before, lit.now);
        boolean lighting = !Double.isNaN(ground);
        Vec3 lens = lens(light);
        SableClient.Placing placing = SableClient.placing(lens, partialTick);
        float share = placing == null ? night(level, partialTick) : 1;
        VeilLights.shine(lit.light, lighting ? (float) (ground * PAST) : 1, RED, GREEN, BLUE, lighting ? BRIGHTNESS * GAIN * share : 0);
        Vec3 aim = light.aim();
        set(LENS_AT, lens);
        set(ACROSS, new Vec3(-aim.z, 0, aim.x).normalize());
        set(OUT, aim);
        if (placing != null) {
            placing.transform().transformPosition(LENS_AT);
            placing.turn().transform(ACROSS);
            placing.turn().transform(OUT);
        }
        VeilLights.place(lit.light, LENS_AT, ACROSS, OUT);
    }

    private static float night(ClientLevel level, float partialTick) {
        if (level.dimensionType().hasFixedTime()) {
            return 1;
        }
        return Mth.clamp((1 - level.getSkyDarken(partialTick)) / (1 - NIGHT_SKY), 0, 1);
    }

    private static void look(ClientLevel level, FloodlightBlockEntity light, Lit lit) {
        long tick = level.getGameTime();
        if (lit.lookedAt == tick) {
            return;
        }
        SableClient.View seen = SableClient.view(lens(light), light.aim(), new Vec3(0, 1, 0), 1);
        Vec3 from = seen != null ? seen.eye() : lens(light);
        Vec3 ground = SearchlightBeams.ground(level, from, seen != null ? seen.forward() : light.aim(), REACH);
        lit.before = lit.lookedAt == tick - 1 ? lit.now : Double.NaN;
        lit.now = ground == null ? Double.NaN : ground.distanceTo(from);
        lit.lookedAt = tick;
    }

    private static void forget() {
        if (LIT.isEmpty() && !BUFFERS.held()) {
            return;
        }
        try {
            LIT.values().forEach(lit -> VeilLights.remove(lit.light));
            BUFFERS.release();
        } catch (RuntimeException | LinkageError e) {
            if (!failed) {
                failed = true;
                LOGGER.error("The zeppelins' floodlights could not be let go; their pools are drawn instead until the game is restarted", e);
            }
        } finally {
            LIT.clear();
        }
    }

    private static Vector3d set(Vector3d into, Vec3 vector) {
        return into.set(vector.x, vector.y, vector.z);
    }
}
