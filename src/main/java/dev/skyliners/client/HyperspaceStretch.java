package dev.skyliners.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.skyliners.autopilot.HyperspaceWake;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

public final class HyperspaceStretch {
    private static final int STRETCH_TICKS = 16;
    private static final int SOONEST_GONE = 1;
    private static final double LONGEST = 6;
    private static final double SHARPNESS = 3;
    private static final int SNAP_TICKS = 8;
    private static final int HELD_TICKS = 10;
    private static final int LOOKED_FOR_TICKS = 20;
    private static final double FURTHEST_STEP = 32;
    private static final double THERE_WITHIN = 16;
    private static final float[] WHITEST = {2.2F, 2.4F, 3.0F};
    private static final float NUDGE_FACTOR = -1.0F;
    private static final float NUDGE_UNITS = -10.0F;
    private static final List<RenderType> LAYERS = List.of(RenderType.solid(), RenderType.cutoutMipped(), RenderType.cutout(), RenderType.translucent());

    private static final List<Stretch> STRETCHES = new ArrayList<>();
    private static WeakReference<ClientLevel> shownIn = new WeakReference<>(null);
    private static int jumps;
    private static double longestGoing;
    private static int goingFrames;
    private static double longestComing;
    private static int comingFrames;

    private static final class Stretch {
        private final HyperspaceWake told;
        private final long began;
        @Nullable
        private Vec3 lastMiddle;
        private double cameAt = Double.NaN;
        private boolean over;

        private Stretch(HyperspaceWake told, long began) {
            this.told = told;
            this.began = began;
        }

        private boolean going() {
            return told.stage() == HyperspaceWake.Stage.GATHER;
        }

        private int lasts() {
            return going() ? told.ticks() + SOONEST_GONE + HELD_TICKS : HyperspaceWakes.SHOWN_LATER + LOOKED_FOR_TICKS + SNAP_TICKS;
        }
    }

    private HyperspaceStretch() {
    }

