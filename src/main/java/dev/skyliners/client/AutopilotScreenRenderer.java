package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.block.AutopilotScreenBlock;
import dev.skyliners.block.AutopilotScreenBlockEntity;
import dev.skyliners.block.AutopilotScreenBlockEntity.Box;
import dev.skyliners.block.AutopilotScreenBlockEntity.Button;
import dev.skyliners.block.AutopilotScreenBlockEntity.Shown;
import dev.skyliners.block.TouchPanel;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class AutopilotScreenRenderer implements BlockEntityRenderer<AutopilotScreenBlockEntity> {
    private static final float SURFACE = -0.5F + AutopilotScreenBlock.DEPTH / 16F + 0.002F;
    private static final float LAYER = 0.002F;
    private static final float TEXT_LIFT = 0.01F;
    private static final float TEXT = 1 / 170F;
    private static final double BUTTON_EDGE_WIDTH = 0.012;

    static final int CASING = 0xFF15171B;
    static final int GLASS = 0xFF05080D;
    static final int TRACK = 0xFF46C8F0;
    static final int TARGET = 0xFFE040E0;
    static final int WHITE = 0xFFF2F2F2;
    static final int GREEN = 0xFF46E070;
    static final int AMBER = 0xFFF2B830;
    static final int GREY = 0xFF9AA4B0;
    static final int BUTTON = 0xFF262B33;
    static final int BUTTON_LIT = 0xFF1F5A34;
    static final int BUTTON_EDGE = 0xFF4A525E;

    @Override
    public boolean shouldRender(AutopilotScreenBlockEntity screen, Vec3 camera) {
        Level level = screen.getLevel();
        if (level == null || !BlockEntityRenderer.super.shouldRender(screen, camera)) {
            return false;
        }
        screen.record(SableClient.toWorld(level, Vec3.atCenterOf(screen.getBlockPos())), level.getGameTime());
        Direction facing = screen.getBlockState().getValue(AutopilotScreenBlock.FACING);
        return Sight.facing(screen.getBlockPos(), facing, SURFACE, camera, getViewDistance());
    }

    @Override
    public void render(AutopilotScreenBlockEntity screen, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (SpaceWeatherSky.blackedOut()) {
            return;
        }
        Direction facing = screen.getBlockState().getValue(AutopilotScreenBlock.FACING);
        AutopilotBlockEntity autopilot = screen.autopilot();
        SableClient.Attitude attitude = SableClient.attitude(screen, facing.getOpposite(), partialTick);
        Vec3 here = SableClient.toWorld(screen.getLevel(), Vec3.atCenterOf(screen.getBlockPos()));
        double heading = attitude != null ? attitude.heading() : Math.floorMod((int) facing.getOpposite().toYRot() + 180, 360);

        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-0.5, -0.5, SURFACE);
        Matrix4f matrix = pose.last().pose();
        VertexConsumer fill = ScreenDrawing.shapes(buffers);
        Font font = Minecraft.getInstance().font;

        MovingMap.box(fill, matrix, new Box(0, 0, AutopilotScreenBlockEntity.WIDTH, AutopilotScreenBlockEntity.HEIGHT), 0, CASING);
        int looked = TouchPanelArt.lookedAt(screen);
        TouchPanelArt.Look map = TouchPanelArt.Look.of(AutopilotScreenBlock.MAP_TILE, looked, -1, true);
        TouchPanelArt.tile(fill, matrix, tile(AutopilotScreenBlockEntity.MAP), GLASS, map, LAYER);
        MovingMap.box(fill, matrix, AutopilotScreenBlockEntity.HEADER, LAYER, GLASS);
        MovingMap.draw(fill, matrix, AutopilotScreenBlockEntity.MAP, screen.track(), screen.range(), autopilot, here, heading, 2 * LAYER);
        List<Shown> buttons = screen.buttons();
        for (Shown shown : buttons) {
            MovingMap.box(fill, matrix, shown.box(), LAYER, BUTTON_EDGE);
            TouchPanelArt.tile(fill, matrix, tile(shown.box()).inset(BUTTON_EDGE_WIDTH), lit(shown.button(), autopilot) ? BUTTON_LIT : BUTTON,
                TouchPanelArt.Look.of(AutopilotScreenBlock.tile(shown.button()), looked, -1, true), 2 * LAYER);
        }
        header(font, pose, buffers, autopilot, attitude);
        readout(font, pose, buffers, attitude, here, screen.range());
        for (Shown shown : buttons) {
            Button button = shown.button();
            Component label = button == Button.ENGAGE
                ? Component.translatable(button.label(), Component.translatable(engaged(autopilot) ? "screen.skyliners.autopilot.on" : "screen.skyliners.autopilot.off"))
                : Component.translatable(button.label());
            Box box = shown.box();
            text(font, pose, buffers, label, (box.x0() + box.x1()) / 2, (box.y0() + box.y1()) / 2, WHITE, ScreenDrawing.Align.CENTRE);
        }
        pose.popPose();
    }

    private static TouchPanel.Tile tile(Box box) {
        return new TouchPanel.Tile(box.x0(), box.y0(), box.x1(), box.y1());
    }

    static boolean engaged(@Nullable AutopilotBlockEntity autopilot) {
        return autopilot != null && autopilot.phase() != AutopilotBlockEntity.Phase.OFF;
    }

    private static boolean lit(Button button, @Nullable AutopilotBlockEntity autopilot) {
        if (!engaged(autopilot)) {
            return false;
        }
        return switch (button) {
            case ENGAGE -> true;
            case ORBIT_LEFT -> autopilot.lateral() == AutopilotBlockEntity.Lateral.ORBIT_LEFT;
            case ORBIT_RIGHT -> autopilot.lateral() == AutopilotBlockEntity.Lateral.ORBIT_RIGHT;
            default -> false;
        };
    }

    private static void header(Font font, PoseStack pose, MultiBufferSource buffers, @Nullable AutopilotBlockEntity autopilot, @Nullable SableClient.Attitude attitude) {
        Box header = AutopilotScreenBlockEntity.HEADER;
        double y = (header.y0() + header.y1()) / 2;
        text(font, pose, buffers, state(autopilot, attitude), header.x0() + 0.04, y, GREEN, ScreenDrawing.Align.LEFT);
        text(font, pose, buffers, targets(autopilot), header.x1() - 0.04, y, TARGET, ScreenDrawing.Align.RIGHT);
    }

    static Component state(@Nullable AutopilotBlockEntity autopilot, @Nullable SableClient.Attitude attitude) {
        if (attitude == null) {
            return Component.translatable("screen.skyliners.autopilot.standby");
        }
        if (!engaged(autopilot)) {
            return Component.translatable("screen.skyliners.autopilot.disengaged");
        }
        Component phase = Component.translatable("message.skyliners.autopilot.phase." + autopilot.phase().name().toLowerCase(Locale.ROOT));
        AutopilotBlockEntity.Phase now = autopilot.phase();
        if (autopilot.craft() == Craft.ROCKET && (now == AutopilotBlockEntity.Phase.DESCENT || now == AutopilotBlockEntity.Phase.LAND)) {
            return phase;
        }
        if (autopilot.craft() == Craft.ROCKET) {
            String goal = autopilot.lateral() == AutopilotBlockEntity.Lateral.DESTINATION ? "rocket_pin" : "rocket_back";
            return Component.translatable("screen.skyliners.autopilot.mode", phase, Component.translatable("screen.skyliners.autopilot.mode." + goal));
        }
        Component mode = switch (autopilot.lateral()) {
            case HEADING -> Component.translatable("screen.skyliners.autopilot.mode.heading", AutopilotBlockEntity.compass(autopilot.targetHeading()));
            case ORBIT_LEFT -> Component.translatable("screen.skyliners.autopilot.mode.orbit_left", Math.round(autopilot.orbitRadius()));
            case ORBIT_RIGHT -> Component.translatable("screen.skyliners.autopilot.mode.orbit_right", Math.round(autopilot.orbitRadius()));
            case DESTINATION -> Component.translatable("screen.skyliners.autopilot.mode.destination", Math.round(autopilot.orbitRadius()));
        };
        return Component.translatable("screen.skyliners.autopilot.mode", phase, mode);
    }

    static Component targets(@Nullable AutopilotBlockEntity autopilot) {
        if (!engaged(autopilot)) {
            return Component.empty();
        }
        return switch (autopilot.phase()) {
            case LAND -> Component.translatable("screen.skyliners.autopilot.targets.land", Math.round(autopilot.targetSpeed()));
            case ROLLOUT -> Component.translatable("screen.skyliners.autopilot.targets.rollout");
            default -> Component.translatable("screen.skyliners.autopilot.targets", Math.round(autopilot.targetAltitude()), Math.round(autopilot.targetSpeed()));
        };
    }

    static Component now(SableClient.Attitude attitude, Vec3 here) {
        return Component.translatable("screen.skyliners.autopilot.now", Math.round(attitude.airspeed()), Math.round(here.y),
            String.format(Locale.ROOT, "%03d", Math.round(attitude.heading()) % 360));
    }

    private static void readout(Font font, PoseStack pose, MultiBufferSource buffers, @Nullable SableClient.Attitude attitude, Vec3 here, int range) {
        Box map = AutopilotScreenBlockEntity.MAP;
        double y = map.y0() + 0.05;
        if (attitude != null) {
            text(font, pose, buffers, now(attitude, here), map.x0() + 0.04, y, WHITE, ScreenDrawing.Align.LEFT);
        }
        text(font, pose, buffers, Component.translatable("screen.skyliners.autopilot.range", range), map.x1() - 0.04, y, GREY, ScreenDrawing.Align.RIGHT);
    }

    private static void text(Font font, PoseStack pose, MultiBufferSource buffers, Component text, double x, double y, int colour, ScreenDrawing.Align align) {
        ScreenDrawing.text(font, pose, buffers, text, x, y, TEXT_LIFT, TEXT, colour, align);
    }

    @Override
    public boolean shouldRenderOffScreen(AutopilotScreenBlockEntity screen) {
        return true;
    }

    @Override
    public AABB getRenderBoundingBox(AutopilotScreenBlockEntity screen) {
        return new AABB(screen.getBlockPos()).inflate(Math.max(AutopilotScreenBlock.COLUMNS, AutopilotScreenBlock.ROWS));
    }
}
