package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.block.OrreryBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Vector3f;

public class OrreryRenderer implements BlockEntityRenderer<OrreryBlockEntity> {
    @Nullable
    public static Boolean skyNearest() {
        return OrreryDome.skyNearest();
    }

    private static final int VIEW_DISTANCE = 96;
    private static final double WIDEST_DOME = 24;
    private static final double DEEPEST_UNDER_SUN = 16;
    private static final float ROD_TOP = 0.4F;
    private static final float HOLE_MARGIN = 1.5F;

    @Override
    public void render(OrreryBlockEntity orrery, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = orrery.getLevel();
        if (level == null) {
            return;
        }
        Vector3f eye = Sight.eye(pose.last());
        OrreryDome known = OrreryDome.known(orrery);
        if (known != null && !known.holds(eye)) {
            return;
        }
        OrreryDome dome = OrreryDome.of(orrery, level);
        if (!dome.holds(eye) || !holeInView(dome, pose.last(), eye)) {
            return;
        }
        OrreryClock clock = OrreryClock.at(DrawingClock.gameTime(partialTick));
        float reach = reach(orrery, dome);
        OrreryNow now = reach >= OrreryBlockEntity.REACH_LEAST ? new OrreryNow(reach, clock) : null;
        float drop = (float) orrery.drop();
        PoseStack.Pose block = pose.last();
        pose.pushPose();
        pose.translate(OrreryDome.AXIS, OrreryDome.AXIS - drop, OrreryDome.AXIS);
        PoseStack.Pose sun = pose.last();
        VertexConsumer sheet = buffers.getBuffer(RenderType.entityCutoutNoCull(OrrerySheet.TEXTURE));
        if (now != null) {
            Vector3f fromSun = new Vector3f(eye).sub(OrreryDome.AXIS, OrreryDome.AXIS - drop, OrreryDome.AXIS);
            OrreryPlanets.solid(now, new OrreryBrush(sheet, sun), fromSun, clock);
            float cables = cableTop(dome, now, drop);
            float top = Math.max(drop + ROD_TOP, cables) / 2;
            if (Sight.ahead(sun, 0, top, 0, (float) Math.hypot(now.reach * OrreryBlockEntity.EXTENT, top))) {
                OrreryWorks.solid(now, new OrreryBrush(sheet, sun), clock, drop + ROD_TOP, cables);
            }
        }
        if (dome.shaped()) {
            planetarium(dome, level, buffers, sheet, block, clock);
        }
        float aroundSun = now == null ? 0 : Math.max(now.reach * (float) OrreryBlockEntity.EXTENT, OrreryPlanets.glowReach(now));
        if (now != null && Sight.ahead(sun, 0, 0, 0, aroundSun)) {
            VertexConsumer glow = buffers.getBuffer(RenderType.eyes(OrreryGlow.TEXTURE));
            OrreryPlanets.glow(now, new OrreryBrush(glow, sun), OrreryBrush.Facing.of(sun), clock);
            OrreryWorks.tracks(now, new OrreryBrush(glow, sun));
        }
        pose.popPose();
    }

    private static boolean holeInView(OrreryDome dome, PoseStack.Pose block, Vector3f eye) {
        if (!dome.shaped() || eye.y >= dome.floor()) {
            return true;
        }
        return Sight.ahead(block, OrreryDome.AXIS, dome.floor() + OrreryDome.AXIS, OrreryDome.AXIS, dome.oculus() + HOLE_MARGIN);
    }

    private static void planetarium(OrreryDome dome, Level level, MultiBufferSource buffers, VertexConsumer sheet, PoseStack.Pose block,
                                    OrreryClock clock) {
        boolean ring = OculusRing.fits(dome);
        if (ring) {
            OculusRing.draw(dome, new OrreryBrush(sheet, block));
        }
        PlanetariumShell.draw(dome, new OrreryBrush(buffers.getBuffer(RenderType.entityCutoutNoCull(PlanetariumShell.SKY)), block));
        OrreryBrush glow = new OrreryBrush(buffers.getBuffer(RenderType.eyes(OrreryGlow.TEXTURE)), block);
        PlanetariumShell.sparkles(dome, glow, OrreryBrush.Facing.of(block), clock);
        if (ring) {
            OculusRing.lamps(dome, glow, dome.autopilot(level), clock);
        }
    }

    private static float reach(OrreryBlockEntity orrery, OrreryDome dome) {
        if (!dome.shaped()) {
            return (float) orrery.reach();
        }
        int overSun = 1 - Mth.floor(orrery.drop());
        return (float) Math.min(orrery.reach(), OrreryBlockEntity.reachIn(dome.oculus(), dome.openAt(overSun)));
    }

    private static float cableTop(OrreryDome dome, OrreryNow now, float drop) {
        if (!dome.shaped()) {
            return drop + ROD_TOP;
        }
        float hoop = now.reach * (float) OrreryBlockEntity.EXTENT;
        return Math.max(now.sun, dome.heightWithin(hoop) - OrreryDome.AXIS + drop);
    }

    @Override
    public boolean shouldRenderOffScreen(OrreryBlockEntity orrery) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(OrreryBlockEntity orrery) {
        BlockPos at = orrery.getBlockPos();
        OrreryDome dome = OrreryDome.known(orrery);
        if (dome == null || !dome.shaped()) {
            return new AABB(at).inflate(WIDEST_DOME, 0, WIDEST_DOME).expandTowards(0, -orrery.drop() - DEEPEST_UNDER_SUN, 0);
        }
        return dome.box(at);
    }
}
