package dev.skyliners.client;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Vector3f;

final class OrreryNow {
    static final float DESIGN_REACH = 5.8F;
    private static final float SUN_SIZE = 1.8F;
    private static final float SMALLEST = 0.12F;
    private static final float FIRST_ARM = 0.2F;
    private static final float ARM_STEP = 0.13F;
    private static final float GEARS_OVER = 0.15F;
    private static final float PATHS_APART = 0.03F;

    record Planet(OrreryBrush.Patch patch, float size, float orbit, float year, float day, float start, float tilt) {
    }

    static final Planet MERCURY = new Planet(OrrerySheet.MERCURY, 0.28F, 1.45F, 800, 1200, 0.3F, 0);
    static final Planet VENUS = new Planet(OrrerySheet.VENUS, 0.44F, 2.05F, 2000, -1600, 2.1F, 0.05F);
    static final Planet EARTH = new Planet(OrrerySheet.EARTH, 0.5F, 2.8F, 3200, 160, 4.0F, 0.41F);
    static final Planet MARS = new Planet(OrrerySheet.MARS, 0.36F, 3.5F, 6000, 170, 5.2F, 0.44F);
    static final Planet JUPITER = new Planet(OrrerySheet.JUPITER, 1.1F, 4.35F, 18000, 100, 1.2F, 0.05F);
    static final Planet SATURN = new Planet(OrrerySheet.SATURN, 0.9F, DESIGN_REACH, 36000, 110, 3.3F, 0.47F);
    static final Planet MOON = new Planet(OrrerySheet.MOON, 0.14F, 0.4F, 240, 240, 0, 0);
    static final List<Planet> PLANETS = List.of(MERCURY, VENUS, EARTH, MARS, JUPITER, SATURN);

    record Placed(Planet planet, Vector3f middle, float radius, Matrix3f turn, float angle, float arm) {
    }

    final float reach;
    final float scale;
    final float sun;
    final List<Placed> planets;
    @Nullable
    final Placed moon;
    final float gears;

    OrreryNow(float reach, OrreryClock clock) {
        this.reach = reach;
        this.scale = reach / DESIGN_REACH;
        this.sun = SUN_SIZE * scale / 2;
        List<Placed> placed = new ArrayList<>();
        for (int i = 0; i < PLANETS.size(); i++) {
            placed.add(around(PLANETS.get(i), new Vector3f(), sun + (FIRST_ARM + ARM_STEP * i) * scale, clock));
        }
        this.planets = List.copyOf(placed);
        this.gears = placed.getLast().arm() + GEARS_OVER * scale;
        this.moon = moon(clock);
    }

    float radiusOf(Planet planet) {
        return Math.max(SMALLEST, planet.size() * scale) / 2;
    }

    private Placed around(Planet planet, Vector3f middle, float arm, OrreryClock clock) {
        float angle = planet.start() + clock.turned(planet.year());
        float out = planet == MOON ? moonOrbit() : planet.orbit() * scale;
        Vector3f at = new Vector3f(middle).add(Mth.cos(angle) * out, 0, -Mth.sin(angle) * out);
        Matrix3f turn = new Matrix3f().rotateX(planet.tilt()).rotateY(clock.turned(planet.day()));
        return new Placed(planet, at, radiusOf(planet), turn, angle, arm);
    }

    private float moonOrbit() {
        return Math.max(MOON.orbit() * scale, radiusOf(EARTH) + radiusOf(MOON) + PATHS_APART);
    }

    @Nullable
    private Placed moon(OrreryClock clock) {
        float earth = EARTH.orbit() * scale;
        float reaches = moonOrbit() + radiusOf(MOON) + PATHS_APART;
        boolean clearOfVenus = earth - reaches >= VENUS.orbit() * scale + radiusOf(VENUS);
        boolean clearOfMars = earth + reaches <= MARS.orbit() * scale - radiusOf(MARS);
        if (!clearOfVenus || !clearOfMars) {
            return null;
        }
        Placed home = planets.get(PLANETS.indexOf(EARTH));
        return around(MOON, home.middle(), home.radius() + PATHS_APART, clock);
    }
}
