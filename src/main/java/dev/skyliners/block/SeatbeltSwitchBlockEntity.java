package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.CabinAnnouncements;
import dev.skyliners.cabin.CurtainParting;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

public class SeatbeltSwitchBlockEntity extends LinkedControlBlockEntity {
    private static final Loaded<SeatbeltSwitchBlockEntity> LOADED = new Loaded<>(SeatbeltSwitchBlockEntity.class);
    private static final int CURTAINS_PER_TICK = 24;

    private List<BlockPos> curtains = List.of();
    private int nextCurtain = Integer.MAX_VALUE;

    public SeatbeltSwitchBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.SEATBELT_SWITCH_ENTITY.get(), pos, state);
    }

    public static List<SeatbeltSwitchBlockEntity> all(Level level) {
        return LOADED.in(level);
    }

    public boolean isOn() {
        return getBlockState().getValue(SeatbeltSwitchBlock.ON);
    }

    public void configureCurtains(List<BlockPos> curtains) {
        this.curtains = List.copyOf(curtains);
        setChanged();
    }

    public void turn(boolean on) {
        if (level == null || isOn() == on) {
            return;
        }
        level.setBlock(worldPosition, getBlockState().setValue(SeatbeltSwitchBlock.ON, on), Block.UPDATE_ALL);
        level.playSound(null, worldPosition, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6F, on ? 1.3F : 1.0F);
        resync();
        if (on) {
            openCurtains();
        }
    }

    private void openCurtains() {
        if (!(level instanceof ServerLevel server)) {
            return;
        }
        CurtainParting.forget(server, curtains.stream().map(worldPosition::offset).toList());
        for (BlockPos offset : curtains) {
            BlockPos at = worldPosition.offset(offset);
            if (level.isLoaded(at) && isShut(level.getBlockState(at))) {
                CurtainBlock.swish(level, at);
                nextCurtain = 0;
                setChanged();
                return;
            }
        }
    }

    void tick() {
        if (level == null || nextCurtain >= curtains.size()) {
            return;
        }
        for (int done = 0; done < CURTAINS_PER_TICK && nextCurtain < curtains.size(); done++, nextCurtain++) {
            BlockPos at = worldPosition.offset(curtains.get(nextCurtain));
            if (level.isLoaded(at) && isShut(level.getBlockState(at))) {
                level.setBlock(at, level.getBlockState(at).setValue(CurtainBlock.OPEN, true), Block.UPDATE_CLIENTS);
            }
        }
        setChanged();
    }

    private static boolean isShut(BlockState state) {
        return CurtainBlock.isCurtain(state) && !state.getValue(CurtainBlock.OPEN);
    }

    @Override
    protected List<BlockPos> links() {
        return Stream.concat(super.links().stream(), curtains.stream()).toList();
    }

    @Override
    protected boolean leadsTo(BlockState state) {
        return super.leadsTo(state) || CurtainBlock.isCurtain(state);
    }

    @Override
    protected void turnLinks(Rotation turn) {
        curtains = Turning.turn(curtains, turn);
        super.turnLinks(turn);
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
        tag.put("Curtains", Relays.write(curtains));
        tag.putInt("NextCurtain", Math.min(nextCurtain, curtains.size()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        curtains = Turning.turn(Relays.read(tag.getList("Curtains", Tag.TAG_INT_ARRAY)), Turning.since(tag, getBlockState()));
        nextCurtain = tag.getInt("NextCurtain");
    }
}
