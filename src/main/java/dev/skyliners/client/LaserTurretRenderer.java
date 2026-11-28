package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.block.LaserTurretBlock;
import dev.skyliners.block.LaserTurretBlockEntity;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

public class LaserTurretRenderer implements BlockEntityRenderer<LaserTurretBlockEntity> {
    private static final int VIEW_DISTANCE = 128;
    private static final float PIVOT_HEIGHT = 11 / 16F;
    private static final double TIP = 13 / 16D;
    private static final double MOST_DOWN = 80;
    private static final double MOST_UP = 15;
    private static final double TOP_SPEED = 180;
    private static final double SETTLE = 0.15;
    private static final double HOLD_TICKS = 20;
    private static final double LONGEST_FRAME = 0.25;
    private static final float REACH = 1.5F;

    private final BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
    private final Map<LaserTurretBlockEntity, Aim> aims = new WeakHashMap<>();

    private static final class Aim {
        final Turn swing = new Turn();
        final Turn tilt = new Turn();
        double swingTo;
        double tiltTo;
        @Nullable
        LaserBolts.Bolt newest;
        double firedAt = Double.NEGATIVE_INFINITY;
        double drawnAt = Double.NaN;
    }

    private static final class Turn {
        double angle;
        double speed;
    }

    @Override
    public void render(LaserTurretBlockEntity turret, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        Level level = turret.getLevel();
        float out = turret.deployed(partialTick);
        if (level == null || out <= 0) {
            return;
        }
        BlockState state = turret.getBlockState();
        Direction nose = state.getValue(LaserTurretBlock.FACING);
        Vec3 pivot = Vec3.atLowerCornerOf(turret.getBlockPos()).add(0.5, PIVOT_HEIGHT - out, 0.5);
        SableClient.Placing placing = SableClient.placing(pivot, partialTick);
        Aim aim = aims.computeIfAbsent(turret, ignored -> new Aim());
        double now = DrawingClock.ticks(partialTick);
        Vec3 muzzle = LaserBolts.inWorld(placing, LaserTurretBlockEntity.muzzle(turret.getBlockPos(), nose));
        List<LaserBolts.Bolt> fired = LaserBolts.none() ? List.of() : LaserBolts.from(muzzle, velocity(turret));
        take(aim, fired, nose, LaserBolts.inWorld(placing, pivot), placing, now);
        turn(aim, turret.armed() && now - aim.firedAt < HOLD_TICKS, now);
        LaserBolts.drawFrom(fired, pivot.add(barrel(nose, aim).scale(TIP)));
        if (!Sight.ahead(pose.last(), 0.5F, PIVOT_HEIGHT - out, 0.5F, REACH)) {
            return;
        }
        int light = LevelRenderer.getLightColor(level, turret.getBlockPos().below());
        pose.pushPose();
        pose.translate(0, -out, 0);
        pose.rotateAround(Axis.YP.rotationDegrees((float) aim.swing.angle), 0.5F, PIVOT_HEIGHT, 0.5F);
        part(state, LaserTurretBlock.Part.HEAD, pose, buffers, light);
        Quaternionf tilt = new Quaternionf().rotationAxis((float) Math.toRadians(aim.tilt.angle), -nose.getStepZ(), 0, nose.getStepX());
        pose.rotateAround(tilt, 0.5F, PIVOT_HEIGHT, 0.5F);
        part(state, LaserTurretBlock.Part.BARREL, pose, buffers, light);
        pose.popPose();
    }

    private void part(BlockState state, LaserTurretBlock.Part part, PoseStack pose, MultiBufferSource buffers, int light) {
        blocks.renderSingleBlock(state.setValue(LaserTurretBlock.PART, part), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
    }

    private static Vec3 velocity(LaserTurretBlockEntity turret) {
        SableClient.Ride ride = SableClient.ride(turret);
        return ride == null ? Vec3.ZERO : new Vec3(ride.velocity().x, ride.velocity().y, ride.velocity().z);
    }

    private static void take(Aim aim, List<LaserBolts.Bolt> fired, Direction nose, Vec3 pivot, @Nullable SableClient.Placing placing, double now) {
        if (fired.isEmpty() || fired.getLast() == aim.newest) {
            return;
        }
        aim.newest = fired.getLast();
        aim.firedAt = now;
        Vec3 way = amongBlocks(placing, aim.newest.to().subtract(pivot));
        double ahead = way.x * nose.getStepX() + way.z * nose.getStepZ();
        double left = way.x * nose.getStepZ() - way.z * nose.getStepX();
        aim.swingTo = Math.toDegrees(Math.atan2(left, ahead));
        aim.tiltTo = Mth.clamp(Math.toDegrees(Math.atan2(way.y, Math.hypot(ahead, left))), -MOST_DOWN, MOST_UP);
    }

    private static Vec3 amongBlocks(@Nullable SableClient.Placing placing, Vec3 way) {
        if (placing == null) {
            return way;
        }
        Vector3d turned = new Quaterniond(placing.turn()).conjugate().transform(new Vector3d(way.x, way.y, way.z));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    private static void turn(Aim aim, boolean firing, double now) {
        double seconds = Double.isNaN(aim.drawnAt) ? 0 : Mth.clamp((now - aim.drawnAt) / SharedConstants.TICKS_PER_SECOND, 0, LONGEST_FRAME);
        aim.drawnAt = now;
        if (seconds > 0) {
            ease(aim.swing, aim.swing.angle + Mth.wrapDegrees((firing ? aim.swingTo : 0) - aim.swing.angle), seconds);
            aim.swing.angle = Mth.wrapDegrees(aim.swing.angle);
            ease(aim.tilt, firing ? aim.tiltTo : 0, seconds);
        }
    }

    private static void ease(Turn turn, double to, double seconds) {
        double stiffness = 2 / SETTLE;
        double x = stiffness * seconds;
        double decay = 1 / (1 + x + 0.48 * x * x + 0.235 * x * x * x);
        double off = Mth.clamp(turn.angle - to, -TOP_SPEED * SETTLE, TOP_SPEED * SETTLE);
        double pull = (turn.speed + stiffness * off) * seconds;
        double before = turn.angle;
        turn.speed = (turn.speed - stiffness * pull) * decay;
        turn.angle = turn.angle - off + (off + pull) * decay;
        if ((to > before) == (turn.angle > to)) {
            turn.angle = to;
            turn.speed = 0;
        }
    }

    private static Vec3 barrel(Direction nose, Aim aim) {
        double tilt = Math.toRadians(aim.tilt.angle);
        Vec3 swung = new Vec3(nose.getStepX(), 0, nose.getStepZ()).yRot((float) Math.toRadians(aim.swing.angle));
        return swung.scale(Math.cos(tilt)).add(0, Math.sin(tilt), 0);
    }

    @Override
    public boolean shouldRenderOffScreen(LaserTurretBlockEntity turret) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(LaserTurretBlockEntity turret) {
        return new AABB(turret.getBlockPos()).expandTowards(0, -1, 0).inflate(0.5);
    }
}
