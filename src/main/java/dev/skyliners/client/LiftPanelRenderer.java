package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import dev.skyliners.block.Lift;
import dev.skyliners.block.LiftPanelBlock;
import dev.skyliners.block.LiftPanelBlockEntity;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class LiftPanelRenderer implements BlockEntityRenderer<LiftPanelBlockEntity> {
    private static final float FACE = -0.5F + LiftPanelBlock.DEPTH / 16F + 0.002F;
    private static final double HALF_WIDTH = LiftPanelBlock.HALF_WIDTH;
    private static final double HALF_HEIGHT = LiftPanelBlock.HALF_HEIGHT;
    private static final double MARGIN = 0.02;
    private static final double LINE = 0.004;
    private static final double FIGURE_Y = 0.17;
    private static final double NAME_Y = 0.045;
    private static final double ARROW_X = 0.05;
    private static final double LONG_X = 0.13;
    private static final float LAYER = 0.001F;
    private static final float TEXT_LIFT = 0.003F;
    private static final float FIGURE = 1 / 40F;
    private static final float ARROW = 1 / 70F;
    private static final float NAME = 1 / 130F;
    private static final double ROW_TEXT = 0.5;
    private static final int DIGIT = 7;
    private static final float SHARP = 3;
    private static final float GONE = 2;
    private static final float FAINTEST = 0.1F;
    private static final String KEY = "screen.skyliners.lift_panel.";

    private static final int GLASS = 0xFF040604;
    private static final int INDICATOR = 0xFF0A0D07;
    private static final int AMBER = 0xFFFFB020;
    private static final int LIT_ROW = 0xFF3A2804;
    private static final int GREEN = 0xFF3CF07A;
    private static final int DIM_GREEN = 0xFF1F8A45;
    private static final int RULE = 0xFF0E2614;

    @Override
    public boolean shouldRender(LiftPanelBlockEntity panel, Vec3 camera) {
        Direction facing = panel.getBlockState().getValue(LiftPanelBlock.FACING);
        return Sight.facing(panel.getBlockPos(), facing, FACE, camera, getViewDistance());
    }

    @Override
    public void render(LiftPanelBlockEntity panel, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        AbstractContraptionEntity cabin = panel.getLevel() == level ? Lift.beside(level, panel.getBlockPos()) : Lift.aboard(level, panel);
        Lift.View view = cabin != null ? Lift.view(cabin, partialTick) : null;
        Direction facing = panel.getBlockState().getValue(LiftPanelBlock.FACING);

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(0, 0, FACE);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        ScreenDrawing.rect(shapes, matrix, -HALF_WIDTH, -HALF_HEIGHT, HALF_WIDTH, HALF_HEIGHT, 0, GLASS);
        double bottom = HALF_HEIGHT - LiftPanelBlock.INDICATOR;
        ScreenDrawing.rect(shapes, matrix, -HALF_WIDTH + MARGIN, bottom, HALF_WIDTH - MARGIN, HALF_HEIGHT - MARGIN, LAYER, INDICATOR);
        ScreenDrawing.rect(shapes, matrix, -HALF_WIDTH + MARGIN, bottom, HALF_WIDTH - MARGIN, bottom + LINE, 2 * LAYER, AMBER);
        if (view != null) {
            rows(shapes, matrix, view);
        }
        Font font = Minecraft.getInstance().font;
        indicator(font, pose, buffers, view, bottom);
        float names = view != null ? (float) Math.min(NAME * 2, rowText(view)) : NAME;
        float strength = Math.clamp((Sight.pixels(pose.last(), DIGIT * names) - GONE) / (SHARP - GONE), 0F, 1F);
        if (strength >= FAINTEST && view != null) {
            floorNames(font, pose, buffers, view, Math.round(255 * strength));
        }
        pose.popPose();
    }

    private static void rows(VertexConsumer shapes, Matrix4f matrix, Lift.View view) {
        double height = LiftPanelBlock.rowHeight(view.floors().size());
        for (int i = 0; i < view.floors().size(); i++) {
            double top = LiftPanelBlock.ROWS_TOP - i * height;
            if (i == view.target()) {
                ScreenDrawing.rect(shapes, matrix, -HALF_WIDTH + MARGIN, top - height + LINE, HALF_WIDTH - MARGIN, top, LAYER, LIT_ROW);
            }
            ScreenDrawing.rect(shapes, matrix, -HALF_WIDTH + MARGIN, top - height, HALF_WIDTH - MARGIN, top - height + LINE, LAYER, RULE);
        }
    }

    private static void indicator(Font font, PoseStack pose, MultiBufferSource buffers, @Nullable Lift.View view, double bottom) {
        Lift.Floor at = view != null && view.at() >= 0 ? view.floors().get(view.at()) : null;
        Component figure = Component.literal(at != null ? at.shortName() : "--");
        double room = 2 * (HALF_WIDTH - ARROW_X - MARGIN);
        float size = (float) Math.min(FIGURE, room / Math.max(1, font.width(figure)));
        ScreenDrawing.text(font, pose, buffers, figure, 0, bottom + FIGURE_Y, TEXT_LIFT, size, AMBER, ScreenDrawing.Align.CENTRE);
        Component name = at != null ? Component.literal(at.longName().toUpperCase(Locale.ROOT)) : Component.translatable(KEY + "none");
        float nameSize = (float) Math.min(NAME, 2 * (HALF_WIDTH - MARGIN) / Math.max(1, font.width(name)));
        ScreenDrawing.text(font, pose, buffers, name, 0, bottom + NAME_Y, TEXT_LIFT, nameSize, DIM_GREEN, ScreenDrawing.Align.CENTRE);
        if (view != null && view.heading() != 0) {
            Component arrow = Component.literal(view.heading() > 0 ? "▲" : "▼");
            ScreenDrawing.text(font, pose, buffers, arrow, -HALF_WIDTH + ARROW_X, bottom + FIGURE_Y, TEXT_LIFT, ARROW, GREEN, ScreenDrawing.Align.CENTRE);
        }
    }

    private static void floorNames(Font font, PoseStack pose, MultiBufferSource buffers, Lift.View view, int alpha) {
        double height = LiftPanelBlock.rowHeight(view.floors().size());
        float size = rowText(view);
        for (int i = 0; i < view.floors().size(); i++) {
            Lift.Floor floor = view.floors().get(i);
            int colour = i == view.target() ? AMBER : GREEN;
            double y = LiftPanelBlock.ROWS_TOP - (i + 0.5) * height + LINE / 2;
            double left = -HALF_WIDTH + 2 * MARGIN;
            ScreenDrawing.Label.of(font, Component.literal(floor.shortName()), left, y, size, colour, ScreenDrawing.Align.LEFT)
                .draw(font, pose, buffers, TEXT_LIFT, alpha);
            Component name = Component.literal(floor.longName().toUpperCase(Locale.ROOT));
            double room = HALF_WIDTH - MARGIN - (left + LONG_X);
            float nameSize = (float) Math.min(size, room / Math.max(1, font.width(name)));
            ScreenDrawing.Label.of(font, name, left + LONG_X, y, nameSize, colour, ScreenDrawing.Align.LEFT).draw(font, pose, buffers, TEXT_LIFT, alpha);
        }
    }

    private static float rowText(Lift.View view) {
        return (float) Math.min(NAME * 2, LiftPanelBlock.rowHeight(view.floors().size()) * ROW_TEXT / DIGIT);
    }
}
