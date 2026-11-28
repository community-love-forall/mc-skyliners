package dev.skyliners.client;

import com.mojang.logging.LogUtils;
import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.block.DiscoBallBlock;
import dev.skyliners.block.DiscoBallBlockEntity;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Vector3d;
import org.slf4j.Logger;

public final class DiscoLights {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double REACH = 24;
    private static final int MOST_BALLS = 2;
    private static final long GONE_AFTER = 2;
    private static final Spot[] SPOTS = {
        spot(0, -20), spot(30, 10), spot(60, -45), spot(90, 30), spot(120, -5), spot(150, -65),
        spot(180, 20), spot(210, -30), spot(240, 0), spot(270, -50), spot(300, 35), spot(330, -15),
    };
    private static final float SPREAD = (float) Math.toRadians(10);
    private static final double MIRROR = 0.03;
    private static final double THROW = 9;
    private static final double BEYOND = 2.5;
    private static final float BRIGHTNESS = 1.4F;
    private static final double MOST_GAIN = 20;
    private static final float RAINBOW_TICKS = 160;
    private static final float HUE_STEP = 5 / 12F;
    private static final Map<DiscoBallBlockEntity, Long> TICKED = new WeakHashMap<>();
    private static final Map<DiscoBallBlockEntity, Lit> LIT = new HashMap<>();
    private static final VeilLights.Buffers BUFFERS = new VeilLights.Buffers("disco_lights");
    private static final Vector3d MIRROR_AT = new Vector3d();
    private static final Vector3d ACROSS = new Vector3d();
    private static final Vector3d OUT = new Vector3d();
    private static boolean failed;

    private DiscoLights() {
    }

    private record Spot(float round, float up) {
    }

    private static final class Lit {
        final Object[] lights = new Object[SPOTS.length];
        final double[] before = new double[SPOTS.length];
        final double[] now = new double[SPOTS.length];
        long lookedAt = Long.MIN_VALUE;
    }

    private static Spot spot(float round, float up) {
        return new Spot((float) Math.toRadians(round), (float) Math.toRadians(up));
    }

    public static void tick(DiscoBallBlockEntity ball) {
        if (ball.getLevel() != null) {
            TICKED.put(ball, ball.getLevel().getGameTime());
        }
    }

    public static void frame(RenderFrameEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !available() || !VeilLights.settled(minecraft)) {
            forget();
            return;
        }
        try {
            float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
            List<DiscoBallBlockEntity> near = near(minecraft.level, minecraft.gameRenderer.getMainCamera().getPosition(), partialTick);
            Iterator<Map.Entry<DiscoBallBlockEntity, Lit>> lit = LIT.entrySet().iterator();
            while (lit.hasNext()) {
                Map.Entry<DiscoBallBlockEntity, Lit> ball = lit.next();
                if (!near.contains(ball.getKey())) {
                    remove(ball.getValue());
                    lit.remove();
                }
            }
            for (DiscoBallBlockEntity ball : near) {
                shine(minecraft.level, ball, LIT.computeIfAbsent(ball, key -> add()), partialTick);
            }
            BUFFERS.keep(!LIT.isEmpty(), Util.getMillis());
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LOGGER.error("The disco balls' coloured spots could not be drawn; they stay off until the game is restarted", e);
            forget();
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        forget();
        TICKED.clear();
    }

    static int colour(int spot, float ticks) {
        return Mth.hsvToRgb(Mth.frac(spot * HUE_STEP + ticks / RAINBOW_TICKS), 1, 1);
    }

    private static boolean available() {
        return VeilLights.USABLE && !failed && SkylinersClientConfig.DISCO_LIGHTS.get();
    }

    private static List<DiscoBallBlockEntity> near(Level level, Vec3 camera, float partialTick) {
        record Near(DiscoBallBlockEntity ball, double distance) {
        }
        long now = level.getGameTime();
        return TICKED.entrySet().stream()
            .filter(ticked -> now - ticked.getValue() <= GONE_AFTER)
            .map(Map.Entry::getKey)
            .filter(ball -> ball.getLevel() == level && !ball.isRemoved() && ball.power(partialTick) > 0)
            .map(ball -> new Near(ball, SableClient.toWorld(level, ball.middle()).distanceTo(camera)))
            .filter(ball -> ball.distance() <= REACH)
            .sorted(Comparator.comparingDouble(Near::distance))
            .limit(MOST_BALLS)
            .map(Near::ball)
            .toList();
    }