    static void seen(ClientLevel level, HyperspaceWake wake) {
        if (wake.stage() != HyperspaceWake.Stage.GATHER && wake.stage() != HyperspaceWake.Stage.ARRIVE) {
            return;
        }
        if (level != shownIn.get()) {
            STRETCHES.clear();
            shownIn = new WeakReference<>(level);
        }
        if (wake.stage() == HyperspaceWake.Stage.GATHER) {
            jumps++;
            longestGoing = 1;
            goingFrames = 0;
            longestComing = 1;
            comingFrames = 0;
        }
        STRETCHES.add(new Stretch(wake, DrawingClock.wholeTicks()));
    }

    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level != shownIn.get()) {
            STRETCHES.clear();
            return;
        }
        long now = DrawingClock.wholeTicks();
        STRETCHES.removeIf(stretch -> stretch.over || now - stretch.began > stretch.lasts());
    }

    public static void stage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || STRETCHES.isEmpty()) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double now = DrawingClock.ticks(partialTick);
        for (Stretch stretch : STRETCHES) {
            draw(event, stretch, now, partialTick);
        }
    }

    public static HyperspaceWake.Stretched stretched() {
        return jumps > 0 ? new HyperspaceWake.Stretched(jumps, longestGoing, goingFrames, longestComing, comingFrames) : null;
    }

    private static void draw(RenderLevelStageEvent event, Stretch stretch, double now, float partialTick) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || SableClient.rides(player, stretch.told.aboard())) {
            return;
        }
        Vec3 ahead = stretch.told.ahead().normalize();
        SableClient.Ends ends = stretch.over ? null : SableClient.ends(stretch.told.aboard(), ahead, partialTick);
        if (ends == null) {
            return;
        }
        boolean going = stretch.going();
        double length = going ? goingLength(stretch, ends, now) : comingLength(stretch, ends, now);
        if (length > 1 && drawStretched(event, stretch.told.aboard(), going ? ends.back() : ends.front(), ahead, length)) {
            drawnAt(going, length);
        }
    }

    private static double goingLength(Stretch stretch, SableClient.Ends ends, double now) {
        Vec3 last = stretch.lastMiddle;
        stretch.lastMiddle = ends.middle();
        if (last != null && last.distanceToSqr(ends.middle()) > FURTHEST_STEP * FURTHEST_STEP) {
            stretch.over = true;
            return 1;
        }
        double goneAt = stretch.told.ticks() + SOONEST_GONE;
        double share = Mth.clamp((now - stretch.began - goneAt) / STRETCH_TICKS + 1, 0, 1);
        return 1 + (LONGEST - 1) * Math.pow(share, SHARPNESS);
    }

    private static double comingLength(Stretch stretch, SableClient.Ends ends, double now) {
        if (Double.isNaN(stretch.cameAt)) {
            double within = stretch.told.reach() + THERE_WITHIN;
            if (ends.middle().distanceToSqr(stretch.told.at()) > within * within) {
                return 1;
            }
            stretch.cameAt = now;
        }
        double share = (now - stretch.cameAt) / SNAP_TICKS;
        if (share >= 1) {
            stretch.over = true;
            return 1;
        }
        return 1 + (LONGEST - 1) * Math.pow(1 - share, SHARPNESS);
    }

    private static boolean drawStretched(RenderLevelStageEvent event, Vec3 aboard, Vec3 holding, Vec3 way, double length) {
        Vec3 camera = event.getCamera().getPosition();
        Matrix4f modelView = new Matrix4f(event.getModelViewMatrix()).mul(stretching(holding.subtract(camera), way, (float) length));
        float white = (float) ((length - 1) / (LONGEST - 1));
        RenderSystem.setShaderColor(Mth.lerp(white, 1, WHITEST[0]), Mth.lerp(white, 1, WHITEST[1]), Mth.lerp(white, 1, WHITEST[2]), 1);
        boolean drawn = false;
        for (RenderType layer : LAYERS) {
            drawn |= drawLayer(layer, aboard, modelView, event.getProjectionMatrix(), camera);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        return drawn;
    }

    private static boolean drawLayer(RenderType layer, Vec3 aboard, Matrix4f modelView, Matrix4f projection, Vec3 camera) {
        layer.setupRenderState();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(NUDGE_FACTOR, NUDGE_UNITS);
        ShaderInstance shader = RenderSystem.getShader();
        boolean drawn = false;
        if (shader != null) {
            shader.setDefaultUniforms(VertexFormat.Mode.QUADS, modelView, projection, Minecraft.getInstance().getWindow());
            shader.apply();
            drawn = SableClient.drawBlocks(aboard, layer, shader, modelView, camera);
            shader.clear();
        }
        RenderSystem.polygonOffset(0, 0);
        RenderSystem.disablePolygonOffset();
        VertexBuffer.unbind();
        layer.clearRenderState();
        return drawn;
    }

    private static Matrix4f stretching(Vec3 holding, Vec3 way, float times) {
        float more = times - 1;
        float x = (float) way.x;
        float y = (float) way.y;
        float z = (float) way.z;
        Matrix4f along = new Matrix4f(
            1 + more * x * x, more * x * y, more * x * z, 0,
            more * y * x, 1 + more * y * y, more * y * z, 0,
            more * z * x, more * z * y, 1 + more * z * z, 0,
            0, 0, 0, 1);
        return new Matrix4f().translation((float) holding.x, (float) holding.y, (float) holding.z).mul(along)
            .translate((float) -holding.x, (float) -holding.y, (float) -holding.z);
    }

    private static void drawnAt(boolean going, double length) {
        if (going) {
            longestGoing = Math.max(longestGoing, length);
            goingFrames++;
        } else {
            longestComing = Math.max(longestComing, length);
            comingFrames++;
        }
    }
}
