package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import java.util.List;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class LedConsoleBlockEntity extends BlockEntity {
    private static final long EVERY_STORY = -1L;
    private static final int CLIMB_TICKS = 3;

    private List<BlockPos> panels = List.of();
    private int[] spans = new int[0];
    private long picked = EVERY_STORY;
    private boolean gathering;

    public LedConsoleBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.LED_CONSOLE_ENTITY.get(), pos, state);
    }

    public void wire(List<BlockPos> panels, int[] spans) {
        this.panels = List.copyOf(panels);
        this.spans = spans.clone();
        setChanged();
    }

    public TouchPanel.Layout layout() {
        return LedControls.console(spans, stories());
    }

    public int stories() {
        return Math.min(panels.size(), spans.length / 2);
    }

    public boolean picks(int story) {
        return (picked >> story & 1) != 0;
    }

    public boolean picksAll() {
        return (~picked & ((1L << stories()) - 1)) == 0;
    }

    @Nullable
    public LedPanelBlockEntity panel(int story) {
        if (level == null || story < 0 || story >= stories()) {
            return null;
        }
        return level.getBlockEntity(worldPosition.offset(panels.get(story))) instanceof LedPanelBlockEntity panel ? panel : null;
    }

    void touch(LedControls.Control control) {
        switch (control) {
            case LedControls.Story story -> pick(story.story());
            case LedControls.WholeRocket whole -> pickAll();
            case LedControls.Windows windows -> climb((panel, delay) -> panel.dimWindows(windows.dim(), delay));
            default -> climb((panel, delay) -> panel.change(setting -> LedControls.changed(setting, control), delay));
        }
    }

    private void pick(int story) {
        long band = 1L << story;
        if (!gathering) {
            picked = band;
        } else if (picked != band) {
            picked ^= band;
        }
        gathering = true;
        changed();
    }

    private void pickAll() {
        picked = EVERY_STORY;
        gathering = false;
        changed();
    }

    private void climb(BiConsumer<LedPanelBlockEntity, Integer> change) {
        gathering = false;
        int climbed = 0;
        for (int story = 0; story < stories(); story++) {
            if (!picks(story)) {
                continue;
            }
            LedPanelBlockEntity panel = panel(story);
            if (panel != null) {
                change.accept(panel, climbed * CLIMB_TICKS);
            }
            climbed++;
        }
    }

    private void changed() {
        setChanged();
        if (level != null) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Panels", Relays.write(panels));
        Turning.save(tag, getBlockState());
        tag.putIntArray("Spans", spans);
        tag.putLong("Picked", picked);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        panels = Turning.turn(Relays.read(tag.getList("Panels", Tag.TAG_INT_ARRAY)), Turning.since(tag, getBlockState()));
        spans = tag.getIntArray("Spans");
        picked = tag.contains("Picked", Tag.TAG_LONG) ? tag.getLong("Picked") : pickedBefore(tag);
    }

    private long pickedBefore(CompoundTag tag) {
        int story = tag.contains("Selected", Tag.TAG_INT) ? tag.getInt("Selected") : -1;
        return story < 0 || story >= stories() ? EVERY_STORY : 1L << story;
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
