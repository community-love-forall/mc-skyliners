package dev.skyliners.block;

import dev.skyliners.Aboard;
import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.compat.SableFlight;
import dev.skyliners.selfdestruct.SelfDestruct;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class SelfDestructButtonBlockEntity extends BlockEntity {
    public static final int WINDOW = 10 * SharedConstants.TICKS_PER_SECOND;
    private static final int BEEP = SharedConstants.TICKS_PER_SECOND;
    private static final int HURRY = 3 * SharedConstants.TICKS_PER_SECOND;
    private static final float CLICK_VOLUME = 0.8F;
    private static final float COVER_PITCH = 1.5F;
    private static final float THUD_PITCH = 0.5F;
    private static final int PRESS_GAP = 6;
    private static final int SETTLE = SharedConstants.TICKS_PER_SECOND;
    private static final int ASSEMBLY_WAIT = 10 * SharedConstants.TICKS_PER_SECOND;
    private static final int BOARDING_WAIT = 3 * SharedConstants.TICKS_PER_SECOND;

    @Nullable
    private BlockPos autopilot;
    private long armedUntil;
    private long lastPress = Long.MIN_VALUE / 2;
    @Nullable
    private UUID armFor;
    private long armAskedAt;
    private long assembledAt = -1;

    public SelfDestructButtonBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.SELF_DESTRUCT_BUTTON_ENTITY.get(), pos, state);
    }

    public void configure(BlockPos offset) {
        autopilot = offset;
        setChanged();
    }

    public long armedUntil() {
        return armedUntil;
    }

    @Nullable
    private AutopilotBlockEntity autopilot() {
        if (level == null) {
            return null;
        }
        if (autopilot == null) {
            AutopilotBlockEntity nearest = level.isClientSide ? null : AutopilotBlockEntity.nearest(level, worldPosition);
            if (nearest != null) {
                configure(nearest.getBlockPos().subtract(worldPosition));
            }
            return nearest;
        }
        return level.getBlockEntity(worldPosition.offset(autopilot)) instanceof AutopilotBlockEntity found ? found : null;
    }

    public boolean mayBlowUp() {
        AutopilotBlockEntity linked = SkylinersConfig.SELF_DESTRUCT.get() ? autopilot() : null;
        return linked != null && linked.built() && SableFlight.sameAirliner(this, linked);
    }

    void press(ServerLevel level, Player player) {
        BlockState state = getBlockState();
        long now = level.getGameTime();
        boolean held = now - lastPress < PRESS_GAP;
        lastPress = now;
        if (player.isShiftKeyDown()) {
            shut(level, player);
        } else if (held) {
            return;
        } else if (!state.getValue(SelfDestructButtonBlock.OPEN)) {
            level.setBlock(worldPosition, state.setValue(SelfDestructButtonBlock.OPEN, true), Block.UPDATE_ALL);
            level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, CLICK_VOLUME, COVER_PITCH);
            player.displayClientMessage(Component.translatable("message.skyliners.self_destruct.open"), true);
        } else if (state.getValue(SelfDestructButtonBlock.ARMED)) {
            if (now >= armedUntil - WINDOW + SETTLE) {
                fire(level, player);
            }
        } else {
            arm(level, player);
        }
    }

    private void arm(ServerLevel level, Player player) {
        if (armFor != null) {
            return;
        }
        if (mayBlowUp()) {
            armNow(level, player);
        } else if (!assembleFirst(level, player)) {
            thud(level, player);
        }
    }

    private boolean assembleFirst(ServerLevel level, Player player) {
        AutopilotBlockEntity linked = SkylinersConfig.SELF_DESTRUCT.get() ? autopilot() : null;
        if (linked == null || !linked.built() || !(player instanceof ServerPlayer asker)) {
            return false;
        }
        armFor = player.getUUID();
        armAskedAt = level.getGameTime();
        assembledAt = -1;
        setChanged();
        if (!linked.startAssembly(asker)) {
            armFor = null;
            setChanged();
            return false;
        }
        level.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, CLICK_VOLUME, 1.0F);
        player.displayClientMessage(Component.translatable("message.skyliners.self_destruct.assembling"), true);
        return true;
    }

    private void armOnceAssembled(ServerLevel level) {
        ServerPlayer asker = level.getServer().getPlayerList().getPlayer(armFor);
        long now = level.getGameTime();
        if (mayBlowUp() && asker != null) {
            assembledAt = assembledAt < 0 ? now : assembledAt;
            if (Aboard.isAboard(asker, this) || now - assembledAt > BOARDING_WAIT) {
                armFor = null;
                setChanged();
                armNow(level, asker);
            }
        } else if (now - armAskedAt > ASSEMBLY_WAIT) {
            armFor = null;
            setChanged();
        }
    }

    private void armNow(ServerLevel level, Player player) {
        armedUntil = level.getGameTime() + WINDOW;
        level.setBlock(worldPosition, getBlockState().setValue(SelfDestructButtonBlock.ARMED, true), Block.UPDATE_ALL);
        level.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, CLICK_VOLUME, 1.0F);
        SelfDestruct.alarm(this, WINDOW);
        player.displayClientMessage(Component.translatable("message.skyliners.self_destruct.armed", WINDOW / SharedConstants.TICKS_PER_SECOND), true);
    }

    private void fire(ServerLevel level, Player player) {
        if (!mayBlowUp()) {
            disarm(level, false);
            thud(level, player);
            return;
        }
        SelfDestruct.detonate(level, this);
    }

    private void shut(ServerLevel level, Player player) {
        BlockState state = getBlockState();
        boolean armed = state.getValue(SelfDestructButtonBlock.ARMED);
        if (!state.getValue(SelfDestructButtonBlock.OPEN) && !armed) {
            return;
        }
        if (armed) {
            disarm(level, true);
        } else {
            level.setBlock(worldPosition, state.setValue(SelfDestructButtonBlock.OPEN, false), Block.UPDATE_ALL);
        }
        level.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, CLICK_VOLUME, COVER_PITCH);
        player.displayClientMessage(Component.translatable(armed ? "message.skyliners.self_destruct.cancelled" : "message.skyliners.self_destruct.shut"), true);
    }

    private void disarm(ServerLevel level, boolean shut) {
        armedUntil = 0;
        BlockState state = getBlockState().setValue(SelfDestructButtonBlock.ARMED, false);
        level.setBlock(worldPosition, shut ? state.setValue(SelfDestructButtonBlock.OPEN, false) : state, Block.UPDATE_ALL);
        level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, CLICK_VOLUME, 1.0F);
        SelfDestruct.silence(this);
    }

    private void thud(ServerLevel level, Player player) {
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS, 1.0F, THUD_PITCH);
        String why = SkylinersConfig.SELF_DESTRUCT.get() ? "message.skyliners.self_destruct.not_assembled" : "message.skyliners.self_destruct.off";
        player.displayClientMessage(Component.translatable(why), true);
    }

    void tick() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        if (armFor != null) {
            armOnceAssembled(server);
        }
        if (!getBlockState().getValue(SelfDestructButtonBlock.ARMED)) {
            return;
        }
        long left = armedUntil - server.getGameTime();
        if (left <= 0) {
            timeUp(server);
            return;
        }
        if (left < WINDOW && left % (left <= HURRY ? BEEP / 2 : BEEP) == 0) {
            SelfDestruct.countdown(this, (int) left, 1 - (float) left / WINDOW);
        }
    }

    private void timeUp(ServerLevel level) {
        if (mayBlowUp()) {
            SelfDestruct.detonate(level, this);
        } else {
            disarm(level, false);
        }
    }

    void taken() {
        if (getBlockState().getValue(SelfDestructButtonBlock.ARMED) && level instanceof ServerLevel) {
            SelfDestruct.silence(this);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (autopilot != null) {
            tag.put("Autopilot", NbtUtils.writeBlockPos(autopilot));
        }
        if (armFor != null) {
            tag.putUUID("ArmFor", armFor);
            tag.putLong("ArmAskedAt", armAskedAt);
        }
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Autopilot")) {
            autopilot = Turning.turn(NbtUtils.readBlockPos(tag, "Autopilot").orElse(null), Turning.since(tag, getBlockState()));
        }
        armedUntil = tag.getLong("ArmedUntil");
        armFor = tag.hasUUID("ArmFor") ? tag.getUUID("ArmFor") : null;
        armAskedAt = tag.getLong("ArmAskedAt");
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putLong("ArmedUntil", armedUntil);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
