package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class AnnouncementPanelBlockEntity extends BlockEntity {
    private static final int LOOK = 5;

    @Nullable
    private BlockPos autopilot;
    private final Announcement.Standing[] standings = new Announcement.Standing[Announcement.values().length];
    private int sinceLook;

    public AnnouncementPanelBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.ANNOUNCEMENT_PANEL_ENTITY.get(), pos, state);
        Arrays.fill(standings, Announcement.Standing.READY);
    }

    public void configure(BlockPos offset) {
        autopilot = offset;
        setChanged();
    }

    public Announcement.Standing standing(Announcement announcement) {
        return standings[announcement.ordinal()];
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

    void press(Announcement announcement, ServerPlayer player) {
        AutopilotBlockEntity target = autopilot();
        if (target == null) {
            player.displayClientMessage(Component.translatable("message.skyliners.announcement_panel.unlinked"), true);
            return;
        }
        boolean made = target.ask(announcement);
        player.level().playSound(null, worldPosition, made ? SoundEvents.STONE_BUTTON_CLICK_ON : SoundEvents.STONE_BUTTON_CLICK_OFF,
            SoundSource.BLOCKS, 0.5F, made ? 1.6F : 0.6F);
        look(target);
    }

    void tick() {
        if (++sinceLook < LOOK) {
            return;
        }
        sinceLook = 0;
        AutopilotBlockEntity target = autopilot();
        if (target != null) {
            look(target);
        }
    }

    private void look(AutopilotBlockEntity target) {
        boolean moved = false;
        for (Announcement announcement : Announcement.values()) {
            Announcement.Standing now = target.standing(announcement);
            moved |= now != standings[announcement.ordinal()];
            standings[announcement.ordinal()] = now;
        }
        if (moved && level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (autopilot != null) {
            tag.put("Autopilot", NbtUtils.writeBlockPos(autopilot));
        }
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Autopilot")) {
            autopilot = Turning.turn(NbtUtils.readBlockPos(tag, "Autopilot").orElse(null), Turning.since(tag, getBlockState()));
        }
        byte[] sent = tag.getByteArray("Standings");
        Announcement.Standing[] all = Announcement.Standing.values();
        for (int i = 0; i < Math.min(sent.length, standings.length); i++) {
            standings[i] = all[Math.floorMod(sent[i], all.length)];
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        byte[] sent = new byte[standings.length];
        for (int i = 0; i < standings.length; i++) {
            sent[i] = (byte) standings[i].ordinal();
        }
        tag.putByteArray("Standings", sent);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
