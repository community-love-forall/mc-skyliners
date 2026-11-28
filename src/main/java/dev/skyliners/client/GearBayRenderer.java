package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.GearBayBlock;
import dev.skyliners.block.GearBayBlockEntity;
import dev.skyliners.block.RetractableLegBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;

public class GearBayRenderer implements BlockEntityRenderer<GearBayBlockEntity> {
    private static final float SWING = 90;
    private static final float DOORS = 0.15F;
    private static final float DOOR_SWING = 95;
    private static final float DOOR_THICK = 1 / 16F;
    private static final float TIRE_SIZE = 2;
    private static final float TIRE_OUT = 0.75F;
    private static final int VIEW_DISTANCE = 128;

    private final BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();

    @Override
    public void render(GearBayBlockEntity bay, float partialTick, PoseStack pose, MultiBufferSource buffers, int packedLight, int overlay) {
        Level level = bay.getLevel();
        if (level == null || !bay.motion().moving()) {
            return;
        }
        float raised = bay.raised(partialTick);
        float open = Math.min(1, Math.min(raised, 1 - raised) / DOORS);
        float swung = ease(Mth.clamp((raised - DOORS) / (1 - 2 * DOORS), 0, 1));
        Direction swing = bay.getBlockState().getValue(GearBayBlock.FACING);
        int light = LevelRenderer.getLightColor(level, bay.getBlockPos().below());
        doors(pose, buffers, swing, ease(open), light);
        if (swung < 1) {
            pose.pushPose();
            pose.rotateAround(turn(swing, SWING * swung), 0.5F, 0, 0.5F);
            for (RetractableLegBlockEntity.Part part : bay.stowed()) {
                part(pose, buffers, level, part, light);
            }
            pose.popPose();
        }
    }

    private static Quaternionf turn(Direction swing, float degrees) {
        return switch (swing) {
            case NORTH -> Axis.XP.rotationDegrees(degrees);
            case SOUTH -> Axis.XP.rotationDegrees(-degrees);
            case EAST -> Axis.ZP.rotationDegrees(degrees);
            default -> Axis.ZP.rotationDegrees(-degrees);
        };
    }

    private void part(PoseStack pose, MultiBufferSource buffers, Level level, RetractableLegBlockEntity.Part part, int light) {
        pose.pushPose();
        pose.translate(part.offset().getX(), part.offset().getY(), part.offset().getZ());
        blocks.renderSingleBlock(part.state(), pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
        ItemStack tire = tire(level, part);
        if (!tire.isEmpty()) {
            Direction out = part.state().getValue(BlockStateProperties.HORIZONTAL_FACING);
            pose.translate(0.5 + out.getStepX() * TIRE_OUT, 0, 0.5 + out.getStepZ() * TIRE_OUT);
            pose.mulPose(Axis.YP.rotationDegrees(90 - out.toYRot()));
            pose.scale(TIRE_SIZE, TIRE_SIZE, TIRE_SIZE);
            Minecraft.getInstance().getItemRenderer().renderStatic(tire, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        }
        pose.popPose();
    }

    private static ItemStack tire(Level level, RetractableLegBlockEntity.Part part) {
        BlockState state = part.state();
        if (part.data() == null || !part.data().contains("CurrentStack") || !state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return ItemStack.EMPTY;
        }
        return ItemStack.parseOptional(level.registryAccess(), part.data().getCompound("CurrentStack"));
    }

    private void doors(PoseStack pose, MultiBufferSource buffers, Direction swing, float open, int light) {
        BlockState plate = SkylinersRegistry.LANDING_GEAR.get().defaultBlockState();
        boolean alongX = swing.getAxis() == Direction.Axis.Z;
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            float hinge = side < 0 ? 0 : 1;
            Quaternionf turn = alongX ? Axis.ZP.rotationDegrees(-side * DOOR_SWING * open) : Axis.XP.rotationDegrees(side * DOOR_SWING * open);
            pose.rotateAround(turn, alongX ? hinge : 0.5F, 0, alongX ? 0.5F : hinge);
            float from = side < 0 ? 0 : 0.5F;
            pose.translate(alongX ? from : 0, -DOOR_THICK, alongX ? 0 : from);
            pose.scale(alongX ? 0.5F : 1, DOOR_THICK, alongX ? 1 : 0.5F);
            blocks.renderSingleBlock(plate, pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
        }
    }

    private static float ease(float t) {
        return t * t * (3 - 2 * t);
    }

    @Override
    public boolean shouldRenderOffScreen(GearBayBlockEntity bay) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public AABB getRenderBoundingBox(GearBayBlockEntity bay) {
        int reach = 2;
        for (RetractableLegBlockEntity.Part part : bay.stowed()) {
            reach = Math.max(reach, Math.abs(part.offset().getY()) + 2);
        }
        BlockPos pos = bay.getBlockPos();
        return new AABB(pos).inflate(reach);
    }
}
