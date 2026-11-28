package dev.skyliners.parachute;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LandingTargetBlockEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class Parachute {
    private static final double SINK = 0.12;
    private static final double BRAKING = 0.3;
    private static final double AIR_DRAG = 0.98;
    private static final double STEER = 0.02;
    private static final double MAX_DRIFT = 0.35;
    private static final double DRIFT_DAMPING = 0.96;
    private static final double AUTO_OPEN_FALL = 8;
    private static final int AUTO_OPEN_HEIGHT = 30;
    private static final double FALLING = 1.5;

    private Parachute() {
    }

    public static ItemStack worn(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        return chest.is(SkylinersRegistry.PARACHUTE.get()) ? chest : ItemStack.EMPTY;
    }

    public static boolean isOpen(Player player) {
        return worn(player).getOrDefault(SkylinersRegistry.PARACHUTE_OPEN.get(), false);
    }

    public static boolean canOpen(Player player) {
        return !worn(player).isEmpty() && !isOpen(player) && !player.onGround() && !player.isInWater() && !player.isFallFlying()
            && !player.getAbilities().flying && !player.isPassenger() && player.fallDistance > FALLING;
    }

    public static void open(Player player) {
        worn(player).set(SkylinersRegistry.PARACHUTE_OPEN.get(), true);
        player.level().playSound(null, player.blockPosition(), SkylinersRegistry.CANOPY_OPEN.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    public static void handle(OpenParachute payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player)) {
            return;
        }
        if (canOpen(player)) {
            open(player);
        } else {
            player.inventoryMenu.sendAllDataToRemote();
        }
    }

    public static void tick(PlayerTickEvent.Pre event) {
        Player player = event.getEntity();
        ItemStack parachute = worn(player);
        if (parachute.isEmpty()) {
            SafetyCanopy.tick(player);
            return;
        }
        boolean server = !player.level().isClientSide;
        if (!isOpen(player)) {
            if (server && canOpen(player) && player.fallDistance > AUTO_OPEN_FALL && nearGround(player)) {
                open(player);
            }
            return;
        }
        if (landed(player)) {
            if (server) {
                parachute.set(SkylinersRegistry.PARACHUTE_OPEN.get(), false);
                if (player.onGround() && player instanceof ServerPlayer landed) {
                    LandingTargetBlockEntity.scoreLanding(landed);
                }
            }
            return;
        }
        glide(player);
    }

    static boolean landed(Player player) {
        return player.onGround() || player.isInWater() || player.isInLava() || player.isFallFlying() || player.getAbilities().flying || player.isPassenger();
    }

    static void glide(Player player) {
        player.fallDistance = 0;
        Vec3 motion = player.getDeltaMovement();
        double floor = -SINK / AIR_DRAG + player.getGravity();
        double down = motion.y < floor ? motion.y + (floor - motion.y) * BRAKING : motion.y;
        double x = motion.x * DRIFT_DAMPING;
        double z = motion.z * DRIFT_DAMPING;
        if (player.level().isClientSide) {
            float yaw = player.getYRot() * Mth.DEG_TO_RAD;
            double sin = Mth.sin(yaw);
            double cos = Mth.cos(yaw);
            x += (player.xxa * cos - player.zza * sin) * STEER;
            z += (player.zza * cos + player.xxa * sin) * STEER;
        }
        double drift = Math.hypot(x, z);
        if (drift > MAX_DRIFT) {
            x *= MAX_DRIFT / drift;
            z *= MAX_DRIFT / drift;
        }
        player.setDeltaMovement(x, down, z);
    }

    private static boolean nearGround(Player player) {
        int ground = player.level().getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(player.getX()), Mth.floor(player.getZ()));
        return player.getY() - ground < AUTO_OPEN_HEIGHT;
    }
}
