package dev.skyliners.turret;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.item.LaserFire;
import dev.skyliners.parachute.SafetyCanopy;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

final class TurretBlast {
    private static final float POWER = 2.2F;
    private static final float ROCKET_POWER = 3.0F;
    private static final double BACK_OFF = 0.2;
    private static final float PLAYER_THROW = 4;
    private static final double BOLT_THROW = 2.2;
    private static final double BOLT_LIFT = 0.7;
    private static final int FLOAT_DOWN_TICKS = 120;
    private static final double THROWN_REACH = 2;

    private TurretBlast() {
    }

    static void at(ServerLevel level, @Nullable Entity shooter, Vec3 from, HitResult hit, Predicate<Entity> notAboard) {
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        Vec3 struck = hit.getLocation();
        Vec3 back = from.subtract(struck).normalize().scale(BACK_OFF);
        Vec3 at = struck.add(back);
        level.explode(shooter, null, new Spared(notAboard), at.x, at.y, at.z, POWER, false, Level.ExplosionInteraction.TNT);
        afterBlast(level, at, POWER, notAboard);
    }

    static void throwStruck(ServerLevel level, @Nullable Entity shooter, HitResult hit, Vec3 along, Predicate<Entity> notAboard,
                            float damage) {
        if (!(hit instanceof EntityHitResult struck) || !throwsPlayer(struck.getEntity(), notAboard)) {
            return;
        }
        Player player = (Player) struck.getEntity();
        LaserFire.hurtPlayer(level, shooter, player, damage);
        Vec3 way = along.normalize();
        player.setDeltaMovement(player.getDeltaMovement().add(way.x * BOLT_THROW, Math.max(0, way.y) * BOLT_THROW + BOLT_LIFT, way.z * BOLT_THROW));
        player.hurtMarked = true;
        floatDown(player);
    }

    static boolean throwsPlayer(Entity entity, Predicate<Entity> notAboard) {
        return SkylinersConfig.FREIGHTER_TURRET_THROWS_PLAYERS.get() && entity instanceof Player player && !player.isSpectator()
            && notAboard.test(player);
    }

    private static void afterBlast(ServerLevel level, Vec3 at, float power, Predicate<Entity> notAboard) {
        AABB near = AABB.ofSize(at, 0, 0, 0).inflate(power * THROWN_REACH);
        for (Player player : level.getEntitiesOfClass(Player.class, near, player -> throwsPlayer(player, notAboard))) {
            if (player.getAbilities().flying) {
                player.hurtMarked = true;
            }
            floatDown(player);
        }
    }

    private static void floatDown(Player player) {
        player.resetFallDistance();
        if (SkylinersConfig.SAFETY_CANOPY.get() && player instanceof ServerPlayer thrown) {
            SafetyCanopy.thrown(thrown);
        } else {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, FLOAT_DOWN_TICKS, 0, false, false, true));
        }
    }

    static void rocket(ServerLevel level, Entity rocket, Vec3 at, Predicate<Entity> notAboard, boolean breaks) {
        Level.ExplosionInteraction breaking = breaks ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE;
        level.explode(rocket, null, new Spared(notAboard), at.x, at.y, at.z, ROCKET_POWER, false, breaking, ParticleTypes.EXPLOSION,
            ParticleTypes.EXPLOSION, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.EMPTY));
        afterBlast(level, at, ROCKET_POWER, notAboard);
    }

    private static final class Spared extends ExplosionDamageCalculator {
        private final Predicate<Entity> notAboard;

        Spared(Predicate<Entity> notAboard) {
            this.notAboard = notAboard;
        }

        @Override
        public boolean shouldBlockExplode(Explosion explosion, BlockGetter reader, BlockPos pos, BlockState state, float power) {
            boolean ship = reader instanceof Level level && SableFlight.aboard(level, Vec3.atCenterOf(pos));
            return !ship && super.shouldBlockExplode(explosion, reader, pos, state, power);
        }

        @Override
        public boolean shouldDamageEntity(Explosion explosion, Entity entity) {
            return hurts(entity) || throwsPlayer(entity, notAboard) && !((Player) entity).getAbilities().invulnerable;
        }

        @Override
        public float getKnockbackMultiplier(Entity entity) {
            if (throwsPlayer(entity, notAboard)) {
                return PLAYER_THROW;
            }
            return hurts(entity) ? super.getKnockbackMultiplier(entity) : 0;
        }

        private boolean hurts(Entity entity) {
            return entity instanceof Enemy && notAboard.test(entity);
        }
    }
}
