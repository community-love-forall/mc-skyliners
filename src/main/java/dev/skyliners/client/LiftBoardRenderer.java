package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.autopilot.RocketFlight;
import dev.skyliners.block.LiftBoardBlock;
import dev.skyliners.block.LiftBoardBlockEntity;
import dev.skyliners.block.LiftMachineBlockEntity;
import dev.skyliners.block.TouchPanel;
import dev.skyliners.block.WideScreenBlock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class LiftBoardRenderer implements BlockEntityRenderer<LiftBoardBlockEntity> {
    private static final double GAP = 0.015;
    private static final double ICON = 0.29;
    private static final double ARROW = 0.16;
    private static final double ARROW_INSET = 0.01;
    private static final double STRIP = 0.31;
    private static final double FIGURE = 0.17;
    private static final double STRIP_BLEED = 0.01;
    private static final double FIGURE_PIXELS = 7;
    private static final int BLINK = 10;
    private static final float LAYER = 0.001F;
    private static final int VIEW_DISTANCE = 48;
    private static final float BOARD_REACH = 6;
    private static final double BEHIND_FACE = -0.5;
    private static final Map<String, ResourceLocation> ICONS = new HashMap<>();
    private static final int CASING = 0xFF15171B;
    private static final int WHITE = 0xFFF2F6FB;
    private static final int STRIP_COLOUR = 0xFF14161A;
    private static final ResourceLocation UP = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/lift/up.png");
    private static final ResourceLocation DOWN = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/lift/down.png");

    private static ResourceLocation icon(String name) {
        return ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "textures/gui/lift/" + name + ".png");
    }

    @Override
    public boolean shouldRender(LiftBoardBlockEntity board, Vec3 camera) {
        Direction facing = board.getBlockState().getValue(WideScreenBlock.FACING);
        return Sight.facing(board.getBlockPos(), facing, BEHIND_FACE, camera, getViewDistance());
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    public void render(LiftBoardBlockEntity board, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!Sight.ahead(pose.last(), BOARD_REACH)) {
            return;
        }
        BlockState state = board.getBlockState();
        pose.pushPose();
        WideScreenFace.onto(pose, state);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer shapes = ScreenDrawing.shapes(buffers);
        double width = WideScreenFace.width(state);
        double height = WideScreenFace.height(state);
        ScreenDrawing.rect(shapes, matrix, 0, 0, width, height, 0, CASING);
        LiftMachineBlockEntity lift = board.lift();
        if (lift != null && !lift.landings().isEmpty()) {
            floors(pose, shapes, buffers, width, height, board.landing(), TouchPanelArt.lookedAt(board), lift);
        }
        pose.popPose();
    }

    private static void floors(PoseStack pose, VertexConsumer shapes, MultiBufferSource buffers, double width, double height, int here,
                               int looked, LiftMachineBlockEntity lift) {
        Matrix4f matrix = pose.last().pose();
        List<LiftMachineBlockEntity.Landing> landings = lift.landings();
        double left = LiftBoardBlock.MARGIN;
        double right = width - LiftBoardBlock.MARGIN;
        LiftMachineBlockEntity.Phase phase = lift.phase();
        boolean going = phase == LiftMachineBlockEntity.Phase.RIDING || phase == LiftMachineBlockEntity.Phase.FETCHING;
        boolean gaugeWanted = (going || lift.at() != here) && SkylinersClientConfig.HEIGHT_GAUGE.get();
        AutopilotBlockEntity rocket = !gaugeWanted || lift.getLevel() == null ? null : AutopilotBlockEntity.framedBy(lift.getLevel(), lift.getBlockPos(), Craft.ROCKET);
        boolean flying = rocket != null && rocket.phase() != AutopilotBlockEntity.Phase.OFF;
        if (flying) {
            double high = SableClient.toWorld(lift.getLevel(), Vec3.atCenterOf(lift.getBlockPos())).y;
            boolean boosting = RocketFlight.controlsOf(rocket).boosting(lift.getLevel().getGameTime());
            HeightGauge.draw(matrix, shapes, buffers, new HeightGauge.Column(left, LiftBoardBlock.MARGIN, right, height - LiftBoardBlock.MARGIN),
                lift.getLevel(), high, boosting);
            return;
        }
        TouchPanel.Layout buttons = LiftBoardBlock.buttons(landings.size(), width, height);
        for (int floor = 0; floor < landings.size(); floor++) {
            TouchPanelArt.tile(shapes, matrix, buttons.get(floor).inset(GAP), landings.get(floor).colour(),
                TouchPanelArt.Look.of(floor, looked, here, floor == lift.at()), LAYER);
            TouchPanel.Tile button = buttons.get(floor);
            ScreenDrawing.rect(shapes, matrix, button.left() + GAP - STRIP_BLEED, stripBottom(button), button.right() - GAP + STRIP_BLEED,
                button.top() - GAP + STRIP_BLEED, 4 * LAYER, STRIP_COLOUR);
        }
        for (int floor = 0; floor < landings.size(); floor++) {
            TouchPanel.Tile button = buttons.get(floor);
            ResourceLocation icon = ICONS.computeIfAbsent(landings.get(floor).icon(), LiftBoardRenderer::icon);
            double iconY = (button.bottom() + GAP + stripBottom(button)) / 2;
            ScreenDrawing.picture(buffers, matrix, icon, button.middleX(), iconY, button.side() * ICON, 3 * LAYER, WHITE);
        }
        numbers(pose, buffers, buttons, landings.size());
        heading(matrix, buffers, lift, landings.size(), width, height);
    }

    private static void numbers(PoseStack pose, MultiBufferSource buffers, TouchPanel.Layout buttons, int floors) {
        Font font = Minecraft.getInstance().font;
        for (int floor = 0; floor < floors; floor++) {
            TouchPanel.Tile button = buttons.get(floor);
            ScreenDrawing.text(font, pose, buffers, Component.literal(String.valueOf(floor + 1)), button.middleX(), (stripBottom(button) + button.top() - GAP) / 2,
                5 * LAYER, (float) (FIGURE * button.side() / FIGURE_PIXELS), WHITE, ScreenDrawing.Align.CENTRE);
        }
    }

    private static double stripBottom(TouchPanel.Tile button) {
        return button.top() - GAP - STRIP * button.side();
    }

    private static void heading(Matrix4f matrix, MultiBufferSource buffers, LiftMachineBlockEntity lift, int floors, double width, double height) {
        LiftMachineBlockEntity.Phase phase = lift.phase();
        boolean going = phase == LiftMachineBlockEntity.Phase.RIDING || phase == LiftMachineBlockEntity.Phase.FETCHING;
        long now = lift.getLevel() == null ? 0 : lift.getLevel().getGameTime();
        if (!going || now / BLINK % 2 == 1) {
            return;
        }
        int to = phase == LiftMachineBlockEntity.Phase.RIDING && lift.target() >= 0 ? lift.target() : lift.at();
        TouchPanel.Tile button = LiftBoardBlock.buttons(floors, width, height).get(to);
        double half = button.side() * ARROW;
        double in = GAP + ARROW_INSET + half;
        ScreenDrawing.picture(buffers, matrix, lift.goingUp() ? UP : DOWN, button.right() - in, button.top() - in, half, 5 * LAYER, WHITE);
    }
}
