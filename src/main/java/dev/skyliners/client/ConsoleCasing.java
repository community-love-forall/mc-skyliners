package dev.skyliners.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.skyliners.Skyliners;
import dev.skyliners.console.ConsoleShape;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

final class ConsoleCasing {
    private static final ResourceLocation CASING = block("console_casing");
    private static final ResourceLocation DECK = block("console_deck");
    private static final double STRIP_UNDER = 0.07;
    private static final double STRIP_TALL = 0.025;
    private static final double KICK_TALL = 0.09;
    private static final double PROUD = 0.003;
    private static final double BEZEL = 0.045;
    private static final double PLATE_MARGIN = 0.03;
    private static final double ROLLED_FROM = 0.7;
    private static final int STRIP = 0xFF46C8F0;
    private static final int KICK = 0xFF15171A;

    private ConsoleCasing() {
    }

    record Surface(Vec3 bottomLeft, Vec3 bottomRight, Vec3 topLeft, Vec3 topRight) {
        Vec3 bottomMiddle() {
            return bottomLeft.add(bottomRight).scale(0.5);
        }

        Vec3 topMiddle() {
            return topLeft.add(topRight).scale(0.5);
        }

        double width() {
            return Math.min(bottomLeft.distanceTo(bottomRight), topLeft.distanceTo(topRight));
        }

        double height() {
            return bottomMiddle().distanceTo(topMiddle());
        }

        Vec3 right() {
            return bottomRight.subtract(bottomLeft).normalize();
        }

        Vec3 up() {
            return topMiddle().subtract(bottomMiddle()).normalize();
        }

        Vec3 out() {
            return right().cross(up()).normalize();
        }

        Surface inset(double by) {
            Vec3 across = right().scale(by);
            Vec3 along = up().scale(by);
            return new Surface(bottomLeft.add(across).add(along), bottomRight.subtract(across).add(along), topLeft.add(across).subtract(along),
                topRight.subtract(across).subtract(along));
        }

        void push(PoseStack pose) {
            Vec3 origin = bottomMiddle();
            Vec3 x = right();
            Vec3 y = up();
            Vec3 z = out();
            pose.pushPose();
            pose.translate(origin.x, origin.y, origin.z);
            Matrix4f turn = new Matrix4f((float) x.x, (float) x.y, (float) x.z, 0, (float) y.x, (float) y.y, (float) y.z, 0,
                (float) z.x, (float) z.y, (float) z.z, 0, 0, 0, 0, 1);
            pose.last().pose().mul(turn);
            pose.last().normal().mul(new Matrix3f(turn));
        }
    }

    record Faces(Surface controls, Surface screen) {
    }

    static Faces draw(MultiBufferSource buffers, PoseStack.Pose pose, ConsoleShape shape, int light) {
        VertexConsumer solid = buffers.getBuffer(RenderType.entitySolid(TextureAtlas.LOCATION_BLOCKS));
        Painter painter = new Painter(solid, pose, light, shape.middle());
        return switch (shape.mount()) {
            case FLOOR -> desk(painter, shape);
            case WALL -> plate(painter, shape.facing());
            case CEILING -> wedge(painter, shape.facing());
        };
    }

    private static Faces desk(Painter painter, ConsoleShape shape) {
        double front = ConsoleShape.FRONT_TOP;
        double deskBack = ConsoleShape.DESK_BACK;
        double screenTop = ConsoleShape.SCREEN_TOP;
        double share = ConsoleShape.DESK_SHARE;
        Surface fascia = new Surface(at(shape, 0, 0, 0), at(shape, 1, 0, 0), at(shape, 0, 0, front), at(shape, 1, 0, front));
        Surface top = new Surface(at(shape, 0, 0, front), at(shape, 1, 0, front), at(shape, 0, share, deskBack), at(shape, 1, share, deskBack));
        Surface screen = new Surface(at(shape, 0, share, deskBack), at(shape, 1, share, deskBack), at(shape, 0, 1, screenTop), at(shape, 1, 1, screenTop));
        Surface back = new Surface(at(shape, 1, 1, 0), at(shape, 0, 1, 0), at(shape, 1, 1, screenTop), at(shape, 0, 1, screenTop));
        painter.face(CASING, fascia);
        painter.face(DECK, top);
        painter.face(CASING, screen);
        painter.face(CASING, back);
        painter.strip(fascia, front - STRIP_UNDER - STRIP_TALL, front - STRIP_UNDER, STRIP);
        painter.strip(fascia, 0, KICK_TALL, KICK);
        if (shape.leftEnd()) {
            side(painter, shape, 0, true);
        }
        if (shape.rightEnd()) {
            side(painter, shape, 1, false);
        }
        return new Faces(top.inset(BEZEL), screen.inset(BEZEL));
    }

