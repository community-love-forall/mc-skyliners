package dev.skyliners.client;

import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.airframe.CameraSpot;
import dev.skyliners.autopilot.Craft;
import java.util.List;
import dev.skyliners.block.PassengerScreenBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

public final class PassengerCameras {
    private static final float NO_CAMERA_VOLUME = 0.6F;
    private static final float NO_CAMERA_PITCH = 0.5F;
    private static final double REACH = 32;
    private static final float CLICK_PITCH = 1.6F;
    private static final int LABEL_X = 10;
    private static final int LABEL_Y = 10;
    private static final int BACKING_MARGIN = 4;
    private static final int LIGHT = 5;
    private static final int LIGHT_GAP = 5;
    private static final int BLINK_TICKS = 10;
    private static final int HINT_Y = 40;

    private static final int BACKING = 0x90000000;
    private static final int RECORDING = 0xFFE03030;
    private static final int WHITE = 0xFFF2F6FB;
    private static final int HINT = 0xFFB8C4D0;

    @Nullable
    private static Viewing viewing;
    private static boolean holdingSneak;

    private PassengerCameras() {
    }

    static boolean looking() {
        return viewing != null;
    }

    private static final class Viewing {
        final PassengerScreenBlockEntity screen;
        final SableClient.Frame frame;
        final double scale;
        final Lens lens;
        final CameraType cameraType;
        final float yRot;
        final float xRot;
        int camera;
        CameraMount where;
        float roll;
        boolean useHeld = true;
        int ticks;

        Viewing(PassengerScreenBlockEntity screen, SableClient.Frame frame, Lens lens, CameraType cameraType, float yRot, float xRot) {
            this.screen = screen;
            this.frame = frame;
            this.scale = CameraSpot.scale(frame.craft(), frame.size());
            this.cameras = shown(frame.craft());
            this.lens = lens;
            this.cameraType = cameraType;
            this.yRot = yRot;
            this.xRot = xRot;
        }

        final List<CameraSpot> cameras;

        CameraSpot camera() {
            return cameras.get(camera);
        }

        void mount(int camera) {
            this.camera = camera;
            where = CameraMount.on(frame, scale, camera());
            ticks = 0;
        }
    }

    private static List<CameraSpot> shown(Craft craft) {
        boolean flyby = SkylinersClientConfig.FLYBY_CAMERA.get();
        return CameraSpot.of(craft).stream().filter(camera -> flyby || camera.orbitRadius() <= 0).toList();
    }

