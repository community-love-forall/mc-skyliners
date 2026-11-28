package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.airport.Sky;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class AtisScreenBlockEntity extends BlockEntity {
    private static final int LOOK_EVERY = 20;
    private static final int LETTERS = 26;

    private int letter;
    @Nullable
    private Sky reported;

    public AtisScreenBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.ATIS_SCREEN_ENTITY.get(), pos, state);
    }

    public char letter() {
        return (char) ('A' + letter);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AtisScreenBlockEntity screen) {
        if (level.getGameTime() % LOOK_EVERY != 0) {
            return;
        }
        Sky now = Sky.at(level, pos);
        if (now == screen.reported) {
            return;
        }
        if (screen.reported != null) {
            screen.letter = (screen.letter + 1) % LETTERS;
        }
        screen.reported = now;
        screen.setChanged();
        level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Letter", letter);
        if (reported != null) {
            tag.putString("Sky", reported.name());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        letter = Math.floorMod(tag.getInt("Letter"), LETTERS);
        reported = Sky.named(tag.getString("Sky"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
