package dev.skyliners.christening;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.airframe.Livery;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.ZeppelinFlight;
import dev.skyliners.block.AutopilotBlock;
import dev.skyliners.block.FlagHalyardBlockEntity;
import dev.skyliners.block.ShipsPlaqueBlockEntity;
import dev.skyliners.compat.SableFlight;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

public final class Christening {
    private static final double NOSE_REACH = 30;
    private static final int DOVES = 48;
    private static final double FLOCK = 1.5;
    private static final int SPRAY = 40;
    private static final double SPRAY_SPREAD = 0.6;
    private static final float SMASH_VOLUME = 2;
    private static final float BANG_VOLUME = 8;
    private static final double OFF_THE_COVER = 0.6;
    private static final int LONGEST_NAME = 32;

    private Christening() {
    }

    public enum Outcome {
        CHRISTENED,
        NOT_HER_NOSE,
        NOT_A_ZEPPELIN
    }

    public static Outcome christen(ServerLevel level, BlockPos struck, Vec3 at, Vec3 from, Player sponsor, ItemStack bottle) {
        AutopilotBlockEntity zeppelin = AutopilotBlockEntity.zeppelinFraming(level, struck);
        if (zeppelin == null || !level.getBlockState(struck).is(SkylinersRegistry.ZEPPELIN_COVER.get())) {
            return Outcome.NOT_A_ZEPPELIN;
        }
        BoundingBox box = zeppelin.frame();
        Direction nose = zeppelin.getBlockState().getValue(AutopilotBlock.FACING);
        Livery.Spot spot = Livery.Spot.of(struck, new BlockPos(box.minX(), box.minY(), box.minZ()), new BlockPos(box.maxX(), box.maxY(), box.maxZ()), nose,
            ZeppelinFlight.sizeOf(zeppelin));
        if (spot.along() > NOSE_REACH) {
            return Outcome.NOT_HER_NOSE;
        }
        Vec3 world = SableFlight.toWorld(level, at);
        smash(level, struck, world.add(from.subtract(world).normalize().scale(OFF_THE_COVER)));
        ShipsPlaqueBlockEntity plaque = plaque(level, box);
        if (plaque != null) {
            plaque.christen(name(bottle), colours(level, box), sponsor.getName().getString());
        }
        return Outcome.CHRISTENED;
    }

    public static String name(ItemStack bottle) {
        Component named = bottle.get(DataComponents.CUSTOM_NAME);
        String name = named == null ? "" : named.getString().strip();
        return name.length() > LONGEST_NAME ? name.substring(0, LONGEST_NAME) : name;
    }

    @Nullable
    private static ShipsPlaqueBlockEntity plaque(ServerLevel level, BoundingBox frame) {
        for (ShipsPlaqueBlockEntity plaque : ShipsPlaqueBlockEntity.loaded(level)) {
            if (frame.isInside(plaque.getBlockPos())) {
                return plaque;
            }
        }
        return null;
    }

    private static ItemStack colours(ServerLevel level, BoundingBox frame) {
        for (FlagHalyardBlockEntity halyard : FlagHalyardBlockEntity.loaded(level)) {
            if (frame.isInside(halyard.getBlockPos()) && halyard.flying()) {
                return halyard.colours();
            }
        }
        Registry<BannerPattern> patterns = level.registryAccess().registryOrThrow(Registries.BANNER_PATTERN);
        ItemStack crest = new ItemStack(Items.BLUE_BANNER);
        crest.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
            .add(patterns.getHolderOrThrow(BannerPatterns.GLOBE), DyeColor.YELLOW)
            .add(patterns.getHolderOrThrow(BannerPatterns.BORDER), DyeColor.YELLOW)
            .build());
        return crest;
    }

    private static void smash(ServerLevel level, BlockPos struck, Vec3 at) {
        level.playSound(null, struck, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, SMASH_VOLUME, 1.0F);
        level.playSound(null, struck, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, BANG_VOLUME, 1.0F);
        level.playSound(null, struck, SoundEvents.PARROT_FLY, SoundSource.PLAYERS, SMASH_VOLUME, 0.8F);
        for (ServerPlayer watcher : level.players()) {
            send(level, watcher, SkylinersRegistry.DOVE.get(), at, DOVES, FLOCK);
            send(level, watcher, ParticleTypes.SPLASH, at, SPRAY, SPRAY_SPREAD);
            send(level, watcher, new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.GLASS_BOTTLE)), at, SPRAY / 2, SPRAY_SPREAD);
        }
    }

    private static void send(ServerLevel level, ServerPlayer watcher, ParticleOptions particle, Vec3 at, int count, double spread) {
        level.sendParticles(watcher, particle, true, at.x, at.y, at.z, count, spread, spread, spread, 0.1);
    }
}
