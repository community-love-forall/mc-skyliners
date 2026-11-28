package dev.skyliners.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.block.LookoutGlassBlock;
import dev.skyliners.block.LookoutGlassBlockEntity;
import dev.skyliners.lookout.LookoutSpot;
import javax.annotation.Nullable;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

public final class LookoutView {
    private static final float[] ZOOMS = {0.25F, 0.1F, 0.05F, 0.025F};
    private static final int FIRST_ZOOM = 1;
    private static final double REACH = 5;
    private static final double TURN_SHARE = 0.6;
    private static final double TURN_LEAST = 0.2;
    private static final double TURN_PER_VIEW = 1.25;
    private static final float ZOOM_VOLUME = 0.6F;
    private static final float ZOOM_PITCH = 0.9F;
    private static final float ZOOM_PITCH_STEP = 0.15F;
    private static final double MARCH_STEP = 0.5;
    private static final double SHIPS_REACH = 128;
    private static final int SMOKE_PUFFS = 6;
    private static final double SMOKE_STEP = 0.6;
    private static final double SMOKE_SPREAD = 0.4;
    private static final double SMOKE_RISE = 0.08;
    private static final float NOTHING_VOLUME = 0.6F;
    private static final float NOTHING_PITCH = 0.8F;
    private static final float FRAME_SCALE = 1.125F;
    private static final ResourceLocation FRAME = ResourceLocation.withDefaultNamespace("textures/misc/spyglass_scope.png");
    private static final int POLE = 11;
    private static final int CLOTH_LONG = 7;
    private static final int CLOTH_TALL = 5;
    private static final int NOTCH = 2;
    private static final int CROSS = 4;
    private static final int GREEN = 0xFF4CD964;
    private static final int RED = 0xFFE5484D;
    private static final int SHADE = 0xC0000000;
    private static final int BLACK = 0xFF000000;
    private static final int HINT_Y = 12;
    private static final int HINT = 0xFFE8E8E8;
    private static final int PIPS_Y = 40;
    private static final int PIP = 5;
    private static final int PIP_GAP = 4;
    private static final int PIP_LIT = 0xFFF0D060;
    private static final int PIP_DIM = 0x60FFFFFF;

    private static final float OUT_DOWN = 30;
    private static final float OUT_STEEPEST = 85;
    private static final float OUT_STEP = 5;

    @Nullable
    private static LookoutGlassBlockEntity looking;
    @Nullable
    private static Vec3 aim;
    private static int zoom = FIRST_ZOOM;
    private static double wheel;
    private static boolean useHeld;
    private static long markedAt = Long.MIN_VALUE;

    private LookoutView() {
    }

    static boolean lookingThrough(LookoutGlassBlockEntity glass) {
        return looking == glass;
    }

    public static void look(LookoutGlassBlockEntity glass) {
        Minecraft minecraft = Minecraft.getInstance();
        if (looking != null || minecraft.player == null || minecraft.level == null || !atGlass(minecraft.player, minecraft.level, glass)) {
            return;
        }
        looking = glass;
        useHeld = true;
        aim = null;
        zoom = FIRST_ZOOM;
        wheel = 0;
        lookOut(minecraft.player, minecraft.level, glass);
        minecraft.player.playSound(SoundEvents.SPYGLASS_USE, 1, 1);
    }

    private static void lookOut(LocalPlayer player, ClientLevel level, LookoutGlassBlockEntity glass) {
        Vec3 centre = glass.getBlockPos().getCenter();
        Direction facing = glass.getBlockState().getValue(LookoutGlassBlock.FACING);
        Vec3 out = SableClient.toWorld(level, centre.add(Vec3.atLowerCornerOf(facing.getNormal()))).subtract(SableClient.toWorld(level, centre));
        float yaw = (float) Math.toDegrees(Math.atan2(-out.x, out.z));
        float down = down(level, glass, player.getEyePosition(), yaw);
        player.setYRot(yaw);
        player.yRotO = yaw;
        player.setXRot(down);
        player.xRotO = down;
    }

    private static float down(ClientLevel level, LookoutGlassBlockEntity glass, Vec3 eye, float yaw) {
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.zeppelinFraming(level, glass.getBlockPos());
        BoundingBox own = autopilot != null ? autopilot.frame() : null;
        for (float down = OUT_DOWN; down < OUT_STEEPEST; down += OUT_STEP) {
            if (ground(level, eye, Vec3.directionFromRotation(down, yaw), own) != null) {
                return Math.min(OUT_STEEPEST, down + OUT_STEP);
            }
        }
        return OUT_STEEPEST;
    }

