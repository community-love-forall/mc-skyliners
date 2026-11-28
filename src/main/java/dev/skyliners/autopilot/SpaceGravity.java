package dev.skyliners.autopilot;

import dev.skyliners.Aboard;
import dev.skyliners.Skyliners;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class SpaceGravity {
    private static final double KEPT = 0.3;
    private static final int WEIGHTLESS = 10 * 20;
    private static final int WAIT_MOST = 10 * 20;
    private static final int SAID = 84;
    private static final double SOFTER_LANDING = 4;
    private static final int EVERY = 10;
    private static final int LEASE = 40;
    private static final int SPARKLES = 12;
    private static final ResourceLocation LIGHTER = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "space_gravity");
    private static final ResourceLocation SOFTER = ResourceLocation.fromNamespaceAndPath(Skyliners.MOD_ID, "space_landing");
    private static final Map<UUID, Lease> LEASES = new HashMap<>();

    private record Lease(BlockPos autopilot, long until) {
    }

    @Nullable
    private Long reachedAt;
    private boolean announced;
    private int waited;

    void tick(ServerLevel level, AutopilotBlockEntity autopilot, SableFlight.State flight) {
        double height = flight.position().y;
        long now = level.getGameTime();
        if (reachedAt == null) {
            reachedAt = EdgeOfSpace.reached(height) ? now - WEIGHTLESS : Long.MIN_VALUE;
            announced = EdgeOfSpace.reached(height);
        }
        if (EdgeOfSpace.wellUnder(height)) {
            reachedAt = Long.MIN_VALUE;
            announced = false;
            waited = 0;
            return;
        }
        if (!EdgeOfSpace.reached(height)) {
            return;
        }
        if (reachedAt == Long.MIN_VALUE) {
            reachedAt = now;
        }
        if (!SkylinersConfig.ROCKET_LOW_GRAVITY.get()) {
            announced = true;
        }
        if (announced) {
            return;
        }
        if (now >= reachedAt + WEIGHTLESS) {
            announce(level, autopilot, now);
        }
        if (!announced) {
            lightenAboard(autopilot, now);
        }
    }

    boolean light() {
        return reachedAt != null && reachedAt != Long.MIN_VALUE && !announced;
    }

    private static void lightenAboard(AutopilotBlockEntity autopilot, long now) {
        if (now % EVERY != 0) {
            return;
        }
        Lease lease = new Lease(autopilot.getBlockPos(), now + LEASE);
        for (ServerPlayer player : Aboard.players(autopilot)) {
            LEASES.put(player.getUUID(), lease);
            lighten(player);
        }
    }

    private void announce(ServerLevel level, AutopilotBlockEntity autopilot, long now) {
        if (autopilot.quiet()) {
            int length = EdgeOfSpace.announce(level, autopilot, SkylinersRegistry.ANNOUNCEMENT_GRAVITY);
            leaseAboardUntil(autopilot, now + Math.min(SAID, length));
            announced = true;
        } else if (++waited >= WAIT_MOST) {
            leaseAboardUntil(autopilot, now);
            announced = true;
        }
    }

    private static void leaseAboardUntil(AutopilotBlockEntity autopilot, long until) {
        Lease lease = new Lease(autopilot.getBlockPos(), until);
        for (ServerPlayer player : Aboard.players(autopilot)) {
            LEASES.replace(player.getUUID(), lease);
        }
    }

    public static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Lease lease = LEASES.get(player.getUUID());
        if (lease == null) {
            return;
        }
        boolean due = player.level().getGameTime() > lease.until() && player.onGround();
        if (due || player.tickCount % EVERY == 0 && !aboard(player, lease)) {
            LEASES.remove(player.getUUID());
            restore(player);
        }
    }

    private static boolean aboard(ServerPlayer player, Lease lease) {
        return player.level().isLoaded(lease.autopilot())
            && player.level().getBlockEntity(lease.autopilot()) instanceof AutopilotBlockEntity autopilot && Aboard.isAboard(player, autopilot);
    }

    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        LEASES.remove(event.getEntity().getUUID());
    }

    private static void lighten(ServerPlayer player) {
        boolean came = modify(player, Attributes.GRAVITY, LIGHTER, KEPT - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        modify(player, Attributes.SAFE_FALL_DISTANCE, SOFTER, SOFTER_LANDING, AttributeModifier.Operation.ADD_VALUE);
        if (came) {
            cue(player, SkylinersRegistry.SPACE_LIGHT);
            player.serverLevel().sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.1, player.getZ(), SPARKLES, 0.3, 0.05, 0.3, 0.02);
        }
    }

    private static void restore(ServerPlayer player) {
        boolean went = unmodify(player, Attributes.GRAVITY, LIGHTER);
        unmodify(player, Attributes.SAFE_FALL_DISTANCE, SOFTER);
        if (went) {
            cue(player, SkylinersRegistry.SPACE_HEAVY);
        }
    }

    private static boolean modify(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null || instance.hasModifier(id)) {
            return false;
        }
        instance.addTransientModifier(new AttributeModifier(id, amount, operation));
        return true;
    }

    private static boolean unmodify(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id) {
        AttributeInstance instance = player.getAttribute(attribute);
        return instance != null && instance.removeModifier(id);
    }

    private static void cue(ServerPlayer player, Holder<SoundEvent> sound) {
        player.serverLevel().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 0.6F, 1.0F);
    }
}
