package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.airframe.Livery;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.block.PropellerBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class SleighBells {
    private static final float LEAST_SPIN = 0.2F;
    private static final int AT_FULL_SPEED_EVERY = 50;
    private static final float ABOARD = 0.6F;
    private static final float FROM_THE_ENGINES = 6F;
    private static final float PITCH_STRAY = 0.08F;

    private static final RandomSource RANDOM = RandomSource.create();

    private SleighBells() {
    }

    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        LocalPlayer player = Minecraft.getInstance().player;
        if (level == null || player == null || Minecraft.getInstance().isPaused()) {
            return;
        }
        for (AutopilotBlockEntity autopilot : AutopilotBlockEntity.loaded(level)) {
            BoundingBox box = autopilot.craft() == Craft.ZEPPELIN && autopilot.livery() == Livery.FESTIVE ? autopilot.frame() : null;
            PropellerBlockEntity fastest = box == null ? null : fastest(level, box);
            if (fastest != null && RANDOM.nextFloat() * AT_FULL_SPEED_EVERY < fastest.spin()) {
                ring(level, player, autopilot, fastest);
            }
        }
    }

    @Nullable
    private static PropellerBlockEntity fastest(ClientLevel level, BoundingBox box) {
        PropellerBlockEntity fastest = null;
        for (PropellerBlockEntity propeller : PropellerBlockEntity.loaded(level)) {
            if (box.isInside(propeller.getBlockPos()) && propeller.spin() >= LEAST_SPIN && (fastest == null || propeller.spin() > fastest.spin())) {
                fastest = propeller;
            }
        }
        return fastest;
    }

    private static void ring(ClientLevel level, LocalPlayer player, AutopilotBlockEntity autopilot, PropellerBlockEntity propeller) {
        float pitch = 1 + (RANDOM.nextFloat() * 2 - 1) * PITCH_STRAY;
        if (SableClient.isAboard(player, autopilot)) {
            level.playLocalSound(player.getX(), player.getEyeY(), player.getZ(), SkylinersRegistry.SLEIGH_BELLS.get(), SoundSource.BLOCKS, ABOARD, pitch, false);
            return;
        }
        Vec3 at = SableClient.toWorld(level, Vec3.atCenterOf(propeller.getBlockPos()));
        level.playLocalSound(at.x, at.y, at.z, SkylinersRegistry.SLEIGH_BELLS.get(), SoundSource.BLOCKS, FROM_THE_ENGINES, pitch, false);
    }
}
