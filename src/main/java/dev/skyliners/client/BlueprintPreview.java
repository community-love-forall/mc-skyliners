package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.RocketLayout;
import dev.skyliners.airport.LaunchPad;
import dev.skyliners.block.LaunchPadBlockEntity;
import dev.skyliners.item.AirframeBlueprintItem;
import dev.skyliners.item.LaunchPadBlueprintItem;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

public final class BlueprintPreview {
    private static final float SCALE = 2;
    private static final double FLOAT = 0.45;
    private static final double BOB = 0.1;
    private static final double BOB_SECONDS = 2.5;
    private static final float ALPHA = 0.65F;
    private static final float ALPHA_ON_PAD = 0.4F;
    private static final float MODEL_ROCKET_TALL = 15 / 16F;
    private static final float MODEL_ROCKET_REACH = 4.5F / 16;
    private static final float PAD_RED = 1;
    private static final float PAD_GREEN = 0.8F;
    private static final float PAD_BLUE = 0.1F;
    private static final double PAD_BOX_TALL = 1;
    private static final double PAD_POST_TALL = 8;
    private static final ResourceLocation STAND = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "block/light_cable");
    private static final RenderType GHOST = RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);

    private BlueprintPreview() {
    }

    public static void stage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || event.getCamera() != minecraft.gameRenderer.getMainCamera()
            || !(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        if (holdsPadBlueprint(player)) {
            drawPadBox(event.getPoseStack(), camera, hit.getBlockPos(), player.getDirection());
            return;
        }
        AirframeBlueprintItem blueprint = heldBlueprint(player);
        if (blueprint == null) {
            return;
        }
        LaunchPadBlockEntity pad = blueprint.padUnder(player.level(), hit.getBlockPos());
        if (pad != null) {
            drawOnPad(event.getPoseStack(), camera, blueprint, pad);
            return;
        }
        float ticks = player.tickCount + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        draw(event.getPoseStack(), camera, blueprint, hit.getBlockPos(), player.getDirection(), ticks);
    }

    private static boolean holdsPadBlueprint(LocalPlayer player) {
        return player.getMainHandItem().getItem() instanceof LaunchPadBlueprintItem || player.getOffhandItem().getItem() instanceof LaunchPadBlueprintItem;
    }

    private static void drawPadBox(PoseStack pose, Vec3 camera, BlockPos aimed, Direction along) {
        BlockPos middle = LaunchPadBlueprintItem.middle(aimed, along);
        int half = LaunchPad.halfAt(SkylinersConfig.SCALE.get());
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        double top = aimed.getY() + 1;
        LevelRenderer.renderLineBox(pose, lines, middle.getX() - half, top, middle.getZ() - half, middle.getX() + half + 1, top + PAD_BOX_TALL,
            middle.getZ() + half + 1, PAD_RED, PAD_GREEN, PAD_BLUE, 1);
        LevelRenderer.renderLineBox(pose, lines, middle.getX(), top, middle.getZ(), middle.getX() + 1, top + PAD_POST_TALL, middle.getZ() + 1,
            PAD_RED, PAD_GREEN, PAD_BLUE, 1);
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    private static void drawOnPad(PoseStack pose, Vec3 camera, AirframeBlueprintItem blueprint, LaunchPadBlockEntity pad) {
        double scale = SkylinersConfig.SCALE.get();
        BlockPos hub = pad.getBlockPos();
        float tall = RocketLayout.heightRows(scale) / MODEL_ROCKET_TALL;
        float across = (RocketLayout.reachAt(scale) - 1) / MODEL_ROCKET_REACH;
        pose.pushPose();
        pose.translate(hub.getX() + 0.5 - camera.x, hub.getY() + 1 - camera.y, hub.getZ() + 0.5 - camera.z);
        pose.mulPose(Axis.YP.rotationDegrees(-pad.along().toYRot()));
        pose.scale(across, tall, across);
        pose.translate(-0.5, 0, -0.5);
        drawModel(pose, blueprint, ALPHA_ON_PAD);
        pose.popPose();
    }

    @Nullable
    private static AirframeBlueprintItem heldBlueprint(LocalPlayer player) {
        if (player.getMainHandItem().getItem() instanceof AirframeBlueprintItem blueprint) {
            return blueprint;
        }
        return player.getOffhandItem().getItem() instanceof AirframeBlueprintItem blueprint ? blueprint : null;
    }

    private static void draw(PoseStack pose, Vec3 camera, AirframeBlueprintItem blueprint, BlockPos aimed, Direction along, float ticks) {
        double bob = BOB * Mth.sin((float) (ticks / 20.0 / BOB_SECONDS * Mth.TWO_PI));
        pose.pushPose();
        pose.translate(aimed.getX() + 0.5 - camera.x, aimed.getY() + 1 + FLOAT + bob - camera.y, aimed.getZ() + 0.5 - camera.z);
        pose.mulPose(Axis.YP.rotationDegrees(-along.toYRot()));
        pose.scale(SCALE, SCALE, SCALE);
        pose.translate(-0.5, -blueprint.modelMiddle() / 16, -0.5);
        drawModel(pose, blueprint, ALPHA);
        pose.popPose();
    }

    private static void drawModel(PoseStack pose, AirframeBlueprintItem blueprint, float alpha) {
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(GHOST);
        for (BakedQuad quad : model(blueprint.model())) {
            consumer.putBulkData(pose.last(), quad, 1, 1, 1, alpha, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, false);
        }
        buffers.endBatch(GHOST);
    }

    private static List<BakedQuad> model(BlockState state) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        RandomSource random = RandomSource.create(0);
        List<BakedQuad> quads = new ArrayList<>();
        for (Direction side : Direction.values()) {
            quads.addAll(model.getQuads(state, side, random, ModelData.EMPTY, null));
        }
        quads.addAll(model.getQuads(state, null, random, ModelData.EMPTY, null));
        quads.removeIf(quad -> quad.getSprite().contents().name().equals(STAND));
        return quads;
    }
}
