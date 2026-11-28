package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class SearchlightHandleBlockEntity extends BlockEntity {
    private static final double REACH = 4;

    @Nullable
    private BlockPos light;
    @Nullable
    private UUID operator;

    public SearchlightHandleBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.SEARCHLIGHT_HANDLE_ENTITY.get(), pos, state);
    }

    public void rig(BlockPos light) {
        this.light = light;
        setChanged();
    }

    void use(ServerPlayer player) {
        SearchlightBlockEntity searchlight = searchlight();
        if (searchlight == null || level == null) {
            return;
        }
        if (player.isShiftKeyDown()) {
            operator = null;
            searchlight.light(false);
        } else if (player.getUUID().equals(operator)) {
            operator = null;
        } else {
            operator = player.getUUID();
            if (!searchlight.lit()) {
                level.playSound(null, worldPosition, SkylinersRegistry.SEARCHLIGHT_ON.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
            }
            searchlight.light(true);
        }
        level.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.6F, operator != null ? 1.2F : 0.9F);
    }

    void serverTick(ServerLevel level) {
        if (operator == null) {
            return;
        }
        Player player = level.getPlayerByUUID(operator);
        SearchlightBlockEntity searchlight = searchlight();
        if (player == null || searchlight == null || !atHandle(level, player)) {
            operator = null;
            return;
        }
        searchlight.point(SableFlight.turnToPlot(level, searchlight.getBlockPos(), player.getLookAngle()));
    }

    private boolean atHandle(ServerLevel level, Player player) {
        Vec3 at = SableFlight.toWorld(level, Vec3.atCenterOf(worldPosition));
        return player.isAlive() && at.distanceTo(player.getEyePosition()) <= REACH;
    }

    @Nullable
    private SearchlightBlockEntity searchlight() {
        if (light == null || level == null) {
            return null;
        }
        return level.getBlockEntity(worldPosition.offset(light)) instanceof SearchlightBlockEntity searchlight ? searchlight : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (light != null) {
            tag.put("Light", NbtUtils.writeBlockPos(light));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        light = NbtUtils.readBlockPos(tag, "Light").orElse(null);
    }
}
