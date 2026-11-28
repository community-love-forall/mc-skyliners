package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class LandingTargetBlockEntity extends BlockEntity {
    private static final double REACH = 64;
    private static final double PERFECT = 1.0;
    private static final double AUDIENCE = 128;
    private static final double EARSHOT = 32;
    private static final Loaded<LandingTargetBlockEntity> LOADED = new Loaded<>(LandingTargetBlockEntity.class);

    private double best = Double.MAX_VALUE;
    private String bestName = "";
    private double bestPlane = Double.MAX_VALUE;
    private String bestPlaneName = "";

    public LandingTargetBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LANDING_TARGET_ENTITY.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        LOADED.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        LOADED.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        LOADED.remove(this);
    }

    public static void scoreLanding(ServerPlayer player) {
        LandingTargetBlockEntity nearest = nearest(player.level(), player.position());
        if (nearest != null) {
            nearest.score(player, nearest.distanceTo(player.position()));
        }
    }

    public static void scorePlane(ServerPlayer thrower, Vec3 where) {
        LandingTargetBlockEntity nearest = nearest(thrower.level(), where);
        if (nearest != null) {
            nearest.scorePlane(thrower, nearest.distanceTo(where));
        }
    }

    @Nullable
    private static LandingTargetBlockEntity nearest(Level level, Vec3 where) {
        LandingTargetBlockEntity nearest = null;
        double nearestDistance = REACH;
        for (LandingTargetBlockEntity target : LOADED.in(level)) {
            double distance = target.distanceTo(where);
            if (distance < nearestDistance) {
                nearest = target;
                nearestDistance = distance;
            }
        }
        return nearest;
    }

    private double distanceTo(Vec3 where) {
        return Math.hypot(where.x - (worldPosition.getX() + 0.5), where.z - (worldPosition.getZ() + 0.5));
    }

    private void score(ServerPlayer player, double distance) {
        boolean record = distance < best;
        if (distance <= PERFECT) {
            FirstFlight.PERFECT_JUMP.award(player);
        }
        if (record) {
            best = distance;
            bestName = player.getGameProfile().getName();
            setChanged();
        }
        callOut(player, record ? "message.skyliners.landing_target.record" : "message.skyliners.landing_target.landed", distance, record);
    }

    private void scorePlane(ServerPlayer thrower, double distance) {
        boolean record = distance < bestPlane;
        if (record) {
            bestPlane = distance;
            bestPlaneName = thrower.getGameProfile().getName();
            setChanged();
        }
        callOut(thrower, record ? "message.skyliners.landing_target.plane_record" : "message.skyliners.landing_target.plane_landed", distance, record);
    }

    private void callOut(ServerPlayer player, String key, double distance, boolean record) {
        Component message = Component.translatable(key, player.getDisplayName(), String.format(Locale.ROOT, "%.1f", distance));
        ServerLevel serverLevel = (ServerLevel) player.level();
        serverLevel.players().stream()
            .filter(other -> other.distanceToSqr(player) < AUDIENCE * AUDIENCE)
            .forEach(other -> other.sendSystemMessage(message));
        SoundEvent sound = record ? SoundEvents.PLAYER_LEVELUP : SoundEvents.NOTE_BLOCK_BELL.value();
        serverLevel.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
        if (player.distanceToSqr(Vec3.atCenterOf(worldPosition)) > EARSHOT * EARSHOT) {
            player.playNotifySound(sound, SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    Component describe() {
        if (best == Double.MAX_VALUE && bestPlane == Double.MAX_VALUE) {
            return Component.translatable("message.skyliners.landing_target.none");
        }
        Component landing = best == Double.MAX_VALUE ? Component.empty()
            : Component.translatable("message.skyliners.landing_target.best", bestName, String.format(Locale.ROOT, "%.1f", best));
        Component plane = bestPlane == Double.MAX_VALUE ? Component.empty()
            : Component.translatable("message.skyliners.landing_target.best_plane", bestPlaneName, String.format(Locale.ROOT, "%.1f", bestPlane));
        return best == Double.MAX_VALUE || bestPlane == Double.MAX_VALUE ? landing.copy().append(plane)
            : landing.copy().append(Component.literal(" · ")).append(plane);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (best != Double.MAX_VALUE) {
            tag.putDouble("Best", best);
            tag.putString("BestName", bestName);
        }
        if (bestPlane != Double.MAX_VALUE) {
            tag.putDouble("BestPlane", bestPlane);
            tag.putString("BestPlaneName", bestPlaneName);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        best = tag.contains("Best") ? tag.getDouble("Best") : Double.MAX_VALUE;
        bestName = tag.getString("BestName");
        bestPlane = tag.contains("BestPlane") ? tag.getDouble("BestPlane") : Double.MAX_VALUE;
        bestPlaneName = tag.getString("BestPlaneName");
    }

    @Nullable
    static LandingTargetBlockEntity at(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof LandingTargetBlockEntity target ? target : null;
    }
}