    private static Lit add() {
        Lit lit = new Lit();
        for (int i = 0; i < SPOTS.length; i++) {
            lit.lights[i] = VeilLights.add(MIRROR, MIRROR, SPREAD);
        }
        return lit;
    }

    private static void remove(Lit lit) {
        for (Object light : lit.lights) {
            VeilLights.remove(light);
        }
    }

    private static void shine(Level level, DiscoBallBlockEntity ball, Lit lit, float partialTick) {
        Vec3 middle = ball.middle();
        look(level, ball, lit, middle);
        SableClient.Placing placing = SableClient.placing(middle, partialTick);
        float turned = ball.turned(partialTick);
        float power = ball.power(partialTick);
        float ticks = (float) DrawingClock.ticks(partialTick);
        for (int i = 0; i < SPOTS.length; i++) {
            Vec3 out = out(SPOTS[i], turned);
            double reach = Mth.lerp(partialTick, lit.before[i], lit.now[i]) + BEYOND;
            double gain = Math.min(MOST_GAIN, Math.pow(reach / BEYOND, 3));
            int colour = colour(i, ticks);
            VeilLights.shine(lit.lights[i], (float) reach, (colour >> 16 & 0xFF) / 255F, (colour >> 8 & 0xFF) / 255F, (colour & 0xFF) / 255F,
                (float) (BRIGHTNESS * gain * power));
            set(MIRROR_AT, middle.add(out.scale(DiscoBallBlock.RADIUS)));
            set(ACROSS, new Vec3(-out.z, 0, out.x).normalize());
            set(OUT, out);
            if (placing != null) {
                placing.transform().transformPosition(MIRROR_AT);
                placing.turn().transform(ACROSS);
                placing.turn().transform(OUT);
            }
            VeilLights.place(lit.lights[i], MIRROR_AT, ACROSS, OUT);
        }
    }

    private static void look(Level level, DiscoBallBlockEntity ball, Lit lit, Vec3 middle) {
        long tick = level.getGameTime();
        if (lit.lookedAt == tick) {
            return;
        }
        boolean next = lit.lookedAt == tick - 1;
        float before = ball.turned(0);
        float now = ball.turned(1);
        for (int i = 0; i < SPOTS.length; i++) {
            lit.before[i] = next ? lit.now[i] : falls(level, ball.getBlockPos(), middle, out(SPOTS[i], before));
            lit.now[i] = falls(level, ball.getBlockPos(), middle, out(SPOTS[i], now));
        }
        lit.lookedAt = tick;
    }

    private static Vec3 out(Spot spot, float turned) {
        float round = spot.round() + turned;
        float level = Mth.cos(spot.up());
        return new Vec3(level * Mth.sin(round), Mth.sin(spot.up()), level * Mth.cos(round));
    }

    private static double falls(Level level, BlockPos own, Vec3 middle, Vec3 out) {
        double leave = Double.MAX_VALUE;
        for (Direction.Axis axis : Direction.Axis.values()) {
            double way = out.get(axis);
            if (Math.abs(way) > Mth.EPSILON) {
                int face = own.get(axis) + (way > 0 ? 1 : 0);
                leave = Math.min(leave, (face - middle.get(axis)) / way);
            }
        }
        Vec3 end = middle.add(out.scale(DiscoBallBlock.RADIUS + THROW));
        BlockHitResult hit = level.clip(new ClipContext(middle.add(out.scale(leave)), end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE,
            CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? THROW : hit.getLocation().distanceTo(middle) - DiscoBallBlock.RADIUS;
    }

    private static void forget() {
        if (LIT.isEmpty() && !BUFFERS.held()) {
            return;
        }
        try {
            LIT.values().forEach(DiscoLights::remove);
            BUFFERS.release();
        } catch (RuntimeException | LinkageError e) {
            if (!failed) {
                failed = true;
                LOGGER.error("The disco balls' coloured spots could not be let go; they stay off until the game is restarted", e);
            }
        } finally {
            LIT.clear();
        }
    }

    private static Vector3d set(Vector3d into, Vec3 vector) {
        return into.set(vector.x, vector.y, vector.z);
    }
}
