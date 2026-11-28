package dev.skyliners.item;

import dev.skyliners.compat.SableFlight;
import dev.skyliners.impact.ShipHits;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class BoltsInFlight {
    private static final Map<ServerLevel, List<Flying>> FLYING = new HashMap<>();

    private interface Flying {
        long due();

        void arrive(ServerLevel level);
    }

    private record AtMob(@Nullable Entity shooter, LivingEntity target, long due, float damage, double thrown, Vec3 way) implements Flying {
        @Override
        public void arrive(ServerLevel level) {
            if (target.isRemoved() || target.level() != level || !LaserFire.hurt(level, shooter, target, damage)) {
                return;
            }
            target.knockback(thrown, -way.x, -way.z);
        }
    }

    private record AtShip(BlockPos block, Vec3 at, long due, Vec3 way, @Nullable UUID firedFrom) implements Flying {
        @Override
        public void arrive(ServerLevel level) {
            ShipHits.struck(level, block, at, way, ShipHits.Shot.CROSSBOW_BOLT, firedFrom);
        }
    }

    private BoltsInFlight() {
    }

    static void launch(ServerLevel level, @Nullable Entity shooter, LivingEntity target, int ticks, float damage, double thrown, Vec3 way) {
        add(level, new AtMob(shooter, target, level.getGameTime() + ticks, damage, thrown, way));
    }

    static void launchAt(ServerLevel level, Entity shooter, BlockHitResult hit, int ticks, Vec3 way) {
        BlockPos block = hit.getBlockPos();
        if (SableFlight.bodyAt(level, block) != null) {
            Vec3 at = SableFlight.toPlot(level, block, hit.getLocation(), false);
            add(level, new AtShip(block, at, level.getGameTime() + ticks, way, SableFlight.ridden(shooter)));
        }
    }

    private static void add(ServerLevel level, Flying flying) {
        FLYING.computeIfAbsent(level, ignored -> new ArrayList<>()).add(flying);
    }

    public static void tick(ServerLevel level) {
        List<Flying> flying = FLYING.get(level);
        if (flying == null) {
            return;
        }
        long now = level.getGameTime();
        List<Flying> arrived = new ArrayList<>();
        flying.removeIf(bolt -> bolt.due() <= now && arrived.add(bolt));
        arrived.forEach(bolt -> bolt.arrive(level));
        if (flying.isEmpty()) {
            FLYING.remove(level);
        }
    }

    public static void drop(ServerLevel level) {
        FLYING.remove(level);
    }
}
