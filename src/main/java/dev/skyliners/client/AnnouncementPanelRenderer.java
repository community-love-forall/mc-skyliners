package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.Skyliners;
import dev.skyliners.block.AnnouncementPanelBlock;
import dev.skyliners.block.AnnouncementPanelBlockEntity;
import dev.skyliners.block.Announcement;
import dev.skyliners.block.TouchPanel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class AnnouncementPanelRenderer implements BlockEntityRenderer<AnnouncementPanelBlockEntity> {
    private static final float FACE = AnnouncementPanelBlock.DEPTH / 16F - 0.5F + 0.002F;
    private static final float LAYER = 0.002F;
    private static final float TEXT_LIFT = 0.01F;
    private static final float TEXT = 1 / 110F;
    private static final double MARGIN = 0.05;
    private static final double PICTURE = 0.64;
    private static final double PICTURE_UP = 0.07;
    private static final double LABEL_UP = 0.1;
    private static final float READY_TINT = 0.35F;
    private static final float ON_AIR_TINT = 0.65F;
    private static final float WAITING_TINT = 0.12F;
    private static final float PULSE_PERIOD = 1200;
    private static final float BLINK_PERIOD = 600;
    private static final TouchPanel.Layout PARTS = TouchPanel.Layout.grid(AnnouncementPanelBlock.COLUMNS * AnnouncementPanelBlock.ROWS,
        AnnouncementPanelBlock.COLUMNS, new TouchPanel.Tile(0, -AnnouncementPanelBlock.ROWS, AnnouncementPanelBlock.COLUMNS, 0), true);

    private static final int CASING = AutopilotScreenRenderer.CASING;
    private static final int GLASS = 0xFF0B1017;
    private static final int PICTURE_OFF = 0xFF555555;
    private static final int LABEL = AutopilotScreenRenderer.WHITE;
    private static final int LABEL_OFF = 0xFF6E7681;
    private static final int[] COLOURS = {
        0xFFFFD84A,
        0xFF46E070,
        0xFFFF8A3C,
        0xFFFF6FAE,
        0xFF46C8F0,
        0xFF3C8CFF,
        0xFFA58CFF,
        0xFFF2B830,
        0xFFE8382C,
    };

    @Override
    public boolean shouldRender(AnnouncementPanelBlockEntity panel, Vec3 camera) {
        return BlockEntityRenderer.super.shouldRender(panel, camera)
            && Sight.facing(panel.getBlockPos(), AnnouncementPanelBlock.face(panel.getBlockState()), FACE, camera, getViewDistance());
    }

    @Override
    public void render(AnnouncementPanelBlockEntity panel, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = panel.getBlockState();
        Direction facing = state.getValue(AnnouncementPanelBlock.FACING);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.getOpposite().toYRot()));
        if (!state.getValue(AnnouncementPanelBlock.WALL)) {
            pose.mulPose(Axis.XP.rotationDegrees(90));
        }
        pose.translate(-0.5, 0.5, FACE);
        Matrix4f matrix = pose.last().pose();

        VertexConsumer fill = ScreenDrawing.shapes(buffers);
        ScreenDrawing.rect(fill, matrix, 0, -AnnouncementPanelBlock.ROWS, AnnouncementPanelBlock.COLUMNS, 0, 0, CASING);
        Announcement[] announcements = Announcement.values();
        int looked = TouchPanelArt.lookedAt(panel);
        for (Announcement announcement : announcements) {
            Announcement.Standing standing = panel.standing(announcement);
            TouchPanelArt.Look look = new TouchPanelArt.Look(announcement.ordinal() == looked, standing == Announcement.Standing.ON_AIR,
                usable(standing));
            TouchPanelArt.tile(fill, matrix, tile(announcement, state), glass(COLOURS[announcement.ordinal()], standing), look, LAYER);
        }
        for (Announcement announcement : announcements) {
            picture(buffers, matrix, announcement, tile(announcement, state), panel.standing(announcement));
        }
        for (Announcement announcement : announcements) {
            label(pose, buffers, announcement, tile(announcement, state), panel.standing(announcement));
        }
        pose.popPose();
    }

    private static boolean usable(Announcement.Standing standing) {
        return standing != Announcement.Standing.HUSHED && standing != Announcement.Standing.RESTING;
    }

    private static TouchPanel.Tile tile(Announcement announcement, BlockState state) {
        return PARTS.get(AnnouncementPanelBlock.part(announcement, state)).inset(MARGIN);
    }

    private static int glass(int colour, Announcement.Standing standing) {
        float tint = switch (standing) {
            case ON_AIR -> Mth.lerp(PanelArt.pulse(PULSE_PERIOD), READY_TINT, ON_AIR_TINT);
            case WAITING -> Mth.lerp(PanelArt.pulse(BLINK_PERIOD), WAITING_TINT, ON_AIR_TINT);
            case READY, HUSHED, RESTING -> READY_TINT;
        };
        return PanelArt.blend(GLASS, colour, tint);
    }

    private static void picture(MultiBufferSource buffers, Matrix4f matrix, Announcement announcement, TouchPanel.Tile tile,
                                Announcement.Standing standing) {
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/announcement/" + announcement.key() + ".png");
        ScreenDrawing.picture(buffers, matrix, texture, tile.middleX(), tile.middleY() + PICTURE_UP, PICTURE / 2, 3 * LAYER,
            usable(standing) ? 0xFFFFFFFF : PICTURE_OFF);
    }

    private static void label(PoseStack pose, MultiBufferSource buffers, Announcement announcement, TouchPanel.Tile tile, Announcement.Standing standing) {
        Component name = Component.translatable("screen.skyliners.announcement_panel." + announcement.key());
        ScreenDrawing.text(Minecraft.getInstance().font, pose, buffers, name, tile.middleX(), tile.bottom() + LABEL_UP, TEXT_LIFT, TEXT,
            usable(standing) ? LABEL : LABEL_OFF, ScreenDrawing.Align.CENTRE);
    }

    @Override
    public boolean shouldRenderOffScreen(AnnouncementPanelBlockEntity panel) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(AnnouncementPanelBlockEntity panel) {
        return new AABB(panel.getBlockPos()).inflate(Math.max(AnnouncementPanelBlock.COLUMNS, AnnouncementPanelBlock.ROWS));
    }
}
