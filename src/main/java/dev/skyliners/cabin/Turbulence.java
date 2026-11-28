package dev.skyliners.cabin;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.entity.Basketball;
import dev.skyliners.entity.Trolley;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class Turbulence {
    private static final double ONSET_CHANCE = 1.0 / 1200;
    private static final int MIN_TICKS = 60;
    private static final int MAX_TICKS = 140;
    private static final double MIN_HEIGHT = 20;
    private static final double MIN_SPEED = 20;
    private static final int BUMP_EVERY = 12;
    private static final double BUMP = 0.4;
    private static final double MAX_BUMP = 0.6;
    private static final double SEARCH_PER_SCALE = 80;
    static final double RAIN_ONSET = 1.5;
    static final float RAIN_STRENGTH = 1.25F;
    static final double RAIN_LENGTH = 1.25;
    static final double STORM_ONSET = 4;
    static final float STORM_STRENGTH = 1.8F;
    static final double STORM_LENGTH = 2;

    private int left;
    private float strength;

    public void tick(ServerLevel level, BlockEntity anchor, Vec3 middle, double height, double speed) {
        RandomSource random = level.getRandom();
        if (left == 0) {
            if (!SkylinersConfig.TURBULENCE.get() || height < MIN_HEIGHT || speed < MIN_SPEED) {
                return;
            }
            Weather weather = Weather.at(level, middle);
            if (random.nextDouble() >= ONSET_CHANCE * weather.onset) {
                return;
            }
            left = (int) Math.round(weather.length * (MIN_TICKS + random.nextInt(MAX_TICKS - MIN_TICKS + 1)));
            strength = weather.strength * (0.5F + 0.5F * random.nextFloat());
            TurbulencePayload payload = new TurbulencePayload(strength, left);
            for (ServerPlayer player : Aboard.players(anchor)) {
                PacketDistributor.sendToPlayer(player, payload);
            }
        }
        left--;
        if (left % BUMP_EVERY != 0) {
            return;
        }
        double push = Math.min(BUMP * strength, MAX_BUMP);
        for (Entity entity : loose(level, anchor, middle)) {
            entity.push((random.nextDouble() * 2 - 1) * push, random.nextDouble() * push * 0.6, (random.nextDouble() * 2 - 1) * push);
            entity.hurtMarked = true;
        }
    }

    static List<Entity> loose(ServerLevel level, BlockEntity anchor, Vec3 middle) {
        double reach = SEARCH_PER_SCALE * SkylinersConfig.SCALE.get();
        return level.getEntities((Entity) null, new AABB(middle, middle).inflate(reach), entity -> shaken(entity) && Aboard.isAboard(entity, anchor));
    }

    private static boolean shaken(Entity entity) {
        boolean loose = entity instanceof LivingEntity || entity instanceof Basketball || entity instanceof Trolley;
        return loose && !entity.isPassenger() && !entity.isSpectator() && !(entity instanceof Player player && player.getAbilities().flying);
    }
}
