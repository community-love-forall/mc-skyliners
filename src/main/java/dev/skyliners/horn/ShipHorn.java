package dev.skyliners.horn;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ShipHorn {
    private static final float VOLUME = 20F;
    private static final double ECHO_SPEED = 10;
    private static final double LEAST_ECHO = 12;
    private static final double LOOK_REACH = 48;
    private static final int LOOK_TICKS = 60;
    private static final int MOST_LOOKING = 48;

    private record Echo(Vec3 from, long at) {
    }

    private record Look(Mob mob, BlockPos cord, long until) {
    }

    private static final Map<ServerLevel, List<Echo>> ECHOES = new HashMap<>();
    private static final Map<ServerLevel, List<Look>> LOOKS = new HashMap<>();

    private ShipHorn() {
    }

    public static void sound(ServerLevel level, BlockPos cord) {
        level.playSound(null, cord, SkylinersRegistry.ZEPPELIN_HORN.get(), SoundSource.BLOCKS, VOLUME, 1.0F);
        Vec3 at = SableFlight.toWorld(level, Vec3.atCenterOf(cord));
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(at.x), Mth.floor(at.z));
        double height = at.y - ground;
        if (SableFlight.aboard(level, Vec3.atCenterOf(cord)) && height >= LEAST_ECHO) {
            long back = level.getGameTime() + Math.round(2 * height / ECHO_SPEED);
            ECHOES.computeIfAbsent(level, key -> new ArrayList<>()).add(new Echo(new Vec3(at.x, ground, at.z), back));
        }
        lookUp(level, cord, at, ground);
    }

    private static void lookUp(ServerLevel level, BlockPos cord, Vec3 at, int ground) {
        AABB under = new AABB(at.x - LOOK_REACH, ground - LOOK_REACH / 2, at.z - LOOK_REACH, at.x + LOOK_REACH, at.y, at.z + LOOK_REACH);
        List<Mob> listeners = level.getEntitiesOfClass(Mob.class, under, mob -> mob instanceof AbstractVillager || mob instanceof Animal);
        List<Look> looks = LOOKS.computeIfAbsent(level, key -> new ArrayList<>());
        long until = level.getGameTime() + LOOK_TICKS;
        listeners.stream().limit(MOST_LOOKING).forEach(mob -> looks.add(new Look(mob, cord, until)));
    }

    public static void tick(ServerLevel level) {
        long now = level.getGameTime();
        List<Echo> echoes = ECHOES.get(level);
        if (echoes != null) {
            echoes.stream().filter(echo -> echo.at() <= now).forEach(echo -> echo(level, echo.from()));
            echoes.removeIf(echo -> echo.at() <= now);
        }
        List<Look> looks = LOOKS.get(level);
        if (looks != null) {
            looks.removeIf(look -> look.until() < now || !look.mob().isAlive() || look.mob().isRemoved());
            looks.forEach(look -> lookAt(look.mob(), SableFlight.toWorld(level, Vec3.atCenterOf(look.cord()))));
        }
    }

    private static void echo(ServerLevel level, Vec3 from) {
        level.playSound(null, from.x, from.y, from.z, SkylinersRegistry.ZEPPELIN_HORN_ECHO.get(), SoundSource.BLOCKS, VOLUME, 1.0F);
    }

    private static void lookAt(Mob mob, Vec3 target) {
        double dx = target.x - mob.getX();
        double dy = target.y - mob.getEyeY();
        double dz = target.z - mob.getZ();
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90F;
        float pitch = (float) -(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * Mth.RAD_TO_DEG);
        mob.setYHeadRot(yaw);
        mob.setXRot(Mth.clamp(pitch, -90F, 90F));
    }

    public static void drop(ServerLevel level) {
        ECHOES.remove(level);
        LOOKS.remove(level);
    }
}
