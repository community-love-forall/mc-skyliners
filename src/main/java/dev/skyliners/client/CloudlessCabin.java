package dev.skyliners.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import dev.skyliners.Aboard;
import dev.skyliners.SkylinersClientConfig;
import java.util.List;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class CloudlessCabin {
    private static final long LOOK_EVERY = 50;
    static final double CLOUD_DEPTH = 4.5;
    private static final double CLOUD_MARGIN = 2;
    private static final double STANDING_REACH = 48;
    private static final double REACH = 64;
    private static final List<Vec3> UP_AND_OUT = IntStream.range(0, 8)
        .mapToObj(CloudlessCabin::upAndOut)
        .toList();

    private static boolean shutIn;
    private static long lookDue;
    @Nullable
    private static CloudStatus held;

    private CloudlessCabin() {
    }

    private static Vec3 upAndOut(int point) {
        double bearing = Math.toRadians(point * 45.0);
        return new Vec3(Math.cos(bearing), 1, Math.sin(bearing)).normalize().scale(REACH);
    }

    public static void stage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            if (held == null && hidden(event)) {
                hold(event);
            }
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_WEATHER || stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            release();
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        release();
        shutIn = false;
    }

    private static boolean hidden(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Camera camera = event.getCamera();
        if (level == null || minecraft.options.getCloudsType() == CloudStatus.OFF) {
            return false;
        }
        if (SpaceSky.cloudsGone(camera)) {
            return true;
        }
        if (camera != minecraft.gameRenderer.getMainCamera() || !SkylinersClientConfig.CLOUDLESS_CABIN.get()) {
            return false;
        }
        float clouds = level.effects().getCloudHeight();
        if (Float.isNaN(clouds)) {
            return false;
        }
        long now = Util.getMillis();
        if (now - lookDue >= 0) {
            lookDue = now + LOOK_EVERY;
            shutIn = shutIn(level, camera.getPosition(), clouds, event.getPartialTick().getGameTimeDeltaPartialTick(false));
        }
        return shutIn;
    }

    private static boolean shutIn(ClientLevel level, Vec3 camera, float cloudHeight, float partialTick) {
        double bottom = cloudHeight - CLOUD_MARGIN;
        double top = cloudHeight + CLOUD_DEPTH + CLOUD_MARGIN;
        if (camera.y + STANDING_REACH >= bottom && camera.y - STANDING_REACH <= top && inside(level, camera)) {
            return true;
        }
        for (SableClient.Around airliner : SableClient.around(level, camera, partialTick)) {
            if (airliner.top() >= bottom && airliner.bottom() <= top && inside(level, airliner.point())) {
                return true;
            }
        }
        return false;
    }

    private static boolean inside(BlockGetter level, Vec3 point) {
        if (!Aboard.insideHull(level, BlockPos.containing(point))) {
            return false;
        }
        for (Vec3 way : UP_AND_OUT) {
            boolean covered = BlockGetter.traverseBlocks(point, point.add(way), level,
                (blocks, pos) -> blocks.getBlockState(pos).is(Aboard.AIRFRAME) ? Boolean.TRUE : null, blocks -> Boolean.FALSE);
            if (!covered) {
                return false;
            }
        }
        return true;
    }

    private static void hold(RenderLevelStageEvent event) {
        OptionInstance<CloudStatus> clouds = Minecraft.getInstance().options.cloudStatus();
        held = clouds.value;
        clouds.value = CloudStatus.OFF;
        RenderTarget target = event.getLevelRenderer().getCloudsTarget();
        if (target != null) {
            int bound = GlStateManager.getBoundFramebuffer();
            target.clear(Minecraft.ON_OSX);
            GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, bound);
        }
    }

    private static void release() {
        if (held == null) {
            return;
        }
        OptionInstance<CloudStatus> clouds = Minecraft.getInstance().options.cloudStatus();
        if (clouds.value == CloudStatus.OFF) {
            clouds.value = held;
        }
        held = null;
    }
}
