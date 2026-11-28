package dev.skyliners.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.LaserBolt;
import dev.skyliners.compat.SableFlight;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class LaserCrossbowItem extends Item {
    private static final double RANGE = 40;
    private static final float DAMAGE = 4;
    private static final double THROW = 0.5;
    private static final int FIRE_GAP = 3;
    public static final int MOST_HEAT = 10;
    private static final double COOL_TICKS = 8;
    private static final int VENT_TICKS = 50;
    private static final double MUZZLE_AHEAD = 0.6;
    private static final double MUZZLE_RIGHT = 0.25;
    private static final double MUZZLE_DOWN = 0.2;
    private static final double BOLTS_SEEN = 96;
    private static final int STEAM_EVERY = 5;
    private static final int STEAM_PUFFS = 3;
    private static final float SHOT_VOLUME = 0.9F;
    private static final float VENT_VOLUME = 0.6F;
    private static final float SHOT_PITCH = 0.88F;
    private static final float SHOT_PITCH_SPREAD = 0.24F;
    private static final float VENT_PITCH = 1.4F;

    public record Heat(float level, long at) {
        public static final Heat COLD = new Heat(0, 0);
        public static final Codec<Heat> CODEC = RecordCodecBuilder.create(heat -> heat.group(
            Codec.FLOAT.optionalFieldOf("level", 0F).forGetter(Heat::level),
            Codec.LONG.fieldOf("at").forGetter(Heat::at)
        ).apply(heat, Heat::new));
        public static final StreamCodec<ByteBuf, Heat> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, Heat::level, ByteBufCodecs.VAR_LONG, Heat::at, Heat::new);
    }

    public static Consumer<InteractionHand> clientFired = hand -> { };

    public LaserCrossbowItem(Properties properties) {
        super(properties);
    }

    private static Heat heatOf(ItemStack stack) {
        return stack.getOrDefault(SkylinersRegistry.LASER_CROSSBOW_HEAT.get(), Heat.COLD);
    }

    public static double heat(ItemStack stack, long now) {
        Heat heat = heatOf(stack);
        long since = Math.max(0, now - heat.at());
        if (heat.level() >= MOST_HEAT) {
            return since < VENT_TICKS ? MOST_HEAT : 0;
        }
        return Math.max(0, heat.level() - since / COOL_TICKS);
    }

    public static boolean venting(ItemStack stack, long now) {
        Heat heat = heatOf(stack);
        return heat.level() >= MOST_HEAT && now - heat.at() < VENT_TICKS;
    }

    public static double ventLeft(ItemStack stack, long now) {
        if (!venting(stack, now)) {
            return 0;
        }
        return 1 - Math.max(0, now - heatOf(stack).at()) / (double) VENT_TICKS;
    }

    public static long lastShot(ItemStack stack) {
        return heatOf(stack).at();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        long now = level.getGameTime();
        if (!SkylinersConfig.FREIGHTER_LASER_CROSSBOW.get()) {
            if (!level.isClientSide) {
                sound(level, player, SoundEvents.DISPENSER_FAIL, VENT_VOLUME, 1.0F);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (venting(stack, now) || now - lastShot(stack) < FIRE_GAP) {
            return InteractionResultHolder.fail(stack);
        }
        if (level instanceof ServerLevel server) {
            fire(server, player);
        } else {
            clientFired.accept(hand);
        }
        spend(level, player, stack, now);
        return InteractionResultHolder.consume(stack);
    }

    private static void fire(ServerLevel level, Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        HitResult hit = LaserFire.trace(level, player, eye, look, RANGE, entity -> true);
        Vec3 right = look.cross(new Vec3(0, 1, 0)).normalize();
        Vec3 muzzle = eye.add(look.scale(MUZZLE_AHEAD)).add(right.scale(MUZZLE_RIGHT)).add(0, -MUZZLE_DOWN, 0);
        int ticks = LaserFire.fly(level, player, muzzle, hit, LaserBolt.AMBER, BOLTS_SEEN);
        LivingEntity target = LaserFire.struck(hit);
        Vec3 way = hit.getLocation().subtract(eye).normalize();
        if (target != null) {
            BoltsInFlight.launch(level, player, target, ticks, DAMAGE, THROW, way);
        }
        if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK) {
            BoltsInFlight.launchAt(level, player, block, ticks, way);
        }
        float pitch = SHOT_PITCH + level.getRandom().nextFloat() * SHOT_PITCH_SPREAD;
        sound(level, player, SkylinersRegistry.LASER_CROSSBOW_SHOT.get(), SHOT_VOLUME, pitch);
    }

    private void spend(Level level, Player player, ItemStack stack, long now) {
        double hotter = heat(stack, now) + 1;
        if (hotter < MOST_HEAT) {
            stack.set(SkylinersRegistry.LASER_CROSSBOW_HEAT.get(), new Heat((float) hotter, now));
            return;
        }
        stack.set(SkylinersRegistry.LASER_CROSSBOW_HEAT.get(), new Heat(MOST_HEAT, now));
        player.getCooldowns().addCooldown(this, VENT_TICKS);
        if (!level.isClientSide) {
            sound(level, player, SkylinersRegistry.RAMP_STEAM.get(), VENT_VOLUME, VENT_PITCH);
        }
    }

    private static void sound(Level level, Entity holder, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, holder.getX(), holder.getEyeY(), holder.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity holder, int slot, boolean selected) {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (stack.has(SkylinersRegistry.LASER_CROSSBOW_CHARGED.get())) {
            stack.remove(SkylinersRegistry.LASER_CROSSBOW_CHARGED.get());
        }
        long now = server.getGameTime();
        if (heatOf(stack).level() == 0) {
            return;
        }
        if (venting(stack, now) && now % STEAM_EVERY == 0) {
            Vec3 puff = SableFlight.toRidden(holder, new Vec3(holder.getX(), holder.getEyeY() - MUZZLE_DOWN, holder.getZ()));
            server.sendParticles(ParticleTypes.CLOUD, puff.x, puff.y, puff.z, STEAM_PUFFS, 0.2, 0.1, 0.2, 0.02);
        } else if (heat(stack, now) == 0) {
            stack.set(SkylinersRegistry.LASER_CROSSBOW_HEAT.get(), Heat.COLD);
        }
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !before.is(after.getItem());
    }
}
