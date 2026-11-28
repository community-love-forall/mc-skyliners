package dev.skyliners.spaceweather;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.parachute.SafetyCanopy;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

public final class Braced {
    private static final int FLOAT_DOWN_TICKS = 40;
    private static final Map<UUID, Long> UNTIL = new HashMap<>();

    private Braced() {
    }

    static void brace(ServerPlayer player, long until) {
        UNTIL.merge(player.getUUID(), until, Math::max);
    }

    static void keep(ServerPlayer player, boolean aboard) {
        if (aboard) {
            player.resetFallDistance();
        }
        if (SkylinersConfig.SAFETY_CANOPY.get()) {
            SafetyCanopy.thrown(player);
        } else if (!aboard) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, FLOAT_DOWN_TICKS, 0, false, false, true));
        }
    }

    public static boolean kept(LivingEntity entity) {
        Long until = UNTIL.get(entity.getUUID());
        if (until != null && entity.level().getGameTime() > until) {
            UNTIL.remove(entity.getUUID());
            return false;
        }
        return until != null;
    }

    public static void onDamage(LivingIncomingDamageEvent event) {
        LivingEntity hurt = event.getEntity();
        if (hurt.level().isClientSide || !(hurt instanceof ServerPlayer) || !kept(hurt)) {
            return;
        }
        if (thrownAbout(event.getSource())) {
            event.setCanceled(true);
        }
    }

    private static boolean thrownAbout(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.FLY_INTO_WALL)
            || source.is(DamageTypes.CRAMMING);
    }

    public static void forget(ServerStoppedEvent event) {
        UNTIL.clear();
    }
}