    private static void side(Painter painter, ConsoleShape shape, double across, boolean left) {
        double share = ConsoleShape.DESK_SHARE;
        Vec3 frontFoot = at(shape, across, 0, 0);
        Vec3 frontTop = at(shape, across, 0, ConsoleShape.FRONT_TOP);
        Vec3 middleFoot = at(shape, across, share, 0);
        Vec3 middleTop = at(shape, across, share, ConsoleShape.DESK_BACK);
        Vec3 backFoot = at(shape, across, 1, 0);
        Vec3 backTop = at(shape, across, 1, ConsoleShape.SCREEN_TOP);
        if (left) {
            painter.face(CASING, new Surface(middleFoot, frontFoot, middleTop, frontTop));
            painter.face(CASING, new Surface(backFoot, middleFoot, backTop, middleTop));
        } else {
            painter.face(CASING, new Surface(frontFoot, middleFoot, frontTop, middleTop));
            painter.face(CASING, new Surface(middleFoot, backFoot, middleTop, backTop));
        }
    }

    private static Vec3 at(ConsoleShape shape, double across, double back, double height) {
        return shape.plan(across, back).add(0, height, 0);
    }

    private static Faces plate(Painter painter, Direction facing) {
        Vec3 out = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 right = Vec3.atLowerCornerOf(facing.getCounterClockWise().getNormal());
        Vec3 middle = new Vec3(0.5, 0.5, 0.5);
        double half = 0.5 - PLATE_MARGIN;
        Vec3 face = middle.add(out.scale(-0.5 + ConsoleShape.PLATE_DEPTH));
        Vec3 wall = middle.add(out.scale(-0.5));
        Surface front = box(face, right, half);
        painter.face(CASING, front);
        Surface back = box(wall, right, half);
        painter.face(CASING, new Surface(front.topLeft(), front.topRight(), back.topLeft(), back.topRight()));
        painter.face(CASING, new Surface(back.bottomLeft(), back.bottomRight(), front.bottomLeft(), front.bottomRight()));
        painter.face(CASING, new Surface(back.bottomLeft(), front.bottomLeft(), back.topLeft(), front.topLeft()));
        painter.face(CASING, new Surface(front.bottomRight(), back.bottomRight(), front.topRight(), back.topRight()));
        return split(front);
    }

    private static Surface box(Vec3 middle, Vec3 right, double half) {
        Vec3 across = right.scale(half);
        Vec3 up = new Vec3(0, half, 0);
        return new Surface(middle.subtract(across).subtract(up), middle.add(across).subtract(up), middle.subtract(across).add(up),
            middle.add(across).add(up));
    }

    private static Faces wedge(Painter painter, Direction facing) {
        Vec3 out = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 right = Vec3.atLowerCornerOf(facing.getCounterClockWise().getNormal());
        Vec3 middle = new Vec3(0.5, 1, 0.5);
        double low = -ConsoleShape.HUNG_DROP;
        Vec3 backLeft = middle.subtract(out.scale(0.5)).subtract(right.scale(0.5));
        Vec3 backRight = middle.subtract(out.scale(0.5)).add(right.scale(0.5));
        Vec3 frontLeft = middle.add(out.scale(0.5)).subtract(right.scale(0.5));
        Vec3 frontRight = middle.add(out.scale(0.5)).add(right.scale(0.5));
        Surface face = new Surface(backLeft.add(0, low, 0), backRight.add(0, low, 0), frontLeft, frontRight);
        painter.face(CASING, face);
        painter.face(CASING, new Surface(backRight.add(0, low, 0), backLeft.add(0, low, 0), backRight, backLeft));
        painter.face(CASING, new Surface(backLeft.add(0, low, 0), frontLeft, backLeft, frontLeft));
        painter.face(CASING, new Surface(frontRight, backRight.add(0, low, 0), frontRight, backRight));
        return split(face);
    }

