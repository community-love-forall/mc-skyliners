package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.Ultrasplosive;
import dev.skyliners.entity.FallingCrate;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class BayDrops {
    private static final int SAFE_NUKE_HEIGHT = 200;
    private static final List<Special> SPECIALS = List.of(
        new Special(stack -> stack.is(SkylinersRegistry.CARGO_CRATE_ITEM.get()), BayDrops::crate),
        new Special(Ultrasplosive::isNuke, BayDrops::nuke),
        new Special(stack -> stack.is(Items.TNT), BayDrops::tnt));

    private BayDrops() {
    }

    @FunctionalInterface
    private interface Drop {
        @Nullable
        Component send(ServerLevel level, Vec3 at, Vec3 velocity, ItemStack load, @Nullable Player by);
    }

    private record Special(Predicate<ItemStack> takes, Drop drop) {
    }

    @Nullable
    static Component drop(ServerLevel level, Vec3 at, Vec3 velocity, ItemStack load, @Nullable Player by) {
        Drop drop = BayDrops::item;
        for (Special special : SPECIALS) {
            if (special.takes().test(load)) {
                drop = special.drop();
                break;
            }
        }
        return drop.send(level, at, velocity, load, by);
    }

    @Nullable
    private static Component crate(ServerLevel level, Vec3 at, Vec3 velocity, ItemStack load, @Nullable Player by) {
        level.addFreshEntity(FallingCrate.of(level, at, velocity, load, by == null ? null : by.getUUID()));
        return null;
    }

    @Nullable
    private static Component nuke(ServerLevel level, Vec3 at, Vec3 velocity, ItemStack load, @Nullable Player by) {
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x), Mth.floor(at.z));
        if (at.y - ground < SAFE_NUKE_HEIGHT) {
            return Component.translatable("message.skyliners.drop_bay.too_low", SAFE_NUKE_HEIGHT);
        }
        return Ultrasplosive.drop(level, at, velocity, by) ? null : Component.translatable("message.skyliners.drop_bay.no_bomb");
    }

    @Nullable
    private static Component tnt(ServerLevel level, Vec3 at, Vec3 velocity, ItemStack load, @Nullable Player by) {
        PrimedTnt tnt = new PrimedTnt(level, at.x, at.y, at.z, by);
        tnt.setDeltaMovement(velocity);
        level.addFreshEntity(tnt);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.TNT_PRIMED, SoundSource.BLOCKS, 1.0F, 1.0F);
        return null;
    }

    @Nullable
    private static Component item(ServerLevel level, Vec3 at, Vec3 velocity, ItemStack load, @Nullable Player by) {
        ItemEntity item = new ItemEntity(level, at.x, at.y, at.z, load, velocity.x, velocity.y, velocity.z);
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
        return null;
    }
}
