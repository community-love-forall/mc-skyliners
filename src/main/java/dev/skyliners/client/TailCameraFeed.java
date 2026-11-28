package dev.skyliners.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.airframe.CameraSpot;
import dev.skyliners.block.CameraScreen;
import foundry.veil.api.client.render.VeilLevelPerspectiveRenderer;
import foundry.veil.api.client.render.framebuffer.AdvancedFbo;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntSupplier;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.slf4j.Logger;

public final class TailCameraFeed {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean SABLE = ModList.get().isLoaded("sable");
    private static final boolean VEIL = ModList.get().isLoaded("veil");
    private static final boolean SHADER_MODS = ModList.get().isLoaded("iris") || ModList.get().isLoaded("oculus");
    private static final double REACH = 32;
    private static final long FORGET_AFTER = 10_000;
    private static final long RETRY_AFTER = 5_000;
    private static final double LENS_ASPECT = 16 / 9.0;
    private static final float NEAR = 0.05F;
    private static final float FAR = 4;
    private static final double FOG_MARGIN = 64;

    private static final Map<Key, Feed> FEEDS = new HashMap<>();
    private static long frame;
    private static boolean drawing;
    private static boolean failed;
    @Nullable
    private static Lens lens;
    @Nullable
    private static Object irisApi;
    @Nullable
    private static Method shaderPackInUse;
    private static boolean irisLookedFor;

    private TailCameraFeed() {
    }

    private record Key(UUID airliner, CameraSpot camera) {
    }

    private static final class Feed {
        final CameraSpot camera;
        final ResourceLocation texture;
        @Nullable
        CameraMount mount;
        long mountDue;
        @Nullable
        Target target;
        long seenFrame;
        long seenAt;
        long drawDue;
        boolean ready;
        double circled;

        Feed(Key key, long now) {
            camera = key.camera();
            texture = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID,
                "tail_camera/" + key.airliner() + "/" + camera.name().toLowerCase(Locale.ROOT));
            mountDue = now;
            drawDue = now;
        }