    private static Faces split(Surface face) {
        Vec3 leftSplit = face.bottomLeft().lerp(face.topLeft(), ConsoleShape.SCREEN_FROM);
        Vec3 rightSplit = face.bottomRight().lerp(face.topRight(), ConsoleShape.SCREEN_FROM);
        Surface controls = new Surface(face.bottomLeft(), face.bottomRight(), leftSplit, rightSplit);
        Surface screen = new Surface(leftSplit, rightSplit, face.topLeft(), face.topRight());
        return new Faces(controls.inset(BEZEL), screen.inset(BEZEL));
    }

    private static TextureAtlasSprite sprite(ResourceLocation texture) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(texture);
    }

    private static ResourceLocation block(String name) {
        return ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "block/" + name);
    }

    private record Painter(VertexConsumer consumer, PoseStack.Pose pose, int light, @Nullable Vec3 ring) {
        void face(ResourceLocation texture, Surface surface) {
            TextureAtlasSprite sprite = sprite(texture);
            float u = (float) Math.min(1, surface.bottomLeft().distanceTo(surface.bottomRight()));
            float v = (float) Math.min(1, surface.height());
            Vec3 normal = surface.out();
            vertex(sprite, surface.bottomLeft(), 0, v, normal, light);
            vertex(sprite, surface.bottomRight(), u, v, normal, light);
            vertex(sprite, surface.topRight(), u, 0, normal, light);
            vertex(sprite, surface.topLeft(), 0, 0, normal, light);
        }

        void strip(Surface surface, double from, double to, int colour) {
            TextureAtlasSprite sprite = sprite(CASING);
            Vec3 up = surface.up();
            Vec3 proud = surface.out().scale(PROUD);
            Vec3 normal = surface.out();
            int glow = colour == KICK ? light : LightTexture.FULL_BRIGHT;
            coloured(sprite, surface.bottomLeft().add(up.scale(from)).add(proud), normal, colour, glow);
            coloured(sprite, surface.bottomRight().add(up.scale(from)).add(proud), normal, colour, glow);
            coloured(sprite, surface.bottomRight().add(up.scale(to)).add(proud), normal, colour, glow);
            coloured(sprite, surface.bottomLeft().add(up.scale(to)).add(proud), normal, colour, glow);
        }

        private void vertex(TextureAtlasSprite sprite, Vec3 at, float u, float v, Vec3 normal, int lit) {
            Vec3 shaded = rolled(at, normal);
            consumer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(-1).setUv(sprite.getU(u), sprite.getV(v))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit).setNormal(pose, (float) shaded.x, (float) shaded.y, (float) shaded.z);
        }

        private void coloured(TextureAtlasSprite sprite, Vec3 at, Vec3 normal, int colour, int lit) {
            Vec3 shaded = rolled(at, normal);
            consumer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(colour).setUv(sprite.getU(0.5F), sprite.getV(0.5F))
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(lit).setNormal(pose, (float) shaded.x, (float) shaded.y, (float) shaded.z);
        }

        private Vec3 rolled(Vec3 at, Vec3 normal) {
            double across = Math.hypot(normal.x, normal.z);
            if (ring == null || across < 1e-3) {
                return normal;
            }
            Vec3 inward = new Vec3(ring.x - at.x, 0, ring.z - at.z);
            if (inward.lengthSqr() < 1e-6) {
                return normal;
            }
            Vec3 toward = inward.normalize();
            double facing = (toward.x * normal.x + toward.z * normal.z) / across;
            if (Math.abs(facing) < ROLLED_FROM) {
                return normal;
            }
            Vec3 way = toward.scale(Math.signum(facing) * across);
            return new Vec3(way.x, normal.y, way.z);
        }
    }
}
