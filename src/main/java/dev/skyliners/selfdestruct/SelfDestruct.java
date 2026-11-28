package dev.skyliners.selfdestruct;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.SelfDestructButtonBlockEntity;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.parachute.Parachute;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class SelfDestruct {
    private static final int PROTECTION = 60 * SharedConstants.TICKS_PER_SECOND;
    private static final int OPEN_AFTER = 10;
    private static final int OPEN_BY = 60;
    private static final int SLOW_FALL = 120 * SharedConstants.TICKS_PER_SECOND;
    private static final float SIREN_VOLUME = 1.0F;
    private static final float BEEP_LOW = 0.7F;
    private static final float BEEP_HIGH = 2.0F;
    private static final int SPOT_TRIES = 64;
    private static final int SPOTS = 24;
    private static final double WINGSPAN = 79.8;
    private static final double SMALLEST = 0.5;
    private static final double LARGEST = 4;

    private static final Map<ServerLevel, List<SelfDestructButtonBlockEntity>> PRESSED = new HashMap<>();
    private static final Map<UUID, Long> PROTECTED = new HashMap<>();
    private static final Map<UUID, Long> OPENING = new HashMap<>();

    private SelfDestruct() {
    }

    public static void alarm(BlockEntity button, int ticks) {
        long seed = seed(button);
        Component armed = Component.translatable("message.skyliners.self_destruct.alarm");
        for (ServerPlayer player : Aboard.players(button)) {
            player.connection.send(new ClientboundSoundEntityPacket(SkylinersRegistry.SELF_DESTRUCT_SIREN, SoundSource.BLOCKS, player, SIREN_VOLUME, 1.0F, seed));
            PacketDistributor.sendToPlayer(player, new SelfDestructAlarmPayload(ticks));
            player.displayClientMessage(armed, true);
        }
    }

    public static void countdown(BlockEntity button, int ticks, float through) {
        float pitch = Mth.lerp(through, BEEP_LOW, BEEP_HIGH);
        long seed = seed(button);
        for (ServerPlayer player : Aboard.players(button)) {
            player.connection.send(new ClientboundSoundEntityPacket(SoundEvents.NOTE_BLOCK_PLING, SoundSource.BLOCKS, player, 1.0F, pitch, seed));
            PacketDistributor.sendToPlayer(player, new SelfDestructAlarmPayload(ticks));
        }
    }

    private static long seed(BlockEntity button) {
        return button.getLevel() == null ? 0 : button.getLevel().getRandom().nextLong();
    }

    public static void silence(BlockEntity button) {
        ClientboundStopSoundPacket stop = new ClientboundStopSoundPacket(SkylinersRegistry.SELF_DESTRUCT_SIREN.getId(), SoundSource.BLOCKS);
        for (ServerPlayer player : Aboard.players(button)) {
            player.connection.send(stop);
            PacketDistributor.sendToPlayer(player, SelfDestructAlarmPayload.NONE);
        }
    }

    public static void detonate(ServerLevel level, SelfDestructButtonBlockEntity button) {
        List<SelfDestructButtonBlockEntity> pressed = PRESSED.computeIfAbsent(level, ignored -> new ArrayList<>());
        if (!pressed.contains(button)) {
            pressed.add(button);
        }
    }

    public static void tick(ServerLevel level) {
        List<SelfDestructButtonBlockEntity> pressed = PRESSED.remove(level);
        if (pressed != null) {
            pressed.forEach(button -> blowUp(level, button));
        }
        Blast.tick(level);
        long now = level.getGameTime();
        PROTECTED.values().removeIf(until -> until < now);
        OPENING.entrySet().removeIf(bailed -> opened(level, bailed.getKey(), bailed.getValue()));
    }

    private static boolean opened(ServerLevel level, UUID id, long blewUp) {
        long now = level.getGameTime();
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
        if (now < blewUp + OPEN_AFTER || player == null || player.level() != level || !Parachute.canOpen(player)) {
            return now > blewUp + OPEN_BY;
        }
        Parachute.open(player);
        return true;
    }

    public static void drop(ServerLevel level) {
        PRESSED.remove(level);
        Blast.drop(level);
    }

    public static void forget() {
        PROTECTED.clear();
        OPENING.clear();
    }

    public static void onFall(LivingFallEvent event) {
        LivingEntity faller = event.getEntity();
        if (faller.level().isClientSide) {
            return;
        }
        Long until = PROTECTED.remove(faller.getUUID());
        if (until != null && faller.level().getGameTime() <= until) {
            event.setCanceled(true);
        }
    }

    private static void blowUp(ServerLevel level, SelfDestructButtonBlockEntity button) {
        if (button.isRemoved() || !button.mayBlowUp()) {
            return;
        }
        BoundingBox blocks = SableFlight.blocks(level, Vec3.atCenterOf(button.getBlockPos()));
        if (blocks == null) {
            return;
        }
        Vec3 centre = SableFlight.toWorld(level, blocks.getCenter().getCenter());
        List<Vec3> spots = burning(level, blocks);
        List<LivingEntity> others = othersAboard(level, button, blocks, centre);
        silence(button);
        Aboard.players(button).forEach(SelfDestruct::bailOut);
        others.forEach(SelfDestruct::floatDown);
        level.getEntities((Entity) null, AABB.of(blocks), entity -> !(entity instanceof LivingEntity)).forEach(Entity::discard);
        if (SableFlight.remove(button)) {
            double size = Mth.clamp(Math.max(blocks.getYSpan(), Math.max(blocks.getXSpan(), blocks.getZSpan())) / WINGSPAN, SMALLEST, LARGEST);
            Blast.start(level, centre, spots, size);
        }
    }

    private static List<Vec3> burning(ServerLevel level, BoundingBox blocks) {
        List<Vec3> spots = new ArrayList<>();
        RandomSource random = level.getRandom();
        for (int i = 0; i < SPOT_TRIES && spots.size() < SPOTS; i++) {
            int from = blocks.getYSpan() > Math.max(blocks.getXSpan(), blocks.getZSpan()) ? blocks.minY() + random.nextInt(blocks.getYSpan()) : blocks.maxY();
            BlockPos top = top(level, blocks, blocks.minX() + random.nextInt(blocks.getXSpan()), from, blocks.minZ() + random.nextInt(blocks.getZSpan()));
            if (top != null) {
                spots.add(SableFlight.toWorld(level, Vec3.atCenterOf(top)));
            }
        }
        return spots;
    }

    @Nullable
    private static BlockPos top(ServerLevel level, BoundingBox blocks, int x, int from, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, from, z);
        for (; at.getY() >= blocks.minY(); at.move(0, -1, 0)) {
            if (!level.getBlockState(at).isAir()) {
                return at.immutable();
            }
        }
        return null;
    }

    private static List<LivingEntity> othersAboard(ServerLevel level, BlockEntity button, BoundingBox blocks, Vec3 centre) {
        AABB plot = AABB.of(blocks);
        List<LivingEntity> others = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class, plot, entity -> !(entity instanceof Player)));
        double reach = Math.sqrt(plot.getXsize() * plot.getXsize() + plot.getYsize() * plot.getYsize() + plot.getZsize() * plot.getZsize()) / 2;
        AABB round = new AABB(centre, centre).inflate(reach);
        others.addAll(level.getEntitiesOfClass(LivingEntity.class, round, entity -> !(entity instanceof Player) && Aboard.isAboard(entity, button)));
        return others;
    }

    private static void bailOut(ServerPlayer player) {
        if (player.isSpectator()) {
            return;
        }
        Vec3 at = SableFlight.toWorld(player.level(), player.position());
        boolean seated = player.isPassenger();
        player.stopRiding();
        if (seated || SableFlight.inPlot(player)) {
            player.teleportTo(at.x, at.y, at.z);
        }
        stop(player);
        wearParachute(player);
        player.fallDistance = 0;
        PROTECTED.put(player.getUUID(), player.level().getGameTime() + PROTECTION);
        OPENING.put(player.getUUID(), player.level().getGameTime());
        player.displayClientMessage(Component.translatable("message.skyliners.self_destruct.parachute"), true);
    }

    private static void wearParachute(ServerPlayer player) {
        ItemStack worn = player.getItemBySlot(EquipmentSlot.CHEST);
        if (worn.is(SkylinersRegistry.PARACHUTE.get())) {
            return;
        }
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SkylinersRegistry.PARACHUTE.get()));
        if (!worn.isEmpty()) {
            player.getInventory().placeItemBackInInventory(worn);
        }
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static void stop(LivingEntity entity) {
        SableFlight.letGo(entity);
        entity.setDeltaMovement(Vec3.ZERO);
        entity.hurtMarked = true;
        if (entity instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, ThrownClearPayload.INSTANCE);
        }
    }

    private static void floatDown(LivingEntity entity) {
        entity.stopRiding();
        SableFlight.sendOut(entity);
        stop(entity);
        entity.fallDistance = 0;
        entity.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SLOW_FALL));
        PROTECTED.put(entity.getUUID(), entity.level().getGameTime() + PROTECTION);
    }
}
