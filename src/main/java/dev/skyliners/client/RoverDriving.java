package dev.skyliners.client;

import com.mojang.math.Axis;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.entity.Rover;
import dev.skyliners.item.RoverRemoteItem;
import dev.skyliners.rover.DriveRover;
import dev.skyliners.rover.RoverRoute;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.client.CameraType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

public final class RoverDriving {
    private static final double CAMERA_BACK = 5.5;
    private static final double LOOK_AT = 1.2;
    private static final double CLEAR_OF_BLOCKS = 0.3;
    private static final float CAMERA_PITCH = 18;
    private static final float LOWEST_PITCH = -10;
    private static final float HIGHEST_PITCH = 75;
    private static final float FOLLOWING = 0.12F;
    private static final int KEEPALIVE = 5;
    private static final int HOME_TICKS = 40;
    private static final int SETTING_OFF = 20;
    private static final double WARNING = 12;
    private static final int TONE_TICKS = 20;
    private static final float TONE_VOLUME = 0.6F;
    private static final float TONE_RISE = 0.5F;
    private static final float DANGER_PITCH = 0.6F;
    private static final double DANGER_REACH = 10;
    private static final int DANGER_LOOK = 10;
    private static final int BLINK_TICKS = 10;
    private static final int BARS = 4;
    private static final int BAR_WIDTH = 4;
    private static final int BAR_GAP = 2;
    private static final int BAR_TALLEST = 16;
    private static final int ARROW_LENGTH = 26;
    private static final int ARROW_HEAD = 12;
    private static final int ARROW_SHAFT = 3;
    private static final int ARROW_Y = 44;
    private static final int TRIANGLE = 26;
    private static final int TRIANGLE_X = 12;
    private static final int TRIANGLE_Y = 40;
    private static final int STROKE_FOOT = 8;
    private static final int DOT_TOP = 5;
    private static final int DOT_BOTTOM = 3;
    private static final int MARGIN = 10;
    private static final int BACKING_MARGIN = 4;
    private static final int LIGHT = 5;
    private static final int HINT_Y = 40;

    private static final int BACKING = 0x90000000;
    private static final int LIVE = 0xFF40E060;
    private static final int WHITE = 0xFFF2F6FB;
    private static final int HINT = 0xFFB8C4D0;
    private static final int AMBER = 0xFFFFB020;
    private static final int RED = 0xFFE03030;
    private static final int BAR_EMPTY = 0x60FFFFFF;

    @Nullable
    private static Driving driving;
    @Nullable
    private static Rover waiting;
    private static int waitingTicks;
    private static boolean holdingSneak;

    private RoverDriving() {
    }

    private static final class Driving {
        final Rover rover;
        final UUID id;
        final Lens lens;
        final CameraType cameraType;
        final float yRot;
        final float xRot;
        float heading;
        float lastHeading;
        float forward;
        float turn;
        boolean honk;
        int sinceSent;
        int homeTicks;
        int ticks;
        boolean danger;
        double fromHer;
        float toHer;

        Driving(Rover rover, Lens lens, CameraType cameraType, float yRot, float xRot) {
            this.rover = rover;
            this.id = rover.getUUID();
            this.lens = lens;
            this.cameraType = cameraType;
            this.yRot = yRot;
            this.xRot = xRot;
            this.heading = rover.getYRot();
            this.lastHeading = heading;
        }
    }

