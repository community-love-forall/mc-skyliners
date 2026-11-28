package dev.skyliners.client;

import dev.skyliners.item.LaserFire;
import dev.skyliners.turret.LaserCannonBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

public final class GunnerView {
    private static final float LOCK_VOLUME = 0.45F;
    private static final float LOCK_PITCH = 2.0F;
    private static final float DRY_VOLUME = 0.6F;
    private static final float DRY_PITCH = 1.4F;

    @Nullable
    private static Gunning gunning;

    private GunnerView() {
    }

    private static final class Gunning {
        final LaserCannonBlockEntity cannon;
        final Lens lens;
        final CameraType cameraType;
        float roll;
        boolean locked;
        int lockedTicks;
        int sinceRock = Integer.MAX_VALUE / 2;
        boolean triggerHeld;
        boolean rocketsHeld;

        Gunning(LaserCannonBlockEntity cannon, Lens lens, CameraType cameraType) {
            this.cannon = cannon;
            this.lens = lens;
            this.cameraType = cameraType;
        }
    }

    @Nullable
    static LaserCannonBlockEntity cannon() {
        return gunning == null ? null : gunning.cannon;
    }

    static boolean locked() {
        return gunning != null && gunning.locked;
    }

    static int lockedTicks() {
        return gunning != null && gunning.locked ? gunning.lockedTicks : 0;
    }

    @Nullable
    public static LaserCannonBlockEntity.Sighting sighting() {
        Gunning view = gunning;
        return view == null ? null
            : new LaserCannonBlockEntity.Sighting(view.lens.getEyePosition(), view.lens.getLookAngle(), view.locked, view.cannon.rockets(), view.cannon.loading(0));
    }

    static boolean held() {
        LaserCannonBlockEntity cannon = cannon();
        return cannon != null && cannon.held();
    }

    public static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean gettingUp = minecraft.options.keyShift.isDown();
        LaserCannonBlockEntity cannon = player == null || gettingUp ? null : GunnerControls.cannon(player);
        Gunning view = gunning;
        if (view != null && (cannon != view.cannon || minecraft.getCameraEntity() != view.lens)) {
            leave(minecraft);
        }
        if (gunning == null && cannon != null && minecraft.getCameraEntity() == player) {
            enter(minecraft, player, cannon);
        }
        view = gunning;
        if (view == null || player == null) {
            return;
        }
        if (!minecraft.options.getCameraType().isFirstPerson()) {
            minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        }
        look(minecraft, player, view);
        dryClick(minecraft, view);
    }

    private static void enter(Minecraft minecraft, LocalPlayer player, LaserCannonBlockEntity cannon) {
        Gunning view = new Gunning(cannon, new Lens(player.level(), 0), minecraft.options.getCameraType());
        place(view, player, minecraft.getTimer().getGameTimeDeltaPartialTick(true));
        gunning = view;
        minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        minecraft.setCameraEntity(view.lens);
    }

    private static void leave(Minecraft minecraft) {
        Gunning view = gunning;
        if (view == null) {
            return;
        }
        gunning = null;
        if (minecraft.getCameraEntity() == view.lens && minecraft.player != null) {
            minecraft.options.setCameraType(view.cameraType);
            minecraft.setCameraEntity(minecraft.player);
        }
    }

    private static void place(Gunning view, LocalPlayer player, float partialTick) {
        float yRot = player.getViewYRot(partialTick);
        float xRot = player.getViewXRot(partialTick);
        Vec3 sight = view.cannon.sight(yRot, xRot);
        Vec3 ahead = Vec3.directionFromRotation(xRot, yRot);
        Vec3 up = LaserCannonBlockEntity.sightUp(yRot, xRot);
        SableClient.View seen = SableClient.view(sight, ahead, up, partialTick);
        view.roll = seen == null ? view.lens.point(sight, ahead, up) : view.lens.point(seen.eye(), seen.forward(), seen.up());
    }

    private static void look(Minecraft minecraft, LocalPlayer player, Gunning view) {
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        Vec3 eye = view.lens.getEyePosition();
        Vec3 ahead = view.lens.getLookAngle();
        HitResult hit = LaserFire.trace(level, player, eye, ahead, LaserCannonBlockEntity.RANGE, entity -> !SableClient.isAboard(entity, view.cannon));
        boolean enemy = hit instanceof EntityHitResult struck && struck.getEntity() instanceof Enemy && struck.getEntity().isAlive();
        double rockReach = hit.getType() == HitResult.Type.MISS ? LaserCannonBlockEntity.ROCK_REACH : hit.getLocation().distanceTo(eye);
        view.sinceRock = SpaceWeatherSky.rockSighted(eye, ahead, rockReach) ? 0 : view.sinceRock + 1;
        boolean locked = enemy || view.sinceRock <= LaserCannonBlockEntity.ROCK_LOCK_HOLDS;
        if (locked && !view.locked) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BIT.value(), LOCK_PITCH, LOCK_VOLUME));
        }
        view.lockedTicks = locked ? view.lockedTicks + 1 : 0;
        view.locked = locked;
    }

    private static void dryClick(Minecraft minecraft, Gunning view) {
        boolean free = minecraft.screen == null;
        boolean pulled = free && minecraft.options.keyAttack.isDown();
        boolean launching = free && view.cannon.pods() && minecraft.options.keyUse.isDown();
        boolean cannotFire = view.cannon.held() || view.cannon.overheated(0);
        boolean cannotLaunch = view.cannon.held() || view.cannon.rockets() == 0;
        if (pulled && !view.triggerHeld && cannotFire || launching && !view.rocketsHeld && cannotLaunch) {
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.DISPENSER_FAIL, DRY_PITCH, DRY_VOLUME));
        }
        view.triggerHeld = pulled;
        view.rocketsHeld = launching;
    }

    public static void frame(RenderFrameEvent.Pre event) {
        Gunning view = gunning;
        LocalPlayer player = Minecraft.getInstance().player;
        if (view != null && player != null) {
            place(view, player, event.getPartialTick().getGameTimeDeltaPartialTick(true));
        }
    }

    public static void angles(ViewportEvent.ComputeCameraAngles event) {
        Gunning view = gunning;
        if (view != null && event.getCamera().getEntity() == view.lens) {
            event.setRoll(event.getRoll() + view.roll);
        }
    }

    public static void hand(RenderHandEvent event) {
        if (gunning != null) {
            event.setCanceled(true);
        }
    }

    public static void highlight(RenderHighlightEvent.Block event) {
        if (gunning != null) {
            event.setCanceled(true);
        }
    }

    public static void guiLayer(RenderGuiLayerEvent.Pre event) {
        if (gunning != null && event.getName().equals(VanillaGuiLayers.CROSSHAIR)) {
            event.setCanceled(true);
        }
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        leave(Minecraft.getInstance());
    }
}
