package dev.skyliners.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.skyliners.SkylinersClientConfig;
import dev.skyliners.autopilot.EdgeOfSpace;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class ShootingStars {
    private static final double FROM = 500;
    private static final double FULL = 600;
    private static final int SLOT = 140;
    private static final int LATEST_START = 60;
    private static final float SHORTEST = 12;
    private static final float LONGEST = 20;
    private static final float SHORTEST_TAIL = 6;
    private static final float LONGEST_TAIL = 12;
    private static final float PATH = 1.5F;
    private static final float FLARE = 0.15F;
    private static final float FADE = 0.5F;
    private static final float SKY_LOWEST = 25;
    private static final float SKY_HIGHEST = 70;
    private static final float SKY_SHALLOWEST = 10;
    private static final float RIM_NEAREST = 1;
    private static final float RIM_FURTHEST = 5;
    private static final float RIM_SHALLOWEST = 5;
    private static final float RIM_STEEPEST = 25;
    private static final float FIREBALL_CHANCE = 0.1F;
    private static final float FIREBALL_WIDER = 2.2F;
    private static final float FIREBALL_LONGER = 1.4F;
    private static final int HEAD = 0xFFFFFF;
    private static final int TAIL = 0xA8C8FF;
    private static final int FIREBALL_HEAD = 0xE8FFE4;
    private static final int FIREBALL_TAIL = 0x52FF7C;
    private static final float DISTANCE = 100;
    private static final float WIDTH = 0.28F;
    private static final float GLOW = 1.1F;
    private static final float GLOW_OPACITY = 0.6F;
    private static final int TAIL_PIECES = 8;
    private static final int GLOW_PIECES = 10;
    private static final long SEED = 0x5407F1A3L;
    private static final long GOLDEN = 0x9E3779B97F4A7C15L;
    private static final long MIX_ONE = 0xBF58476D1CE4E5B9L;
    private static final long MIX_TWO = 0x94D049BB133111EBL;

    private static final Vector3f START = new Vector3f();
    private static final Vector3f HEADING = new Vector3f();
    private static final Vector3f SIDE = new Vector3f();
    private static final Vector3f AT = new Vector3f();
    private static final Vector3f ONWARD = new Vector3f();

    private enum Pick {
        START, LIFE, TAIL, FIREBALL, ROUND, HIGH, SLANT, SIDE
    }

    private ShootingStars() {
    }

    static void draw(Matrix4f pose, float partialTick, double height, double dip, float starlight) {
        float light = starlight * SpaceSky.ramp(height, FROM, FULL);
        if (light <= 0 || !SkylinersClientConfig.SHOOTING_STARS.get()) {
            return;
        }
        double time = DrawingClock.gameTime(partialTick);
        long slot = (long) Math.floor(time / SLOT);
        float lasts = Mth.lerp(share(slot, Pick.LIFE), SHORTEST, LONGEST);
        float age = (float) (time - slot * SLOT - share(slot, Pick.START) * LATEST_START) / lasts;
        if (age <= 0 || age >= 1) {
            return;
        }
        if (height < EdgeOfSpace.HEIGHT) {
            acrossSky(slot);
        } else {
            underRim(slot, dip);
        }
        boolean fireball = share(slot, Pick.FIREBALL) < FIREBALL_CHANCE;
        float wider = fireball ? FIREBALL_WIDER : 1;
        float tail = Mth.lerp(share(slot, Pick.TAIL), SHORTEST_TAIL, LONGEST_TAIL) * (fireball ? FIREBALL_LONGER : 1) * Mth.DEG_TO_RAD;
        float head = age * tail * PATH;
        int headColour = FastColor.ARGB32.opaque(fireball ? FIREBALL_HEAD : HEAD);
        int tailColour = FastColor.ARGB32.color(0, fireball ? FIREBALL_TAIL : TAIL);
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE, GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ZERO);
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, light * Math.min(1, age / FLARE) * Math.min(1, (1 - age) / FADE));
        BufferBuilder builder = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        drawTail(builder, pose, Math.max(0, head - tail), head, WIDTH * wider, headColour, tailColour);
        drawHead(builder, pose, head, GLOW * wider, headColour);
        BufferUploader.drawWithShader(builder.buildOrThrow());
    }

    private static void acrossSky(long slot) {
        float high = Mth.lerp(share(slot, Pick.HIGH), SKY_LOWEST, SKY_HIGHEST);
        float slant = Mth.lerp(share(slot, Pick.SLANT), SKY_SHALLOWEST, 180 - SKY_SHALLOWEST);
        aim(share(slot, Pick.ROUND) * Mth.TWO_PI, high * Mth.DEG_TO_RAD, -slant * Mth.DEG_TO_RAD);
    }

    private static void underRim(long slot, double dip) {
        float under = (float) dip + Mth.lerp(share(slot, Pick.HIGH), RIM_NEAREST, RIM_FURTHEST);
        float slant = Mth.lerp(share(slot, Pick.SLANT), RIM_SHALLOWEST, RIM_STEEPEST);
        float heading = share(slot, Pick.SIDE) < 0.5F ? slant : 180 - slant;
        aim(share(slot, Pick.ROUND) * Mth.TWO_PI, -under * Mth.DEG_TO_RAD, -heading * Mth.DEG_TO_RAD);
    }

    private static void aim(float round, float high, float heading) {
        float cosRound = Mth.cos(round);
        float sinRound = Mth.sin(round);
        float cosHigh = Mth.cos(high);
        float sinHigh = Mth.sin(high);
        float rising = Mth.sin(heading);
        START.set(cosHigh * cosRound, sinHigh, cosHigh * sinRound);
        HEADING.set(-sinRound, 0, cosRound).mul(Mth.cos(heading)).add(-sinHigh * cosRound * rising, cosHigh * rising, -sinHigh * sinRound * rising);
        SIDE.set(START).cross(HEADING);
    }

    private static void drawTail(BufferBuilder builder, Matrix4f pose, float back, float head, float width, int headColour, int tailColour) {
        for (int piece = 0; piece < TAIL_PIECES; piece++) {
            float behind = (float) piece / TAIL_PIECES;
            float ahead = (float) (piece + 1) / TAIL_PIECES;
            float from = Mth.lerp(behind, back, head);
            float to = Mth.lerp(ahead, back, head);
            int fromColour = FastColor.ARGB32.lerp(behind, tailColour, headColour);
            int toColour = FastColor.ARGB32.lerp(ahead, tailColour, headColour);
            tailVertex(builder, pose, from, -width * behind, fromColour);
            tailVertex(builder, pose, to, -width * ahead, toColour);
            tailVertex(builder, pose, to, width * ahead, toColour);
            tailVertex(builder, pose, from, -width * behind, fromColour);
            tailVertex(builder, pose, to, width * ahead, toColour);
            tailVertex(builder, pose, from, width * behind, fromColour);
        }
    }

    private static void tailVertex(BufferBuilder builder, Matrix4f pose, float along, float aside, int colour) {
        float cos = Mth.cos(along);
        float sin = Mth.sin(along);
        float x = (START.x * cos + HEADING.x * sin) * DISTANCE + SIDE.x * aside;
        float y = (START.y * cos + HEADING.y * sin) * DISTANCE + SIDE.y * aside;
        float z = (START.z * cos + HEADING.z * sin) * DISTANCE + SIDE.z * aside;
        builder.addVertex(pose, x, y, z).setColor(colour);
    }

    private static void drawHead(BufferBuilder builder, Matrix4f pose, float head, float radius, int colour) {
        float cos = Mth.cos(head);
        float sin = Mth.sin(head);
        AT.set(HEADING).mul(sin).add(START.x * cos, START.y * cos, START.z * cos).mul(DISTANCE);
        ONWARD.set(HEADING).mul(cos).sub(START.x * sin, START.y * sin, START.z * sin);
        int middle = FastColor.ARGB32.color(Math.round(GLOW_OPACITY * 255), colour);
        int edge = FastColor.ARGB32.color(0, colour);
        for (int piece = 0; piece < GLOW_PIECES; piece++) {
            builder.addVertex(pose, AT.x, AT.y, AT.z).setColor(middle);
            glowVertex(builder, pose, Mth.TWO_PI * piece / GLOW_PIECES, radius, edge);
            glowVertex(builder, pose, Mth.TWO_PI * (piece + 1) / GLOW_PIECES, radius, edge);
        }
    }

    private static void glowVertex(BufferBuilder builder, Matrix4f pose, float round, float radius, int colour) {
        float on = Mth.cos(round) * radius;
        float aside = Mth.sin(round) * radius;
        builder.addVertex(pose, AT.x + ONWARD.x * on + SIDE.x * aside, AT.y + ONWARD.y * on + SIDE.y * aside, AT.z + ONWARD.z * on + SIDE.z * aside)
            .setColor(colour);
    }

    private static float share(long slot, Pick pick) {
        return (mix(mix(slot + SEED) + pick.ordinal()) >>> 40) * 0x1.0p-24F;
    }

    private static long mix(long value) {
        long mixed = value + GOLDEN;
        mixed = (mixed ^ (mixed >>> 30)) * MIX_ONE;
        mixed = (mixed ^ (mixed >>> 27)) * MIX_TWO;
        return mixed ^ (mixed >>> 31);
    }
}
