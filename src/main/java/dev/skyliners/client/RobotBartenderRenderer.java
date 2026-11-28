package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.RobotBartenderBlock;
import dev.skyliners.block.RobotBartenderBlockEntity;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class RobotBartenderRenderer implements BlockEntityRenderer<RobotBartenderBlockEntity> {
    private static final float NECK_X = 8;
    private static final float NECK_Y = 24;
    private static final float NECK_Z = 7;
    private static final float LEFT_SHOULDER_X = 3.5F;
    private static final float RIGHT_SHOULDER_X = 12.5F;
    private static final float SHOULDER_Y = 21.5F;
    private static final float ARM_Z = 7;
    private static final float ELBOW_Y = 16.5F;
    private static final float HAND_Y = 16.5F;
    private static final float HAND_Z = 1;
    private static final float MOST_TURN = 70;
    private static final float MOST_TILT = 25;
    private static final float WATCH_GLASS = -22;
    private static final double LOOK_RANGE = 6;
    private static final float WHIRR_TURN = 20;
    private static final float WHIRR_VOLUME = 0.6F;
    private static final int WHIRR_APART = 40;
    private static final int BLINK_PERIOD = 90;
    private static final int BLINK_TICKS = 3;
    private static final int DOUBLE_BLINK_EVERY = 3;
    private static final int BEAT_MASK = 0xFF;
    private static final float POLISH_CIRCLE = 6;
    private static final float POLISH_SPEED = 0.35F;
    private static final float SHAKE_RAISE = 10;
    private static final float SHAKE_BEND = 14;
    private static final float SHAKE_SPEED = 1.9F;
    private static final float SHAKER_LEAN = 50;
    private static final float POUR_ROLL = 100;
    private static final float SHAKING = 5;
    private static final float SHAKEN = 30;
    private static final float POURING = 36;
    private static final float FILLED = 40;
    private static final float POURED = 44;
    private static final float SET_DOWN = 52;
    private static final float LET_GO = 56;
    private static final float SERVED = RobotBartenderBlockEntity.SERVE_TICKS;
    private static final float ON_THE_BAR = 100;
    private static final Arm LEFT_POLISHING = new Arm(12, 22, 28);
    private static final Arm RIGHT_POLISHING = new Arm(16, 32, 26);
    private static final Arm LEFT_HOLDING_OUT = new Arm(10, 14, -4);
    private static final Arm RIGHT_SHAKING = new Arm(55, 10, 70);
    private static final Arm RIGHT_POURING = new Arm(49, 14, 0);
    private static final Arm RIGHT_LOWERED = new Arm(8, 12, 20);
    private static final Arm LEFT_SETTING_DOWN = new Arm(40, 10, -46);
    private static final float REACH = 1.5F;
    private static final float MIDDLE = 1.2F;

    private final BlockRenderDispatcher blocks;

    private static long lastWhirr = -WHIRR_APART;

    public RobotBartenderRenderer(BlockEntityRendererProvider.Context context) {
        this.blocks = context.getBlockRenderDispatcher();
    }

    private record Arm(float raise, float inward, float bend) {
        Arm toward(Arm to, float share) {
            return new Arm(Mth.lerp(share, raise, to.raise), Mth.lerp(share, inward, to.inward), Mth.lerp(share, bend, to.bend));
        }

        Arm plus(float moreRaise, float moreInward, float moreBend) {
            return new Arm(raise + moreRaise, inward + moreInward, bend + moreBend);
        }
    }

    private enum Side {
        LEFT(LEFT_SHOULDER_X, -1, RobotBartenderBlock.Part.LEFT_UPPER_ARM, RobotBartenderBlock.Part.LEFT_FOREARM),
        RIGHT(RIGHT_SHOULDER_X, 1, RobotBartenderBlock.Part.RIGHT_UPPER_ARM, RobotBartenderBlock.Part.RIGHT_FOREARM);

        final float shoulderX;
        final float in;
        final RobotBartenderBlock.Part upperArm;
        final RobotBartenderBlock.Part forearm;

        Side(float shoulderX, float in, RobotBartenderBlock.Part upperArm, RobotBartenderBlock.Part forearm) {
            this.shoulderX = shoulderX;
            this.in = in;
            this.upperArm = upperArm;
            this.forearm = forearm;
        }
    }

    private record Moves(Arm left, Arm right, @Nullable RobotBartenderBlock.Part leftHolds, @Nullable RobotBartenderBlock.Part rightHolds,
        float lean, float roll, boolean onTheBar) {
    }

    @Override
    public void render(RobotBartenderBlockEntity bartender, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        Level level = bartender.getLevel();
        if (level == null || !Sight.ahead(pose.last(), 0.5F, MIDDLE, 0.5F, REACH)) {
            return;
        }
        BlockState state = bartender.getBlockState();
        Direction facing = state.getValue(RobotBartenderBlock.FACING);
        BlockState north = state.setValue(RobotBartenderBlock.FACING, Direction.NORTH);
        float time = (float) DrawingClock.ticks(partialTick);
        Moves moves = moves(time, (float) (DrawingClock.gameTime(partialTick) - bartender.servedAt()));
        int light = SableClient.light(level, bartender.getBlockPos().above());
        pose.pushPose();
        pose.rotateAround(Axis.YP.rotationDegrees(180 - facing.toYRot()), 0.5F, 0, 0.5F);
        pose.pushPose();
        pose.rotateAround(Axis.YP.rotationDegrees(bartender.headYaw(partialTick)), NECK_X / 16, NECK_Y / 16, NECK_Z / 16);
        pose.rotateAround(Axis.XP.rotationDegrees(bartender.headPitch(partialTick)), NECK_X / 16, NECK_Y / 16, NECK_Z / 16);
        part(north, RobotBartenderBlock.Part.HEAD, pose, buffers, light);
        if (!blinking(DrawingClock.wholeTicks() + (bartender.getBlockPos().hashCode() & BEAT_MASK))) {
            part(north, RobotBartenderBlock.Part.VISOR, pose, buffers, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
        arm(north, Side.LEFT, moves.left(), moves.leftHolds(), 0, 0, pose, buffers, light);
        arm(north, Side.RIGHT, moves.right(), moves.rightHolds(), moves.lean(), moves.roll(), pose, buffers, light);
        if (moves.onTheBar() || onTheBar(time - bartender.servedBefore())) {
            pose.pushPose();
            toHand(Side.LEFT, LEFT_SETTING_DOWN, pose);
            upright(Side.LEFT, LEFT_SETTING_DOWN, 0, 0, pose);
            part(north, RobotBartenderBlock.Part.DRINK, pose, buffers, light);
            pose.popPose();
        }
        pose.popPose();
    }

    private void part(BlockState north, RobotBartenderBlock.Part part, PoseStack pose, MultiBufferSource buffers, int light) {
        RubberDuckRenderer.draw(blocks, north.setValue(RobotBartenderBlock.PART, part), pose, buffers, light, OverlayTexture.NO_OVERLAY);
    }

    private void arm(BlockState north, Side side, Arm arm, @Nullable RobotBartenderBlock.Part holds, float lean, float roll, PoseStack pose,
        MultiBufferSource buffers, int light) {
        pose.pushPose();
        toShoulder(side, arm, pose);
        part(north, side.upperArm, pose, buffers, light);
        toElbow(side, arm, pose);
        part(north, side.forearm, pose, buffers, light);
        if (holds != null) {
            upright(side, arm, lean, roll, pose);
            part(north, holds, pose, buffers, light);
        }
        pose.popPose();
    }

    private static void toShoulder(Side side, Arm arm, PoseStack pose) {
        pose.translate(side.shoulderX / 16, SHOULDER_Y / 16, ARM_Z / 16);
        pose.mulPose(Axis.YP.rotationDegrees(side.in * arm.inward()));
        pose.mulPose(Axis.XP.rotationDegrees(arm.raise()));
        pose.translate(-side.shoulderX / 16, -SHOULDER_Y / 16, -ARM_Z / 16);
    }

    private static void toElbow(Side side, Arm arm, PoseStack pose) {
        pose.rotateAround(Axis.XP.rotationDegrees(arm.bend()), side.shoulderX / 16, ELBOW_Y / 16, ARM_Z / 16);
    }

    private static void toHand(Side side, Arm arm, PoseStack pose) {
        toShoulder(side, arm, pose);
        toElbow(side, arm, pose);
    }

    private static void upright(Side side, Arm arm, float lean, float roll, PoseStack pose) {
        float x = side.shoulderX / 16;
        pose.rotateAround(Axis.XP.rotationDegrees(lean - arm.raise() - arm.bend()), x, HAND_Y / 16, HAND_Z / 16);
        pose.rotateAround(Axis.ZP.rotationDegrees(side.in * roll), x, HAND_Y / 16, HAND_Z / 16);
    }

    private static boolean blinking(long beat) {
        long into = Math.floorMod(beat, BLINK_PERIOD);
        boolean twice = Math.floorDiv(beat, BLINK_PERIOD) % DOUBLE_BLINK_EVERY == 0;
        return into < BLINK_TICKS || (twice && into >= 2 * BLINK_TICKS && into < 3 * BLINK_TICKS);
    }

    private static Moves moves(float time, float age) {
        float circle = time * POLISH_SPEED;
        Arm polishing = RIGHT_POLISHING.plus(0, POLISH_CIRCLE * Mth.sin(circle), POLISH_CIRCLE * Mth.cos(circle));
        boolean onTheBar = onTheBar(age);
        if (age < 0 || age >= SERVED) {
            return new Moves(LEFT_POLISHING, polishing, RobotBartenderBlock.Part.GLASS, RobotBartenderBlock.Part.CLOTH, 0, 0, onTheBar);
        }
        if (age < SHAKEN) {
            float shake = Mth.sin(age * SHAKE_SPEED) * eased(age / SHAKING) * eased((SHAKEN - age) / SHAKING);
            Arm shaking = RIGHT_SHAKING.plus(SHAKE_RAISE * shake, 0, SHAKE_BEND * shake);
            float into = eased(age / SHAKING);
            return new Moves(LEFT_POLISHING.toward(LEFT_HOLDING_OUT, into), polishing.toward(shaking, into), RobotBartenderBlock.Part.GLASS,
                RobotBartenderBlock.Part.SHAKER, SHAKER_LEAN * into, 0, false);
        }
        if (age < POURED) {
            float into = eased((age - SHAKEN) / (POURING - SHAKEN));
            RobotBartenderBlock.Part glass = age < FILLED ? RobotBartenderBlock.Part.GLASS : RobotBartenderBlock.Part.DRINK;
            return new Moves(LEFT_HOLDING_OUT, RIGHT_SHAKING.toward(RIGHT_POURING, into), glass, RobotBartenderBlock.Part.SHAKER,
                SHAKER_LEAN * (1 - into), POUR_ROLL * into, false);
        }
        if (age < LET_GO) {
            float into = eased((age - POURED) / (SET_DOWN - POURED));
            return new Moves(LEFT_HOLDING_OUT.toward(LEFT_SETTING_DOWN, into), RIGHT_POURING.toward(RIGHT_LOWERED, into), RobotBartenderBlock.Part.DRINK,
                RobotBartenderBlock.Part.SHAKER, 0, POUR_ROLL * (1 - into), false);
        }
        float into = eased((age - LET_GO) / (SERVED - LET_GO));
        return new Moves(LEFT_SETTING_DOWN.toward(LEFT_POLISHING, into), RIGHT_LOWERED.toward(polishing, into), null, RobotBartenderBlock.Part.CLOTH, 0, 0,
            onTheBar);
    }

    private static boolean onTheBar(float age) {
        return age >= LET_GO && age < ON_THE_BAR;
    }

    private static float eased(float share) {
        float clamped = Mth.clamp(share, 0, 1);
        return clamped * clamped * (3 - 2 * clamped);
    }

    public static void look(RobotBartenderBlockEntity bartender) {
        Level level = bartender.getLevel();
        if (level == null) {
            return;
        }
        BlockPos pos = bartender.getBlockPos();
        Direction facing = bartender.getBlockState().getValue(RobotBartenderBlock.FACING);
        Vec3 neck = Vec3.atLowerCornerOf(pos).add(fromModel(facing, new Vec3(NECK_X / 16 - 0.5, NECK_Y / 16, NECK_Z / 16 - 0.5)).add(0.5, 0, 0.5));
        Player nearest = Onlookers.nearest(level, pos, neck, LOOK_RANGE);
        float age = level.getGameTime() - bartender.servedAt();
        if (age >= POURING && age < LET_GO) {
            bartender.turnHead(0, WATCH_GLASS);
            return;
        }
        if (nearest == null) {
            bartender.lookAt(null);
            bartender.turnHead(0, 0);
            return;
        }
        Vec3 way = toModel(facing, SableClient.toPlot(level, pos, nearest.getEyePosition(), false).subtract(neck));
        float yaw = Mth.clamp((float) Math.toDegrees(Math.atan2(-way.x, -way.z)), -MOST_TURN, MOST_TURN);
        float pitch = Mth.clamp((float) Math.toDegrees(Math.atan2(way.y, Math.hypot(way.x, way.z))), -MOST_TILT, MOST_TILT);
        UUID player = nearest.getUUID();
        if (!player.equals(bartender.lookingAt()) && Math.abs(yaw - bartender.headYaw(1)) > WHIRR_TURN) {
            whirr(level, neck);
        }
        bartender.lookAt(player);
        bartender.turnHead(yaw, pitch);
    }

    private static void whirr(Level level, Vec3 neck) {
        long now = DrawingClock.wholeTicks();
        if (now - lastWhirr < WHIRR_APART) {
            return;
        }
        lastWhirr = now;
        Vec3 heard = SableClient.toWorld(level, neck);
        level.playLocalSound(heard.x, heard.y, heard.z, SkylinersRegistry.BARTENDER_SERVO.get(), SoundSource.BLOCKS, WHIRR_VOLUME, 1.0F, false);
    }

    private static Vec3 fromModel(Direction facing, Vec3 way) {
        return way.yRot((float) Math.toRadians(180 - facing.toYRot()));
    }

    private static Vec3 toModel(Direction facing, Vec3 way) {
        return way.yRot((float) -Math.toRadians(180 - facing.toYRot()));
    }

    @Override
    public AABB getRenderBoundingBox(RobotBartenderBlockEntity bartender) {
        return new AABB(bartender.getBlockPos()).expandTowards(0, 1, 0).inflate(1, 0, 1);
    }
}
