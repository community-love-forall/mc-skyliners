package dev.skyliners.item;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LaserBolt;
import dev.skyliners.compat.SableFlight;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class LaserFire {
    private LaserFire() {
    }

    static HitResult trace(ServerLevel level, LivingEntity user, Vec3 eye, double range) {
        return trace(level, user, eye, user.getLookAngle(), range, entity -> true);
    }

    public static HitResult trace(Level level, Entity shooter, Vec3 from, Vec3 way, double range, Predicate<Entity> catches) {
        Vec3 far = from.add(way.normalize().scale(range));
        BlockHitResult met = level.clip(new ClipContext(from, far, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, shooter));
        Vec3 end = SableFlight.toWorld(level, met.getLocation());
        HitResult block = met.getType() == HitResult.Type.MISS ? BlockHitResult.miss(end, met.getDirection(), met.getBlockPos())
            : new BlockHitResult(end, met.getDirection(), met.getBlockPos(), met.isInside());
        AABB swept = new AABB(from, end).inflate(1.0);
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(shooter, from, end, swept, catches.and(LaserFire::catchesBeam),
            from.distanceToSqr(end));
        return entity != null ? entity : block;
    }

    private static boolean catchesBeam(Entity entity) {
        return !entity.isSpectator() && entity.isPickable();
    }

    public static void strike(ServerLevel level, @Nullable Entity shooter, Vec3 from, HitResult hit, float damage, int glow, double seen) {
        hurt(level, shooter, struck(hit), damage);
        LaserBolt bolt = new LaserBolt(from, drawnTo(level, hit), glow);
        PacketDistributor.sendToPlayersNear(level, null, from.x, from.y, from.z, seen, bolt);
    }

    public static int fly(ServerLevel level, Entity holder, Vec3 muzzle, HitResult hit, int glow, double seen) {
        boolean strikes = hit.getType() != HitResult.Type.MISS;
        Vec3 to = strikes ? drawnTo(level, hit) : SableFlight.toRidden(holder, hit.getLocation());
        LaserBolt bolt = new LaserBolt(SableFlight.toRidden(holder, muzzle), to, glow, holder.getId(), strikes);
        PacketDistributor.sendToPlayersNear(level, null, muzzle.x, muzzle.y, muzzle.z, seen, bolt);
        return (int) Math.ceil(muzzle.distanceTo(hit.getLocation()) / LaserBolt.HELD_SPEED);
    }

    @Nullable
    public static LivingEntity struck(HitResult hit) {
        return hit instanceof EntityHitResult entityHit && entityHit.getEntity() instanceof LivingEntity target ? target : null;
    }

    public static boolean hurt(ServerLevel level, @Nullable Entity shooter, @Nullable LivingEntity target, float damage) {
        if (target == null || !hurts(target)) {
            return false;
        }
        target.hurt(laser(level, shooter), damage);
        return true;
    }

    private static Vec3 drawnTo(ServerLevel level, HitResult hit) {
        if (hit instanceof EntityHitResult entityHit) {
            return SableFlight.toRidden(entityHit.getEntity(), hit.getLocation());
        }
        return hit instanceof BlockHitResult block ? SableFlight.toPlot(level, block.getBlockPos(), hit.getLocation(), false) : hit.getLocation();
    }

    public static void hurtPlayer(ServerLevel level, @Nullable Entity shooter, Player player, float damage) {
        if (!player.getAbilities().invulnerable) {
            player.hurt(laser(level, shooter), damage);
        }
    }

    private static boolean hurts(LivingEntity target) {
        return target instanceof Enemy && target.isAlive();
    }

    private static DamageSource laser(ServerLevel level, @Nullable Entity shooter) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(SkylinersRegistry.LASER_DAMAGE),
            shooter);
    }
}
