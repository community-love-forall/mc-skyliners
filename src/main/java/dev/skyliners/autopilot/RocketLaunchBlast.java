package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.airframe.RocketSilhouette;
import dev.skyliners.compat.SableFlight;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

final class RocketLaunchBlast {
    private static final double ON_THE_GROUND = 3;
    private static final int RING_TICKS = 60;
    private static final double REACH_PER_SCALE = 32;
    private static final double HEARD_FAR = 3;
    private static final double ROLLING_ON = 4;
    private static final double SHOVE = 2.6;
    private static final double SHOVE_UP = 0.6;
    private static final double SHOVED_OVER = RocketDustRing.HIGHEST_GROUND;
    private static final double SHOVED_UNDER = 4;

    private boolean firing;
    @Nullable
    private Vec3 centre;
    private double skin;
    private double reach;
    private int age;
    private double front;
    private final Set<UUID> shoved = new HashSet<>();
    private final Set<UUID> heard = new HashSet<>();

    void tick(ServerLevel level, AutopilotBlockEntity rocket, SableFlight.State flight, double radio, int footBelow, double thrust) {
        boolean lit = thrust > 0 && !firing;
        firing = thrust > 0;
        if (lit && radio < ON_THE_GROUND && rocket.phase() == AutopilotBlockEntity.Phase.TAKEOFF && SkylinersConfig.ROCKET_LAUNCH_BLAST.get()) {
            begin(level, flight, footBelow);
        }
        if (centre != null) {
            spread(level, rocket);
        }
    }

    private void begin(ServerLevel level, SableFlight.State flight, int footBelow) {
        double scale = RocketSilhouette.scaleOf(footBelow);
        Vec3 middle = flight.position();
        centre = new Vec3(middle.x, ground(level, middle.x, middle.z), middle.z);
        skin = RocketSilhouette.body(RocketSilhouette.height() / 2) * scale;
        reach = Math.max(skin + 1, REACH_PER_SCALE * scale);
        age = 0;
        front = 0;
        shoved.clear();
        heard.clear();
    }

    private void spread(ServerLevel level, AutopilotBlockEntity rocket) {
        age++;
        front = frontAt(age);
        if (age <= RING_TICKS) {
            ring(level);
            shove(level, rocket);
        }
        for (ServerPlayer player : level.players()) {
            double off = player.position().distanceTo(centre);
            if (off <= front && !Aboard.isAboard(player, rocket) && heard.add(player.getUUID())) {
                PacketDistributor.sendToPlayer(player, new LaunchShock((float) strength(off)));
            }
        }
        if (front >= reach * HEARD_FAR) {
            centre = null;
            shoved.clear();
            heard.clear();
        }
    }

    private double frontAt(int ticks) {
        if (ticks >= RING_TICKS) {
            return reach + (ticks - RING_TICKS) * ROLLING_ON;
        }
        double t = ticks / (double) RING_TICKS;
        return reach * (1 - (1 - t) * (1 - t));
    }

    private double strength(double off) {
        return Mth.clamp(1 - (off - skin) / (reach - skin), 0, 1);
    }

    private double across(Vec3 point) {
        return Math.hypot(point.x - centre.x, point.z - centre.z);
    }

    private void ring(ServerLevel level) {
        RocketPlumes.tell(level, centre, new RocketDustRing(centre.x, centre.y, centre.z, (float) front, (float) (frontAt(age) - frontAt(age - 1))));
    }

    private void shove(ServerLevel level, AutopilotBlockEntity rocket) {
        AABB round = new AABB(centre.x - front, centre.y - SHOVED_UNDER, centre.z - front, centre.x + front, centre.y + SHOVED_OVER, centre.z + front);
        for (Entity entity : level.getEntities((Entity) null, round, RocketLaunchBlast::shoveable)) {
            double off = across(entity.position());
            if (off <= front && !Aboard.isAboard(entity, rocket) && shoved.add(entity.getUUID())) {
                double hard = strength(off);
                Vec3 out = off > 0 ? new Vec3(entity.getX() - centre.x, 0, entity.getZ() - centre.z).normalize() : Vec3.ZERO;
                entity.push(out.x * SHOVE * hard, SHOVE_UP * hard, out.z * SHOVE * hard);
                entity.resetFallDistance();
                entity.hurtMarked = true;
            }
        }
    }

    private static boolean shoveable(Entity entity) {
        boolean thing = entity instanceof LivingEntity || entity instanceof ItemEntity || entity instanceof ExperienceOrb;
        return thing && !entity.isSpectator() && !entity.isPassenger();
    }

    private static double ground(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }
}
