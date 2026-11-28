package dev.skyliners.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.FogShape;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.autopilot.EdgeOfSpace;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SpaceSky {
    private static final double SPACE_FROM = 400;
    private static final double DOME_OPAQUE = 600;
    private static final double[] SKY_HEIGHTS = {320, 600, 900, 1200};
    private static final int[] SKY_COLOURS = {0x78A7FF, 0x2E58B8, 0x0E1C52, 0x020306};
    private static final double STARS_FROM = 500;
    private static final double STARS_OUT = EdgeOfSpace.HEIGHT;
    private static final float STARS_BRIGHTEST = 0.9F;
    private static final double CLOUDS_FROM = 500;
    private static final double CLOUDS_GONE = 800;
    private static final double PLANET_FULL = 800;
    private static final float SPACE_FOG_FROM = 480;
    private static final float SPACE_FOG_TO = 560;
    private static final int PLANET = 0x3D6A99;
    private static final float PLANET_NIGHT = 0.06F;
    private static final int GLOW = 0x6FB4FF;
    private static final float GLOW_NIGHT = 0.25F;
    private static final float GLOW_PEAK = 0.8F;
    private static final double GLOW_UNDER = 3;
    private static final double GLOW_OVER = 8;
    private static final double DIP_FROM = 2;
    private static final double DIP_A_BLOCK = 12.0 / 800;
    private static final double DIP_MOST = 20;
    private static final int SUN = 0xFFFCF0;
    private static final float SUN_CORE = 12;
    private static final float SUN_GLOW = 32;
    private static final float SUN_GLOW_OPACITY = 0.35F;
    private static final float[][] SUN_SQUARE = {{-1, -1}, {1, -1}, {1, 1}, {-1, -1}, {1, 1}, {-1, 1}};
    private static final float MOON_SIZE = 20;
    private static final ResourceLocation MOON = ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png");
    private static final float SKY_DISTANCE = 100;
    private static final float DOME_SIZE = 50;
    private static final float PLANET_DEPTH = 2;
    private static final float GLOW_DISTANCE = 4;
    private static final int RIM_PIECES = 64;
    private static final int SUN_PIECES = 16;
    private static final long GAME_STARS_SEED = 10842;
    private static final int GAME_STARS = 1500;
    private static final float GAME_STAR_SIZE = 0.15F;
    private static final float GAME_STAR_SPREAD = 0.1F;
    private static final long FAINT_STARS_SEED = 0x5ACE5EEDL;
    private static final int FAINT_STARS = 2500;
    private static final float FAINT_STAR_SIZE = 0.07F;
    private static final float FAINT_STAR_SPREAD = 0.06F;
    private static final float FAINT_STAR_LIGHT = 0.25F;
    private static final float FAINT_STAR_LIGHT_SPREAD = 0.35F;
    private static final int[][] DOME_FACES = {{0, 2, 6, 4}, {1, 5, 7, 3}, {0, 1, 5, 4}, {2, 6, 7, 3}, {0, 1, 3, 2}, {4, 6, 7, 5}};

    @Nullable
    private static VertexBuffer dome;
    @Nullable
    private static VertexBuffer stars;
    private static boolean fadingClouds;

    private SpaceSky() {
    }

    public static void sky(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        Camera camera = event.getCamera();
        ClientLevel level = shownFor(camera);
        if (level == null) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double height = camera.getPosition().y;
        float opacity = ramp(height, SPACE_FROM, DOME_OPAQUE);
        float day = daylight(level, partialTick);
        float[] fogColour = RenderSystem.getShaderFogColor();
        float planetRed = fogColour[0];
        float planetGreen = fogColour[1];
        float planetBlue = fogColour[2];
        float fogStart = RenderSystem.getShaderFogStart();
        float fogEnd = RenderSystem.getShaderFogEnd();
        FogShape fogShape = RenderSystem.getShaderFogShape();
        FogRenderer.setupNoFog();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        Matrix4f pose = event.getModelViewMatrix();
        Matrix4f projection = event.getProjectionMatrix();
        float starlight = Math.max(STARS_BRIGHTEST * ramp(height, STARS_FROM, STARS_OUT), level.getStarBrightness(partialTick));
        drawDome(pose, projection, SolarFlare.tinted(skyAt(height).scale(day), partialTick), opacity);
        drawHeavens(pose, projection, level, partialTick, starlight, opacity);
        double dip = Math.min(DIP_MOST, DIP_FROM + (height - SPACE_FROM) * DIP_A_BLOCK);
        drawPlanet(pose, dip, planetRed, planetGreen, planetBlue);
        drawGlow(pose, dip, Math.max(day, GLOW_NIGHT), opacity);
        Aurora.draw(pose, partialTick, height, dip, day);
        ShootingStars.draw(pose, partialTick, height, dip, starsShown(starlight, opacity));
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.setShaderFogStart(fogStart);
        RenderSystem.setShaderFogEnd(fogEnd);
        RenderSystem.setShaderFogShape(fogShape);
    }

    public static void fog(ViewportEvent.ComputeFogColor event) {
        Camera camera = event.getCamera();
        ClientLevel level = shownFor(camera);
        if (level == null) {
            return;
        }
        float share = ramp(camera.getPosition().y, SPACE_FROM, PLANET_FULL);
        Vec3 planet = Vec3.fromRGB24(PLANET).scale(Math.max(daylight(level, (float) event.getPartialTick()), PLANET_NIGHT));
        event.setRed(Mth.lerp(share, event.getRed(), (float) planet.x));
        event.setGreen(Mth.lerp(share, event.getGreen(), (float) planet.y));
        event.setBlue(Mth.lerp(share, event.getBlue(), (float) planet.z));
    }

    public static void fogOut(ViewportEvent.RenderFog event) {
        Camera camera = event.getCamera();
        ClientLevel level = shownFor(camera);
        if (level == null || event.getMode() != FogRenderer.FogMode.FOG_TERRAIN) {
            return;
        }
        if (camera.getPosition().y - level.getMaxBuildHeight() > Minecraft.getInstance().gameRenderer.getDepthFar()) {
            event.setNearPlaneDistance(SPACE_FOG_FROM);
            event.setFarPlaneDistance(SPACE_FOG_TO);
            event.setCanceled(true);
        }
    }

    public static void fadeClouds(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        float shown = cloudsShown(event.getCamera());
        if (shown < 1) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, shown);
            fadingClouds = true;
        }
    }

    public static void cloudsFaded(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (fadingClouds && (stage == RenderLevelStageEvent.Stage.AFTER_WEATHER || stage == RenderLevelStageEvent.Stage.AFTER_LEVEL)) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            fadingClouds = false;
        }
    }

    public static boolean cloudsGone(Camera camera) {
        return cloudsShown(camera) <= 0;
    }

    private static float cloudsShown(Camera camera) {
        return shownFor(camera) == null ? 1 : 1 - ramp(camera.getPosition().y, CLOUDS_FROM, CLOUDS_GONE);
    }

    @Nullable
    private static ClientLevel shownFor(Camera camera) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null || camera.getPosition().y < SPACE_FROM || !SkylinersClientConfig.SPACE_SKY.get()) {
            return null;
        }
        boolean overworldSky = level.effects().skyType() == DimensionSpecialEffects.SkyType.NORMAL;
        boolean seesSky = camera.getFluidInCamera() == FogType.NONE && !blinded(camera) && !minecraft.gui.getBossOverlay().shouldCreateWorldFog();
        return overworldSky && seesSky ? level : null;
    }

    private static boolean blinded(Camera camera) {
        return camera.getEntity() instanceof LivingEntity seeing && (seeing.hasEffect(MobEffects.BLINDNESS) || seeing.hasEffect(MobEffects.DARKNESS));
    }

    private static float daylight(ClientLevel level, float partialTick) {
        return Mth.clamp(Mth.cos(level.getTimeOfDay(partialTick) * (float) (Math.PI * 2)) * 2.0F + 0.5F, 0.0F, 1.0F);
    }

    static float ramp(double height, double from, double to) {
        float along = (float) Mth.clamp((height - from) / (to - from), 0, 1);
        return along * along * (3 - 2 * along);
    }

    static Vec3 skyAt(double height) {
        for (int key = 1; key < SKY_HEIGHTS.length; key++) {
            if (height <= SKY_HEIGHTS[key]) {
                double along = Mth.clamp((height - SKY_HEIGHTS[key - 1]) / (SKY_HEIGHTS[key] - SKY_HEIGHTS[key - 1]), 0, 1);
                return Vec3.fromRGB24(SKY_COLOURS[key - 1]).lerp(Vec3.fromRGB24(SKY_COLOURS[key]), along);
            }
        }
        return Vec3.fromRGB24(SKY_COLOURS[SKY_COLOURS.length - 1]);
    }

    private static void drawDome(Matrix4f pose, Matrix4f projection, Vec3 colour, float opacity) {
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor((float) colour.x, (float) colour.y, (float) colour.z, opacity);
        VertexBuffer buffer = dome();
        buffer.bind();
        buffer.drawWithShader(pose, projection, GameRenderer.getPositionShader());
        VertexBuffer.unbind();
    }

    private static void drawHeavens(Matrix4f view, Matrix4f projection, ClientLevel level, float partialTick, float starlight, float opacity) {
        PoseStack pose = new PoseStack();
        pose.mulPose(view);
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F));
        pose.mulPose(Axis.XP.rotationDegrees(level.getTimeOfDay(partialTick) * 360.0F));
        Matrix4f turned = pose.last().pose();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ZERO);
        drawStars(turned, projection, starlight, opacity);
        drawSun(turned, opacity, partialTick);
        drawMoon(turned, level.getMoonPhase(), opacity);
    }

    private static float starsShown(float light, float opacity) {
        float share = light / STARS_BRIGHTEST;
        return share * share * opacity;
    }

    private static void drawStars(Matrix4f pose, Matrix4f projection, float light, float opacity) {
        if (light <= 0) {
            return;
        }
        RenderSystem.setShaderColor(light, light, light, light * opacity);
        VertexBuffer buffer = stars();
        buffer.bind();
        buffer.drawWithShader(pose, projection, GameRenderer.getPositionColorShader());
        VertexBuffer.unbind();
    }

    private static void drawSun(Matrix4f pose, float opacity, float partialTick) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, opacity);
        float flare = SolarFlare.strength(partialTick);
        int colour = FastColor.ARGB32.lerp(flare, FastColor.ARGB32.opaque(SUN), FastColor.ARGB32.opaque(SolarFlare.FLARING)) & 0xFFFFFF;
        float coreSize = SUN_CORE * (1 + SolarFlare.SWELLS * flare);
        int core = FastColor.ARGB32.opaque(colour);
        int glowing = FastColor.ARGB32.color(Math.round(SUN_GLOW_OPACITY * 255), colour);
        int faded = FastColor.ARGB32.color(0, colour);
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int piece = 0; piece < SUN_PIECES; piece++) {
            double from = Math.PI * 2 * piece / SUN_PIECES;
            double to = Math.PI * 2 * (piece + 1) / SUN_PIECES;
            builder.addVertex(pose, 0, SKY_DISTANCE, 0).setColor(glowing);
            builder.addVertex(pose, (float) Math.cos(from) * SUN_GLOW, SKY_DISTANCE, (float) Math.sin(from) * SUN_GLOW).setColor(faded);
            builder.addVertex(pose, (float) Math.cos(to) * SUN_GLOW, SKY_DISTANCE, (float) Math.sin(to) * SUN_GLOW).setColor(faded);
        }
        for (float[] corner : SUN_SQUARE) {
            builder.addVertex(pose, corner[0] * coreSize, SKY_DISTANCE, corner[1] * coreSize).setColor(core);
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
        SolarFlare.draw(pose, SUN_CORE, SUN_GLOW, SKY_DISTANCE, opacity, partialTick);
    }

    private static void drawMoon(Matrix4f pose, int phase, float opacity) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, MOON);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, opacity);
        float left = (phase % 4) / 4.0F;
        float top = (phase / 4 % 2) / 2.0F;
        float right = left + 0.25F;
        float bottom = top + 0.5F;
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        builder.addVertex(pose, -MOON_SIZE, -SKY_DISTANCE, MOON_SIZE).setUv(right, bottom);
        builder.addVertex(pose, MOON_SIZE, -SKY_DISTANCE, MOON_SIZE).setUv(left, bottom);
        builder.addVertex(pose, MOON_SIZE, -SKY_DISTANCE, -MOON_SIZE).setUv(left, top);
        builder.addVertex(pose, -MOON_SIZE, -SKY_DISTANCE, -MOON_SIZE).setUv(right, top);
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private static void drawPlanet(Matrix4f pose, double dip, float red, float green, float blue) {
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionShader);
        RenderSystem.setShaderColor(red, green, blue, 1.0F);
        float rim = (float) (PLANET_DEPTH / Math.tan(Math.toRadians(dip)));
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION);
        builder.addVertex(pose, 0, -PLANET_DEPTH, 0);
        for (int piece = 0; piece <= RIM_PIECES; piece++) {
            double round = Math.PI * 2 * piece / RIM_PIECES;
            builder.addVertex(pose, (float) Math.cos(round) * rim, -PLANET_DEPTH, (float) Math.sin(round) * rim);
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private static void drawGlow(Matrix4f pose, double dip, float light, float opacity) {
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ZERO);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(light, light, light, opacity);
        int lit = FastColor.ARGB32.color(Math.round(GLOW_PEAK * 255), GLOW);
        int faded = FastColor.ARGB32.color(0, GLOW);
        float under = elevation(-dip - GLOW_UNDER);
        float rim = elevation(-dip);
        float over = elevation(-dip + GLOW_OVER);
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int piece = 0; piece < RIM_PIECES; piece++) {
            double from = Math.PI * 2 * piece / RIM_PIECES;
            double to = Math.PI * 2 * (piece + 1) / RIM_PIECES;
            float x0 = (float) Math.cos(from) * GLOW_DISTANCE;
            float z0 = (float) Math.sin(from) * GLOW_DISTANCE;
            float x1 = (float) Math.cos(to) * GLOW_DISTANCE;
            float z1 = (float) Math.sin(to) * GLOW_DISTANCE;
            builder.addVertex(pose, x0, under, z0).setColor(faded);
            builder.addVertex(pose, x1, under, z1).setColor(faded);
            builder.addVertex(pose, x1, rim, z1).setColor(lit);
            builder.addVertex(pose, x0, rim, z0).setColor(lit);
            builder.addVertex(pose, x0, rim, z0).setColor(lit);
            builder.addVertex(pose, x1, rim, z1).setColor(lit);
            builder.addVertex(pose, x1, over, z1).setColor(faded);
            builder.addVertex(pose, x0, over, z0).setColor(faded);
        }
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private static float elevation(double degrees) {
        return (float) (GLOW_DISTANCE * Math.tan(Math.toRadians(degrees)));
    }

    private static VertexBuffer dome() {
        if (dome == null) {
            dome = upload(box());
        }
        return dome;
    }

    private static MeshData box() {
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (int[] face : DOME_FACES) {
            for (int corner : face) {
                builder.addVertex((corner & 1) == 0 ? -DOME_SIZE : DOME_SIZE, (corner & 2) == 0 ? -DOME_SIZE : DOME_SIZE,
                    (corner & 4) == 0 ? -DOME_SIZE : DOME_SIZE);
            }
        }
        return builder.buildOrThrow();
    }

    private static VertexBuffer stars() {
        if (stars == null) {
            BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            scatter(builder, RandomSource.create(GAME_STARS_SEED), GAME_STARS, GAME_STAR_SIZE, GAME_STAR_SPREAD, 1, 0);
            scatter(builder, RandomSource.create(FAINT_STARS_SEED), FAINT_STARS, FAINT_STAR_SIZE, FAINT_STAR_SPREAD, FAINT_STAR_LIGHT,
                FAINT_STAR_LIGHT_SPREAD);
            stars = upload(builder.buildOrThrow());
        }
        return stars;
    }

    private static void scatter(BufferBuilder builder, RandomSource random, int tries, float size, float sizeSpread, float light, float lightSpread) {
        for (int each = 0; each < tries; each++) {
            float x = random.nextFloat() * 2.0F - 1.0F;
            float y = random.nextFloat() * 2.0F - 1.0F;
            float z = random.nextFloat() * 2.0F - 1.0F;
            float half = size + random.nextFloat() * sizeSpread;
            float length = Mth.lengthSquared(x, y, z);
            if (length <= 0.010000001F || length >= 1.0F) {
                continue;
            }
            Vector3f toward = new Vector3f(x, y, z).normalize(SKY_DISTANCE);
            float turn = (float) (random.nextDouble() * (float) Math.PI * 2.0);
            float shade = lightSpread > 0 ? light + random.nextFloat() * lightSpread : light;
            star(builder, toward, half, turn, shade);
        }
    }

    private static void star(BufferBuilder builder, Vector3f toward, float half, float turn, float shade) {
        Quaternionf facing = new Quaternionf().rotateTo(new Vector3f(0.0F, 0.0F, -1.0F), toward).rotateZ(turn);
        int colour = FastColor.ARGB32.colorFromFloat(1.0F, shade, shade, shade);
        builder.addVertex(toward.add(new Vector3f(half, -half, 0.0F).rotate(facing))).setColor(colour);
        builder.addVertex(toward.add(new Vector3f(half, half, 0.0F).rotate(facing))).setColor(colour);
        builder.addVertex(toward.add(new Vector3f(-half, half, 0.0F).rotate(facing))).setColor(colour);
        builder.addVertex(toward.add(new Vector3f(-half, -half, 0.0F).rotate(facing))).setColor(colour);
    }

    private static VertexBuffer upload(MeshData mesh) {
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(mesh);
        VertexBuffer.unbind();
        return buffer;
    }
}
