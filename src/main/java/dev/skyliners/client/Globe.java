package dev.skyliners.client;

import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;

final class Globe {
    static final Globe SUN = new Globe(20, 10);
    static final Globe PLANET = new Globe(16, 8);
    static final Globe SMALL = new Globe(8, 4);
    private static final float[] NIGHT = {0.10F, 0.12F, 0.18F};
    private static final float[] DAY = {1, 1, 1};

    private final int round;
    private final int rings;
    private final Vector3f[][] corners;
    private final Vector3f[] turnedAbove;
    private final Vector3f[] turnedFacing;

    private Globe(int round, int rings) {
        this.round = round;
        this.rings = rings;
        this.corners = new Vector3f[rings + 1][round + 1];
        this.turnedAbove = ring(round);
        this.turnedFacing = ring(round);
        for (int ring = 0; ring <= rings; ring++) {
            float lat = Mth.HALF_PI - Mth.PI * ring / rings;
            for (int k = 0; k <= round; k++) {
                float lon = Mth.TWO_PI * k / round;
                corners[ring][k] = new Vector3f(Mth.cos(lat) * Mth.cos(lon), Mth.sin(lat), -Mth.cos(lat) * Mth.sin(lon));
            }
        }
    }

    sealed interface Light permits SunLit, Glowing {
        void at(Vector3f facing, float[] colour);
    }

    record SunLit(Vector3f toSun, float[] night, float[] colour) implements Light {
        SunLit(Vector3f toSun) {
            this(toSun, NIGHT, DAY);
        }

        @Override
        public void at(Vector3f facing, float[] lit) {
            float day = Math.max(0, facing.dot(toSun));
            for (int i = 0; i < 3; i++) {
                lit[i] = Math.min(1, night[i] + day * colour[i]);
            }
        }
    }

    record Glowing(float r, float g, float b, Vector3f toCamera, float limb) implements Light {
        @Override
        public void at(Vector3f facing, float[] colour) {
            float rim = 1 - limb * (1 - Math.abs(facing.dot(toCamera)));
            colour[0] = r * rim;
            colour[1] = g * rim;
            colour[2] = b * rim;
        }
    }

    void draw(OrreryBrush brush, Vector3f middle, float radius, Matrix3f turn, OrreryBrush.Patch patch, Light light) {
        Vector3f[] facing = turnedFacing;
        Vector3f[] above = turnedAbove;
        float[] colour = new float[3];
        for (int k = 0; k <= round; k++) {
            turn.transform(corners[0][k], above[k]);
        }
        for (int ring = 1; ring <= rings; ring++) {
            for (int k = 0; k <= round; k++) {
                turn.transform(corners[ring][k], facing[k]);
            }
            float v0 = patch.v((ring - 1F) / rings);
            float v1 = patch.v((float) ring / rings);
            for (int k = 0; k < round; k++) {
                float u0 = patch.u((float) k / round);
                float u1 = patch.u((k + 1F) / round);
                corner(brush, middle, radius, above[k], u0, v0, light, colour);
                corner(brush, middle, radius, facing[k], u0, v1, light, colour);
                corner(brush, middle, radius, facing[k + 1], u1, v1, light, colour);
                corner(brush, middle, radius, above[k + 1], u1, v0, light, colour);
            }
            Vector3f[] done = above;
            above = facing;
            facing = done;
        }
    }

    private static Vector3f[] ring(int round) {
        Vector3f[] ring = new Vector3f[round + 1];
        for (int k = 0; k <= round; k++) {
            ring[k] = new Vector3f();
        }
        return ring;
    }

    private static void corner(OrreryBrush brush, Vector3f middle, float radius, Vector3f facing, float u, float v, Light light, float[] colour) {
        light.at(facing, colour);
        brush.vertex(middle.x + facing.x * radius, middle.y + facing.y * radius, middle.z + facing.z * radius, u, v, colour[0], colour[1], colour[2]);
    }
}
