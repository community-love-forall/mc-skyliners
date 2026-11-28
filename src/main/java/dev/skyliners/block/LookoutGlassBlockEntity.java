package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class LookoutGlassBlockEntity extends BlockEntity {
    private static final Loaded<LookoutGlassBlockEntity> LOADED = new Loaded<>(LookoutGlassBlockEntity.class, true);
    private static final int FLAGS_AT_MOST = 4;
    private static final long FLAG_TICKS = 20 * 60 * 10;
    public static final long SPOT_COOLDOWN = 10;

    public static Consumer<LookoutGlassBlockEntity> clientUse = glass -> { };

    public record Flag(UUID lookout, String name, int x, int z, long dropped) {
        public boolean standing(long now) {
            return now >= dropped && now - dropped < FLAG_TICKS;
        }
    }

    private final List<Flag> flags = new ArrayList<>();
    private long lastSpot = Long.MIN_VALUE;

    public LookoutGlassBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LOOKOUT_GLASS_ENTITY.get(), pos, state);
    }

    public static List<LookoutGlassBlockEntity> loaded(Level level) {
        return LOADED.in(level);
    }

    public List<Flag> flags(long now) {
        return flags.stream().filter(flag -> flag.standing(now)).toList();
    }

    public boolean ready(long now) {
        return lastSpot == Long.MIN_VALUE || now < lastSpot || now - lastSpot >= SPOT_COOLDOWN;
    }

    public void spot(Player lookout, int x, int z, long now) {
        flags.removeIf(flag -> !flag.standing(now) || flag.lookout().equals(lookout.getUUID()));
        flags.add(new Flag(lookout.getUUID(), lookout.getGameProfile().getName(), x, z, now));
        while (flags.size() > FLAGS_AT_MOST) {
            flags.remove(0);
        }
        lastSpot = now;
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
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

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag saved = new ListTag();
        for (Flag flag : flags) {
            CompoundTag one = new CompoundTag();
            one.putUUID("Lookout", flag.lookout());
            one.putString("Name", flag.name());
            one.putInt("X", flag.x());
            one.putInt("Z", flag.z());
            one.putLong("Dropped", flag.dropped());
            saved.add(one);
        }
        tag.put("Flags", saved);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        flags.clear();
        for (Tag each : tag.getList("Flags", Tag.TAG_COMPOUND)) {
            Flag flag = read((CompoundTag) each);
            if (flag != null) {
                flags.add(flag);
            }
        }
    }

    @Nullable
    private static Flag read(CompoundTag tag) {
        if (!tag.hasUUID("Lookout")) {
            return null;
        }
        return new Flag(tag.getUUID("Lookout"), tag.getString("Name"), tag.getInt("X"), tag.getInt("Z"), tag.getLong("Dropped"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