    public static void use(UUID id) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        Rover rover = level == null ? null : find(level, id);
        if (rover == null || driving != null) {
            return;
        }
        if (rover.state() == Rover.State.STOWED) {
            waiting = rover;
            waitingTicks = 0;
            return;
        }
        begin(minecraft, rover);
    }

    private static void begin(Minecraft minecraft, Rover rover) {
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        waiting = null;
        if (player == null || level == null || minecraft.getCameraEntity() != player) {
            return;
        }
        driving = new Driving(rover, new Lens(level, 0), minecraft.options.getCameraType(), player.getYRot(), player.getXRot());
        holdingSneak = true;
        place(driving, minecraft.getTimer().getGameTimeDeltaPartialTick(true));
        minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        minecraft.setCameraEntity(driving.lens);
        heard(level, driving, SkylinersRegistry.ROVER_START.get());
    }

    @Nullable
    private static Rover find(ClientLevel level, UUID id) {
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof Rover rover && id.equals(rover.getUUID())) {
                return rover;
            }
        }
        return null;
    }

    private static void leave(Minecraft minecraft) {
        Driving drive = driving;
        if (drive == null) {
            return;
        }
        driving = null;
        PacketDistributor.sendToServer(new DriveRover(drive.rover.getId(), 0, 0, false));
        minecraft.options.setCameraType(drive.cameraType);
        LocalPlayer player = minecraft.player;
        Entity camera = minecraft.getCameraEntity();
        if (player != null && (camera == drive.lens || camera == player)) {
            minecraft.setCameraEntity(player);
            player.setYRot(drive.yRot);
            player.setXRot(drive.xRot);
            player.yRotO = drive.yRot;
            player.xRotO = drive.xRot;
        }
        if (minecraft.level != null) {
            heard(minecraft.level, drive, SkylinersRegistry.ROVER_STOP.get());
        }
    }

    public static void lend(ClientTickEvent.Pre event) {
        Driving drive = driving;
        Minecraft minecraft = Minecraft.getInstance();
        if (drive == null || minecraft.player == null) {
            return;
        }
        if (minecraft.getCameraEntity() != drive.lens) {
            leave(minecraft);
            return;
        }
        minecraft.setCameraEntity(minecraft.player);
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (waiting != null) {
            waitFor(minecraft, waiting);
        }
        Driving drive = driving;
        if (drive == null) {
            return;
        }
        LocalPlayer player = minecraft.player;
        if (lost(minecraft, player, drive)) {
            leave(minecraft);
            return;
        }
        minecraft.setCameraEntity(drive.lens);
        drive.ticks++;
        drive.lastHeading = drive.heading;
        drive.heading += Mth.wrapDegrees(drive.rover.getYRot() - drive.heading) * FOLLOWING;
        steer(minecraft.options, drive);
        watch(minecraft, player, drive);
        if (!minecraft.options.getCameraType().isFirstPerson()) {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }
    }

    private static void waitFor(Minecraft minecraft, Rover rover) {
        if (rover.isRemoved() || ++waitingTicks > SETTING_OFF) {
            waiting = null;
        } else if (rover.state() != Rover.State.STOWED) {
            begin(minecraft, rover);
        }
    }

    private static boolean lost(Minecraft minecraft, @Nullable LocalPlayer player, Driving drive) {
        Entity camera = minecraft.getCameraEntity();
        if (player == null || !player.isAlive() || player.hurtTime > 0 || drive.rover.isRemoved() || player.level() != drive.rover.level()
            || camera != player && camera != drive.lens || !RoverRemoteItem.inHand(player, drive.id)) {
            return true;
        }
        drive.homeTicks = drive.rover.state() == Rover.State.STOWED ? drive.homeTicks + 1 : 0;
        return drive.homeTicks > HOME_TICKS;
    }

    private static void steer(Options options, Driving drive) {
        float forward = (options.keyUp.isDown() ? 1 : 0) - (options.keyDown.isDown() ? 1 : 0);
        float turn = (options.keyRight.isDown() ? 1 : 0) - (options.keyLeft.isDown() ? 1 : 0);
        boolean honk = options.keyJump.isDown();
        if (honk && !drive.honk && drive.rover.state() == Rover.State.OUT && drive.rover.level() instanceof ClientLevel level) {
            heard(level, drive, SkylinersRegistry.ROVER_HORN.get());
        }
        boolean changed = forward != drive.forward || turn != drive.turn || honk != drive.honk;
        if (changed || ++drive.sinceSent >= KEEPALIVE) {
            PacketDistributor.sendToServer(new DriveRover(drive.rover.getId(), forward, turn, honk));
            drive.sinceSent = 0;
        }
        drive.forward = forward;
        drive.turn = turn;
        drive.honk = honk;
    }

    private static void watch(Minecraft minecraft, LocalPlayer player, Driving drive) {
        Rover rover = drive.rover;
        Vec3 at = RoverRenderer.drawn(rover.level(), rover.position(), 1);
        Vec3 her = RoverRenderer.drawn(rover.level(), RoverRoute.hinge(rover.bay()), 1);
        drive.fromHer = Math.hypot(her.x - at.x, her.z - at.z);
        drive.toHer = (float) Math.toDegrees(Math.atan2(-(her.x - at.x), her.z - at.z));
        double edge = drive.fromHer - (rover.range() - WARNING);
        if (edge > 0 && drive.ticks % TONE_TICKS == 0) {
            float nearing = (float) Mth.clamp(edge / WARNING, 0, 1);
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SkylinersRegistry.ROVER_RANGE.get(), 1 + nearing * TONE_RISE, TONE_VOLUME));
        }
        if (drive.ticks % DANGER_LOOK == 0) {
            boolean danger = !player.level().getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(DANGER_REACH)).isEmpty();
            if (danger && !drive.danger) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SkylinersRegistry.ROVER_RANGE.get(), DANGER_PITCH));
            }
            drive.danger = danger;
        }
    }

    private static void heard(ClientLevel level, Driving drive, SoundEvent sound) {
        Vec3 at = RoverRenderer.drawn(level, drive.rover.position(), 1);
        level.playLocalSound(at.x, at.y, at.z, sound, SoundSource.NEUTRAL, 1.0F, 1.0F, false);
    }

    public static void frame(RenderFrameEvent.Pre event) {
        Driving drive = driving;
        if (drive != null) {
            place(drive, event.getPartialTick().getGameTimeDeltaPartialTick(true));
        }
    }

    private static void place(Driving drive, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        Rover rover = drive.rover;
        Vec3 target = RoverRenderer.drawn(rover.level(), rover.getPosition(partialTick), partialTick).add(0, LOOK_AT, 0);
        float swung = player == null ? 0 : player.getViewYRot(partialTick) - drive.yRot;
        float tilted = player == null ? 0 : player.getViewXRot(partialTick) - drive.xRot;
        float yaw = Mth.rotLerp(partialTick, drive.lastHeading, drive.heading) + swung;
        float pitch = Mth.clamp(CAMERA_PITCH + tilted, LOWEST_PITCH, HIGHEST_PITCH);
        Vec3 look = Vec3.directionFromRotation(pitch, yaw);
        Vec3 camera = target.subtract(look.scale(CAMERA_BACK));
        HitResult blocked = rover.level().clip(new ClipContext(target, camera, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, CollisionContext.empty()));
        if (blocked.getType() != HitResult.Type.MISS) {
            camera = blocked.getLocation().add(look.scale(CLEAR_OF_BLOCKS));
        }
        Lens lens = drive.lens;
        lens.setPos(camera);
        lens.xo = camera.x;
        lens.yo = camera.y;
        lens.zo = camera.z;
        lens.setYRot(yaw);
        lens.yRotO = yaw;
        lens.setXRot(pitch);
        lens.xRotO = pitch;
    }

    public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        if (driving != null) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    public static void movement(MovementInputUpdateEvent event) {
        Input input = event.getInput();
        if (driving != null) {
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
        if (driving != null && !holdingSneak) {
            holdingSneak = true;
            leave(Minecraft.getInstance());
        }
        if (holdingSneak) {
            input.shiftKeyDown = false;
        }
    }

    public static void hand(RenderHandEvent event) {
        if (driving != null) {
            event.setCanceled(true);
        }
    }

    public static void highlight(RenderHighlightEvent.Block event) {
        if (driving != null) {
            event.setCanceled(true);
        }
    }

    public static void guiLayer(RenderGuiLayerEvent.Pre event) {
        boolean hidden = event.getName().equals(VanillaGuiLayers.CROSSHAIR) || event.getName().equals(VanillaGuiLayers.SELECTED_ITEM_NAME);
        if (driving != null && hidden) {
            event.setCanceled(true);
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        leave(Minecraft.getInstance());
        waiting = null;
        holdingSneak = false;
    }

    public static void overlay(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Driving drive = driving;
        Minecraft minecraft = Minecraft.getInstance();
        if (drive == null || minecraft.options.hideGui) {
            return;
        }
        boolean blink = drive.ticks / BLINK_TICKS % 2 == 0;
        label(graphics, minecraft.font, blink);
        bars(graphics, drive);
        if (drive.fromHer > drive.rover.range() - WARNING && blink) {
            arrow(graphics, drive, minecraft.player == null ? 0 : minecraft.player.getViewYRot(deltaTracker.getGameTimeDeltaPartialTick(true)));
        }
        if (drive.danger && blink) {
            triangle(graphics);
        }
        Options options = minecraft.options;
        Component hint = Component.translatable("screen.skyliners.rover.hint", options.keyUp.getTranslatedKeyMessage(), options.keyLeft.getTranslatedKeyMessage(),
            options.keyDown.getTranslatedKeyMessage(), options.keyRight.getTranslatedKeyMessage(), options.keyJump.getTranslatedKeyMessage(),
            options.keyShift.getTranslatedKeyMessage());
        graphics.drawCenteredString(minecraft.font, hint, graphics.guiWidth() / 2, graphics.guiHeight() - HINT_Y, HINT);
    }

    private static void label(GuiGraphics graphics, Font font, boolean lit) {
        Component name = Component.translatable("screen.skyliners.rover.camera");
        int textX = MARGIN + LIGHT + BACKING_MARGIN;
        graphics.fill(MARGIN - BACKING_MARGIN, MARGIN - BACKING_MARGIN, textX + font.width(name) + BACKING_MARGIN, MARGIN + font.lineHeight + BACKING_MARGIN,
            BACKING);
        if (lit) {
            int lightY = MARGIN + (font.lineHeight - LIGHT) / 2;
            graphics.fill(MARGIN, lightY, MARGIN + LIGHT, lightY + LIGHT, LIVE);
        }
        graphics.drawString(font, name, textX, MARGIN, WHITE, false);
    }

    private static void bars(GuiGraphics graphics, Driving drive) {
        int lit = (int) Math.ceil(BARS * Mth.clamp(1 - drive.fromHer / drive.rover.range(), 0, 1));
        int colour = lit <= 1 ? RED : lit == 2 ? AMBER : LIVE;
        int right = graphics.guiWidth() - MARGIN;
        int left = right - BARS * (BAR_WIDTH + BAR_GAP) + BAR_GAP;
        graphics.fill(left - BACKING_MARGIN, MARGIN - BACKING_MARGIN, right + BACKING_MARGIN, MARGIN + BAR_TALLEST + BACKING_MARGIN, BACKING);
        for (int bar = 0; bar < BARS; bar++) {
            int x = left + bar * (BAR_WIDTH + BAR_GAP);
            int height = BAR_TALLEST * (bar + 1) / BARS;
            graphics.fill(x, MARGIN + BAR_TALLEST - height, x + BAR_WIDTH, MARGIN + BAR_TALLEST, bar < lit ? colour : BAR_EMPTY);
        }
    }

    private static void arrow(GuiGraphics graphics, Driving drive, float playerYaw) {
        float cameraYaw = drive.heading + playerYaw - drive.yRot;
        float turn = Mth.wrapDegrees(drive.toHer - cameraYaw);
        graphics.pose().pushPose();
        graphics.pose().translate(graphics.guiWidth() / 2F, ARROW_Y, 0);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(turn));
        graphics.fill(-ARROW_SHAFT, 0, ARROW_SHAFT, ARROW_LENGTH / 2, AMBER);
        for (int row = 0; row < ARROW_HEAD; row++) {
            int half = ARROW_HEAD - row;
            graphics.fill(-half, -row, half, -row + 1, AMBER);
        }
        graphics.pose().popPose();
    }

    private static void triangle(GuiGraphics graphics) {
        for (int row = 0; row < TRIANGLE; row++) {
            int half = row / 2 + 1;
            int x = TRIANGLE_X + TRIANGLE / 2;
            graphics.fill(x - half, TRIANGLE_Y + row, x + half, TRIANGLE_Y + row + 1, RED);
        }
        int middle = TRIANGLE_X + TRIANGLE / 2;
        int base = TRIANGLE_Y + TRIANGLE;
        graphics.fill(middle - 1, TRIANGLE_Y + TRIANGLE / 3, middle + 1, base - STROKE_FOOT, WHITE);
        graphics.fill(middle - 1, base - DOT_TOP, middle + 1, base - DOT_BOTTOM, WHITE);
    }
}
