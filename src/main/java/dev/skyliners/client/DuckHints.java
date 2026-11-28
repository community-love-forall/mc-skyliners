package dev.skyliners.client;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import dev.skyliners.block.RubberDuckBlock;
import dev.skyliners.block.RubberDuckBlockEntity;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.advancements.CriterionProgress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientAdvancements;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class DuckHints {
    private static final double RANGE = 6;
    private static final int PERIOD = 60;
    private static final float VOLUME = 0.35F;
    private static final float PITCH = 1.25F;
    private static final double NOTE_HEIGHT = 0.7;
    private static final double NOTE_COLOUR = 0.25;

    private DuckHints() {
    }

    public static void tick(RubberDuckBlockEntity duck) {
        Level level = duck.getLevel();
        BlockPos pos = duck.getBlockPos();
        if (duck.duck() <= 0 || level == null || Math.floorMod(level.getGameTime() + pos.hashCode(), PERIOD) != 0) {
            return;
        }
        Player player = Minecraft.getInstance().player;
        Vec3 middle = Vec3.atCenterOf(pos);
        Vec3 heard = SableClient.toWorld(level, middle);
        if (player == null || player.distanceToSqr(heard) > RANGE * RANGE || found(duck, player)) {
            return;
        }
        duck.wiggle();
        level.playLocalSound(heard.x, heard.y, heard.z, SkylinersRegistry.RUBBER_DUCK_SQUEAK.get(), SoundSource.BLOCKS, VOLUME, PITCH, false);
        level.addParticle(ParticleTypes.NOTE, middle.x, pos.getY() + NOTE_HEIGHT + RubberDuckBlock.lift(duck.getBlockState()), middle.z, NOTE_COLOUR, 0, 0);
    }

    private static boolean found(RubberDuckBlockEntity duck, Player player) {
        return duck.hunt() != null ? duck.foundBy(player.getUUID()) : foundEver(duck.duck());
    }

    private static boolean foundEver(int duck) {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection == null) {
            return false;
        }
        ClientAdvancements advancements = connection.getAdvancements();
        AdvancementHolder hunt = advancements.get(FirstFlight.DUCK_HUNT.id());
        AdvancementProgress progress = hunt == null ? null : advancements.progress.get(hunt);
        CriterionProgress criterion = progress == null ? null : progress.getCriterion(RubberDuckBlockEntity.criterion(duck));
        return criterion != null && criterion.isDone();
    }
}