    private static void leave() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (looking != null && player != null) {
            player.playSound(SoundEvents.SPYGLASS_STOP_USING, 1, 1);
        }
        looking = null;
        aim = null;
    }

    public static void tick(ClientTickEvent.Post event) {
        LookoutGlassBlockEntity glass = looking;
        if (glass == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || !atGlass(player, level, glass) || minecraft.screen != null) {
            leave();
            return;
        }
        if (!minecraft.options.keyUse.isDown()) {
            useHeld = false;
        }
        AutopilotBlockEntity autopilot = AutopilotBlockEntity.zeppelinFraming(level, glass.getBlockPos());
        BoundingBox own = autopilot != null ? autopilot.frame() : null;
        aim = ground(level, player.getEyePosition(), player.getLookAngle(), own);
    }

    private static boolean atGlass(LocalPlayer player, ClientLevel level, LookoutGlassBlockEntity glass) {
        if (!player.isAlive() || glass.isRemoved() || glass.getLevel() != level) {
            return false;
        }
        Vec3 at = SableClient.toWorld(level, glass.getBlockPos().getCenter());
        return at.distanceTo(player.getEyePosition()) <= REACH;
    }

    @Nullable
    private static Vec3 ground(ClientLevel level, Vec3 eye, Vec3 look, @Nullable BoundingBox own) {
        for (double along = 0; along <= LookoutSpot.RANGE; along += MARCH_STEP) {
            Vec3 point = eye.add(look.scale(along));
            if (along <= SHIPS_REACH && inShip(level, point) || own != null && under(own, point)) {
                return null;
            }
            if (own != null && own.isInside(BlockPos.containing(point))) {
                continue;
            }
            int x = Mth.floor(point.x);
            int z = Mth.floor(point.z);
            if (!level.hasChunk(x >> 4, z >> 4)) {
                return null;
            }
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (point.y <= top) {
                return new Vec3(x + 0.5, top, z + 0.5);
            }
        }
        return null;
    }

    private static boolean under(BoundingBox frame, Vec3 point) {
        int x = Mth.floor(point.x);
        int z = Mth.floor(point.z);
        return point.y < frame.minY() && x >= frame.minX() && x <= frame.maxX() && z >= frame.minZ() && z <= frame.maxZ();
    }

    private static boolean inShip(ClientLevel level, Vec3 point) {
        for (SableClient.Around ship : SableClient.around(level, point, 1)) {
            if (inside(level, BlockPos.containing(ship.point()), ship.point())) {
                return true;
            }
        }
        return false;
    }

    private static boolean inside(ClientLevel level, BlockPos pos, Vec3 point) {
        BlockState state = level.getBlockState(pos);
        if (!state.canOcclude()) {
            return false;
        }
        VoxelShape shape = state.getShape(level, pos);
        return !shape.isEmpty() && shape.bounds().move(pos).contains(point);
    }

    private static void mark(LocalPlayer player, ClientLevel level, LookoutGlassBlockEntity glass) {
        Vec3 spot = aim;
        long now = level.getGameTime();
        if (markedAt != Long.MIN_VALUE && now >= markedAt && now - markedAt < LookoutGlassBlockEntity.SPOT_COOLDOWN) {
            return;
        }
        if (spot == null) {
            player.playSound(SoundEvents.DISPENSER_FAIL, NOTHING_VOLUME, NOTHING_PITCH);
            return;
        }
        markedAt = now;
        PacketDistributor.sendToServer(new LookoutSpot(glass.getBlockPos(), Mth.floor(spot.x), Mth.floor(spot.z)));
        for (int puff = 0; puff < SMOKE_PUFFS; puff++) {
            level.addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, spot.x + level.random.nextGaussian() * SMOKE_SPREAD,
                spot.y + puff * SMOKE_STEP, spot.z + level.random.nextGaussian() * SMOKE_SPREAD, 0, SMOKE_RISE, 0);
        }
    }

    public static void fov(ViewportEvent.ComputeFov event) {
        if (looking != null && event.usedConfiguredFov()) {
            event.setFOV(event.getFOV() * ZOOMS[zoom]);
        }
    }

    public static void turn(CalculatePlayerTurnEvent event) {
        if (looking != null) {
            double root = event.getMouseSensitivity() * TURN_SHARE + TURN_LEAST;
            double slower = Math.cbrt(1 / (TURN_PER_VIEW * ZOOMS[zoom]));
            event.setMouseSensitivity(Math.max(0, (root / slower - TURN_LEAST) / TURN_SHARE));
        }
    }

    public static void scroll(InputEvent.MouseScrollingEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (looking == null || player == null) {
            return;
        }
        event.setCanceled(true);
        wheel += event.getScrollDeltaY();
        int notches = (int) wheel;
        wheel -= notches;
        int next = Mth.clamp(zoom + notches, 0, ZOOMS.length - 1);
        if (next != zoom) {
            zoom = next;
            player.playSound(SoundEvents.SPYGLASS_USE, ZOOM_VOLUME, ZOOM_PITCH + ZOOM_PITCH_STEP * zoom);
        }
    }

    public static void input(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LookoutGlassBlockEntity glass = looking;
        if (glass == null) {
            return;
        }
        event.setCanceled(true);
        event.setSwingHand(false);
        if (event.isUseItem() && !useHeld && minecraft.player != null && minecraft.level != null) {
            useHeld = true;
            mark(minecraft.player, minecraft.level, glass);
        }
    }

    public static void movement(MovementInputUpdateEvent event) {
        Input input = event.getInput();
        if (looking != null && (input.forwardImpulse != 0 || input.leftImpulse != 0 || input.jumping || input.shiftKeyDown)) {
            leave();
        }
    }

    public static void hand(RenderHandEvent event) {
        if (looking != null) {
            event.setCanceled(true);
        }
    }

    public static void highlight(RenderHighlightEvent.Block event) {
        if (looking != null) {
            event.setCanceled(true);
        }
    }

    public static void guiLayer(RenderGuiLayerEvent.Pre event) {
        if (looking != null && event.getName().equals(VanillaGuiLayers.CROSSHAIR)) {
            event.setCanceled(true);
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        looking = null;
        aim = null;
    }

    public static void overlay(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (looking == null || minecraft.options.hideGui) {
            return;
        }
        frame(graphics);
        int x = graphics.guiWidth() / 2;
        int y = graphics.guiHeight() / 2;
        if (aim != null) {
            pennant(graphics, x, y);
        } else {
            cross(graphics, x, y);
        }
        Font font = minecraft.font;
        Component hint = Component.translatable("screen.skyliners.lookout.hint", minecraft.options.keyUse.getTranslatedKeyMessage(),
            minecraft.options.keyShift.getTranslatedKeyMessage());
        graphics.drawCenteredString(font, hint, x, HINT_Y, HINT);
        pips(graphics, x, graphics.guiHeight() - PIPS_Y);
    }

    private static void pips(GuiGraphics graphics, int x, int y) {
        int left = x - (ZOOMS.length * (PIP + PIP_GAP) - PIP_GAP) / 2;
        for (int step = 0; step < ZOOMS.length; step++) {
            int from = left + step * (PIP + PIP_GAP);
            graphics.fill(from - 1, y - 1, from + PIP + 1, y + PIP + 1, SHADE);
            graphics.fill(from, y, from + PIP, y + PIP, step <= zoom ? PIP_LIT : PIP_DIM);
        }
    }

    private static void frame(GuiGraphics graphics) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int size = Mth.floor(Math.min(width, height) * FRAME_SCALE);
        int left = (width - size) / 2;
        int top = (height - size) / 2;
        RenderSystem.enableBlend();
        graphics.blit(FRAME, left, top, 0, 0, size, size, size, size);
        RenderSystem.disableBlend();
        graphics.fill(0, 0, width, top, BLACK);
        graphics.fill(0, top + size, width, height, BLACK);
        graphics.fill(0, top, left, top + size, BLACK);
        graphics.fill(left + size, top, width, top + size, BLACK);
    }

    private static void pennant(GuiGraphics graphics, int x, int y) {
        graphics.fill(x - 1, y - POLE - 1, x + 2, y + 1, SHADE);
        graphics.fill(x + 1, y - POLE - 1, x + 2 + CLOTH_LONG, y - POLE + CLOTH_TALL + 1, SHADE);
        graphics.fill(x, y - POLE, x + 1, y + 1, GREEN);
        for (int row = 0; row < CLOTH_TALL; row++) {
            int fly = x + 1 + CLOTH_LONG - (row == CLOTH_TALL / 2 ? NOTCH : 0);
            graphics.fill(x + 1, y - POLE + row, fly, y - POLE + row + 1, GREEN);
        }
    }

    private static void cross(GuiGraphics graphics, int x, int y) {
        for (int step = -CROSS; step <= CROSS; step++) {
            graphics.fill(x + step - 1, y + step - 1, x + step + 2, y + step + 2, SHADE);
            graphics.fill(x + step - 1, y - step - 1, x + step + 2, y - step + 2, SHADE);
        }
        for (int step = -CROSS; step <= CROSS; step++) {
            graphics.fill(x + step, y + step, x + step + 1, y + step + 1, RED);
            graphics.fill(x + step, y - step, x + step + 1, y - step + 1, RED);
        }
    }
}