    public static void use(PassengerScreenBlockEntity screen) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || viewing != null) {
            return;
        }
        SableClient.Frame frame = SableClient.frame(screen);
        if (frame == null) {
            boolean assembled = SableClient.ride(screen) != null;
            player.displayClientMessage(Component.translatable(assembled ? "message.skyliners.passenger_screen.no_cameras"
                : "message.skyliners.passenger_screen.not_assembled"), true);
            return;
        }
        Viewing view = new Viewing(screen, frame, new Lens(player.level(), player.getEyeHeight()),
            minecraft.options.getCameraType(), player.getYRot(), player.getXRot());
        if (view.cameras.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.skyliners.passenger_screen.no_camera_here"), true);
            player.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), NO_CAMERA_VOLUME, NO_CAMERA_PITCH);
            return;
        }
        view.mount(0);
        if (!place(view, minecraft.getTimer().getGameTimeDeltaPartialTick(true))) {
            return;
        }
        viewing = view;
        holdingSneak = true;
        minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        minecraft.setCameraEntity(view.lens);
        click(minecraft);
    }

    private static void next(Minecraft minecraft, Viewing view) {
        click(minecraft);
        if (view.camera + 1 < view.cameras.size()) {
            view.mount(view.camera + 1);
        } else {
            leave(minecraft);
        }
    }

    private static void leave(Minecraft minecraft) {
        Viewing view = viewing;
        if (view == null) {
            return;
        }
        viewing = null;
        minecraft.options.setCameraType(view.cameraType);
        LocalPlayer player = minecraft.player;
        Entity camera = minecraft.getCameraEntity();
        if (player != null && (camera == view.lens || camera == player)) {
            minecraft.setCameraEntity(player);
            player.setYRot(view.yRot);
            player.setXRot(view.xRot);
            player.yRotO = view.yRot;
            player.xRotO = view.xRot;
        }
    }

    private static void click(Minecraft minecraft) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, CLICK_PITCH));
    }

    private static boolean place(Viewing view, float partialTick) {
        SableClient.View seen = view.where.view(partialTick, view.ticks + partialTick);
        if (seen == null) {
            return false;
        }
        view.roll = view.lens.point(seen.eye(), seen.forward(), seen.up());
        return true;
    }

    public static void lend(ClientTickEvent.Pre event) {
        Viewing view = viewing;
        Minecraft minecraft = Minecraft.getInstance();
        if (view == null || minecraft.player == null) {
            return;
        }
        if (minecraft.getCameraEntity() != view.lens) {
            leave(minecraft);
            return;
        }
        minecraft.setCameraEntity(minecraft.player);
    }

    public static void tick(ClientTickEvent.Post event) {
        Viewing view = viewing;
        if (view == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Entity camera = minecraft.getCameraEntity();
        boolean lost = player == null || !player.isAlive() || player.level() != view.lens.level() || view.screen.isRemoved()
            || camera != player && camera != view.lens || !withinReach(player, view.screen);
        if (lost) {
            leave(minecraft);
            return;
        }
        minecraft.setCameraEntity(view.lens);
        view.ticks++;
        if (!minecraft.options.getCameraType().isFirstPerson()) {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }
        if (!minecraft.options.keyUse.isDown()) {
            view.useHeld = false;
        }
    }

    private static boolean withinReach(LocalPlayer player, PassengerScreenBlockEntity screen) {
        Level level = player.level();
        Vec3 here = SableClient.toWorld(level, player.position());
        return here.distanceToSqr(SableClient.toWorld(level, screen.getBlockPos().getCenter())) <= REACH * REACH;
    }

    public static void frame(RenderFrameEvent.Pre event) {
        Viewing view = viewing;
        if (view != null && !place(view, event.getPartialTick().getGameTimeDeltaPartialTick(true))) {
            leave(Minecraft.getInstance());
        }
    }

    public static void angles(ViewportEvent.ComputeCameraAngles event) {
        Viewing view = viewing;
        if (view != null && event.getCamera().getEntity() == view.lens) {
            event.setRoll(event.getRoll() + view.roll);
        }
    }

    public static void fov(ViewportEvent.ComputeFov event) {
        Viewing view = viewing;
        if (view != null && event.usedConfiguredFov() && event.getCamera().getEntity() == view.lens) {
            event.setFOV(view.camera().fov());
        }
    }

    public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        Viewing view = viewing;
        if (view == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isUseItem() && !view.useHeld) {
            view.useHeld = true;
            next(Minecraft.getInstance(), view);
        }
    }

    public static void movement(MovementInputUpdateEvent event) {
        Input input = event.getInput();
        if (viewing != null) {
            input.leftImpulse = 0;
            input.forwardImpulse = 0;
            input.up = false;
            input.down = false;
            input.left = false;
            input.right = false;
            input.jumping = false;
        }
        if (!input.shiftKeyDown) {
            holdingSneak = false;
            return;
        }
        if (viewing != null && !holdingSneak) {
            holdingSneak = true;
            leave(Minecraft.getInstance());
        }
        if (holdingSneak) {
            input.shiftKeyDown = false;
        }
    }

    public static void hand(RenderHandEvent event) {
        if (viewing != null) {
            event.setCanceled(true);
        }
    }

    public static void highlight(RenderHighlightEvent.Block event) {
        if (viewing != null) {
            event.setCanceled(true);
        }
    }

    public static void guiLayer(RenderGuiLayerEvent.Pre event) {
        if (viewing != null && event.getName().equals(VanillaGuiLayers.CROSSHAIR)) {
            event.setCanceled(true);
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        leave(Minecraft.getInstance());
        holdingSneak = false;
    }

    public static void overlay(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Viewing view = viewing;
        Minecraft minecraft = Minecraft.getInstance();
        if (view == null || minecraft.options.hideGui) {
            return;
        }
        Font font = minecraft.font;
        Component name = Component.translatable("screen.skyliners.passenger_screen.camera", view.camera + 1, Component.translatable(view.camera().label()));
        int textX = LABEL_X + LIGHT + LIGHT_GAP;
        graphics.fill(LABEL_X - BACKING_MARGIN, LABEL_Y - BACKING_MARGIN, textX + font.width(name) + BACKING_MARGIN, LABEL_Y + font.lineHeight + BACKING_MARGIN,
            BACKING);
        if (DrawingClock.wholeTicks() / BLINK_TICKS % 2 == 0) {
            int lightY = LABEL_Y + (font.lineHeight - LIGHT) / 2;
            graphics.fill(LABEL_X, lightY, LABEL_X + LIGHT, lightY + LIGHT, RECORDING);
        }
        graphics.drawString(font, name, textX, LABEL_Y, WHITE, false);
        Component hint = Component.translatable("screen.skyliners.passenger_screen.camera_hint",
            minecraft.options.keyUse.getTranslatedKeyMessage(), minecraft.options.keyShift.getTranslatedKeyMessage());
        graphics.drawCenteredString(font, hint, graphics.guiWidth() / 2, graphics.guiHeight() - HINT_Y, HINT);
    }
}