        void free() {
            if (target != null) {
                target.free();
                target = null;
            }
            ready = false;
        }
    }

    @Nullable
    static <T extends BlockEntity & CameraScreen> ResourceLocation show(T screen) {
        Level level = screen.getLevel();
        if (drawing || level == null || !available()) {
            return null;
        }
        UUID airliner = SableClient.airliner(screen);
        if (airliner == null) {
            return null;
        }
        Key key = new Key(airliner, screen.camera());
        Feed feed = FEEDS.get(key);
        if (inSight(level, screen)) {
            long now = Util.getMillis();
            if (feed == null) {
                feed = new Feed(key, now);
                FEEDS.put(key, feed);
            }
            feed.seenFrame = frame;
            feed.seenAt = now;
            if (feed.mount == null && now - feed.mountDue >= 0) {
                feed.mountDue = now + RETRY_AFTER;
                SableClient.Frame airlinerFrame = SableClient.frame(screen);
                feed.mount = airlinerFrame != null
                    ? CameraMount.on(airlinerFrame, CameraSpot.scale(airlinerFrame.craft(), airlinerFrame.size()), feed.camera)
                    : null;
            }
        }
        return feed != null && feed.ready ? feed.texture : null;
    }

    private static boolean inSight(Level level, CameraScreen screen) {
        Minecraft minecraft = Minecraft.getInstance();
        Vec3 camera = minecraft.gameRenderer.getMainCamera().getPosition();
        Vec3 middle = screen.faceMiddle();
        Vec3 here = SableClient.toWorld(level, middle);
        if (here.distanceToSqr(camera) > REACH * REACH) {
            return false;
        }
        if (camera.subtract(here).dot(SableClient.toWorld(level, middle.add(screen.faceOut())).subtract(here)) <= 0) {
            return false;
        }
        double size = 2 * screen.faceReach();
        return minecraft.levelRenderer.getFrustum().isVisible(AABB.ofSize(here, size, size, size));
    }

    private static boolean available() {
        return SABLE && VEIL && !failed && SkylinersClientConfig.TAIL_CAMERA_FEED.get() && !Minecraft.useShaderTransparency() && !shadersInUse();
    }

    private static boolean shadersInUse() {
        if (!SHADER_MODS) {
            return false;
        }
        if (!irisLookedFor) {
            irisLookedFor = true;
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                irisApi = api.getMethod("getInstance").invoke(null);
                shaderPackInUse = api.getMethod("isShaderPackInUse");
            } catch (ReflectiveOperationException | RuntimeException | LinkageError unreachable) {
                irisApi = null;
                shaderPackInUse = null;
            }
        }
        if (irisApi == null || shaderPackInUse == null) {
            return true;
        }
        try {
            return !Boolean.FALSE.equals(shaderPackInUse.invoke(irisApi));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unreachable) {
            return true;
        }
    }

    public static void frame(RenderFrameEvent.Pre event) {
        frame++;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || !available()) {
            forget();
            return;
        }
        long now = Util.getMillis();
        Iterator<Feed> feeds = FEEDS.values().iterator();
        while (feeds.hasNext()) {
            Feed feed = feeds.next();
            if (now - feed.seenAt > FORGET_AFTER) {
                feed.free();
                feeds.remove();
            }
        }
        if (minecraft.isPaused()) {
            return;
        }
        Feed due = null;
        float ticks = event.getPartialTick().getGameTimeDeltaTicks();
        for (Feed feed : FEEDS.values()) {
            feed.circled += ticks;
            if (feed.mount != null && feed.seenFrame >= frame - 1 && now - feed.drawDue >= 0 && (due == null || feed.drawDue - due.drawDue < 0)) {
                due = feed;
            }
        }
        if (due != null) {
            draw(minecraft, due, event.getPartialTick(), now);
        }
    }

    private static void draw(Minecraft minecraft, Feed feed, DeltaTracker deltaTracker, long now) {
        LevelRenderer levelRenderer = minecraft.levelRenderer;
        SectionRenderDispatcher sections = levelRenderer.getSectionRenderDispatcher();
        SableClient.View view = feed.mount.view(deltaTracker.getGameTimeDeltaPartialTick(false), feed.circled);
        if (sections == null || view == null) {
            return;
        }
        if (lens == null || lens.level() != minecraft.level) {
            lens = new Lens(minecraft.level, 0);
        }
        int height = SkylinersClientConfig.TAIL_CAMERA_RESOLUTION.get();
        int width = (int) Math.round(height * TailCameraDisplayRenderer.ASPECT);
        GameRenderer gameRenderer = minecraft.gameRenderer;
        Vec3 sortedFor = sections.getCameraPosition();
        double sortedX = levelRenderer.xTransparentOld;
        double sortedY = levelRenderer.yTransparentOld;
        double sortedZ = levelRenderer.zTransparentOld;
        boolean panoramic = gameRenderer.isPanoramicMode();
        drawing = true;
        try {
            if (feed.target == null || !feed.target.fits(width, height)) {
                feed.free();
                feed.target = new Target(feed.texture, width, height);
            }
            levelRenderer.xTransparentOld = view.eye().x;
            levelRenderer.yTransparentOld = view.eye().y;
            levelRenderer.zTransparentOld = view.eye().z;
            gameRenderer.setPanoramicMode(true);
            float settled = Math.min(minecraft.options.getEffectiveRenderDistance(), SkylinersClientConfig.TAIL_CAMERA_RENDER_DISTANCE.get());
            float renderDistance = feed.mount.farthest() > 0 ? Math.max(settled, (float) ((feed.mount.farthest() + FOG_MARGIN) / 16)) : settled;
            Target target = feed.target;
            SableClient.withoutWaterOcclusion(() -> target.draw(lens, view, feed.camera, renderDistance, deltaTracker));
            feed.ready = true;
            feed.drawDue = now + 1000L / SkylinersClientConfig.TAIL_CAMERA_FPS.get();
        } catch (RuntimeException | LinkageError e) {
            failed = true;
            LOGGER.error("The tail camera display's picture could not be drawn; it stays off until the game is restarted", e);
        } finally {
            gameRenderer.setPanoramicMode(panoramic);
            levelRenderer.xTransparentOld = sortedX;
            levelRenderer.yTransparentOld = sortedY;
            levelRenderer.zTransparentOld = sortedZ;
            sections.setCamera(sortedFor);
            minecraft.getMainRenderTarget().bindWrite(true);
            FogRenderer.setupNoFog();
            RenderSystem.enableCull();
            drawing = false;
        }
        if (failed) {
            forget();
        }
    }

    private static void forget() {
        FEEDS.values().forEach(Feed::free);
        FEEDS.clear();
    }

    public static void loggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        forget();
        lens = null;
    }

    private static float fieldOfView(double aspect, CameraSpot camera) {
        double halfWidth = Math.tan(Math.toRadians(camera.fov()) / 2) * LENS_ASPECT;
        return (float) (2 * Math.atan(halfWidth / aspect));
    }

    private static final class Target {
        private final AdvancedFbo framebuffer;
        private final ResourceLocation texture;

        Target(ResourceLocation texture, int width, int height) {
            this.framebuffer = AdvancedFbo.withSize(width, height).addColorTextureBuffer().setDepthTextureBuffer().build(true);
            this.texture = texture;
            Minecraft.getInstance().getTextureManager().register(texture, new Picture(() -> framebuffer.getColorTextureAttachment(0).getId()));
        }

        boolean fits(int width, int height) {
            return framebuffer.getWidth() == width && framebuffer.getHeight() == height;
        }

        void draw(Entity lens, SableClient.View view, CameraSpot camera, float renderDistance, DeltaTracker deltaTracker) {
            Vector3f forward = view.forward().toVector3f().normalize();
            Vector3f up = view.up().toVector3f();
            up.sub(new Vector3f(forward).mul(up.dot(forward))).normalize();
            Vector3f right = new Vector3f(forward).cross(up);
            Quaternionf orientation = new Quaternionf().setFromNormalized(new Matrix3f(right, up, new Vector3f(forward).negate()));
            Quaternionf viewTurn = orientation.conjugate(new Quaternionf());
            Matrix4f modelView = new Matrix4f().rotation(viewTurn).rotate(viewTurn);
            float aspect = (float) framebuffer.getWidth() / framebuffer.getHeight();
            Matrix4f projection = new Matrix4f().perspective(fieldOfView(aspect, camera), aspect, NEAR, renderDistance * 16 * FAR);
            Vec3 eye = view.eye();
            VeilLevelPerspectiveRenderer.render(framebuffer, lens, modelView, projection, new Vector3d(eye.x, eye.y, eye.z), orientation, renderDistance,
                deltaTracker, false);
            framebuffer.bind(true);
            RenderSystem.colorMask(false, false, false, true);
            RenderSystem.clearColor(0, 0, 0, 1);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.colorMask(true, true, true, true);
        }

        void free() {
            Minecraft.getInstance().getTextureManager().release(texture);
            framebuffer.free();
        }
    }

    private static final class Picture extends AbstractTexture {
        private final IntSupplier id;

        Picture(IntSupplier id) {
            this.id = id;
        }

        @Override
        public int getId() {
            return id.getAsInt();
        }

        @Override
        public void load(ResourceManager resourceManager) {
        }
    }
}
