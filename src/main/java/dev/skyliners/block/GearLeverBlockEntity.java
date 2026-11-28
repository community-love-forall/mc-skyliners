package dev.skyliners.block;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class GearLeverBlockEntity extends BlockEntity {
    private static final int LOOK_TICKS = 10;
    private static final double HORN_HEIGHT = 30;
    private static final double HORN_SINK = 1.0;
    private static final int REFUSED_TICKS = 30;
    private static final float LEVER_VOLUME = 0.8F;
    private static final float HORN_VOLUME = 1.0F;

    private List<BlockPos> bays = List.of();
    private boolean linksChecked;
    private int refused;
    private boolean flashLit;

    public GearLeverBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.GEAR_LEVER_ENTITY.get(), pos, state);
    }

    public void configure(List<BlockPos> bays) {
        this.bays = List.copyOf(bays);
        linksChecked = true;
        setChanged();
    }

    public boolean down() {
        return getBlockState().getValue(GearLeverBlock.DOWN);
    }

    public boolean locked() {
        return level != null && legs(level).stream().allMatch(bay -> bay.motion() == RetractableLegBlockEntity.Motion.DOWN);
    }

    public double lowestWheels(Level level) {
        return legs(level).stream().mapToDouble(bay -> bay.aboveGround(level)).min().orElse(Double.MAX_VALUE);
    }

    public boolean lower(ServerLevel level) {
        if (legs(level).stream().anyMatch(bay -> !bay.roomToLower(level))) {
            return false;
        }
        throwTo(level, true);
        return true;
    }

    public boolean raise(ServerLevel level) {
        if (!SkylinersConfig.RETRACTABLE_GEAR.get() || legs(level).stream().anyMatch(bay -> bay.bearsWeight(level))) {
            return false;
        }
        throwTo(level, false);
        return true;
    }

    void pull(ServerLevel level, Player player) {
        boolean lowering = !down();
        if (lowering ? lower(level) : raise(level)) {
            player.displayClientMessage(Component.translatable("message.skyliners.gear." + (lowering ? "down" : "up")), true);
            return;
        }
        refused = REFUSED_TICKS;
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1.0F, 0.5F);
        light(level, GearLeverBlock.Lamps.RED);
        player.displayClientMessage(Component.translatable("message.skyliners.gear." + refusal(lowering)), true);
    }

    private static String refusal(boolean lowering) {
        if (lowering) {
            return "no_room";
        }
        return SkylinersConfig.RETRACTABLE_GEAR.get() ? "on_ground" : "fixed";
    }

    private void throwTo(ServerLevel level, boolean down) {
        BlockState state = getBlockState();
        if (state.getValue(GearLeverBlock.DOWN) != down) {
            level.setBlock(worldPosition, state.setValue(GearLeverBlock.DOWN, down), Block.UPDATE_ALL);
            level.playSound(null, worldPosition, SkylinersRegistry.GEAR_LEVER_SOUND.get(), SoundSource.BLOCKS, LEVER_VOLUME, down ? 0.95F : 1.05F);
        }
        follow(level, legs(level), down);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GearLeverBlockEntity lever) {
        if (level instanceof ServerLevel serverLevel && Math.floorMod(level.getGameTime() + pos.asLong(), LOOK_TICKS) == 0) {
            lever.look(serverLevel);
        }
    }

    private void look(ServerLevel level) {
        mendLinks(level);
        List<GearBayBlockEntity> legs = legs(level);
        follow(level, legs, down());
        boolean horn = horn(level, legs);
        if (horn) {
            level.playSound(null, worldPosition, SkylinersRegistry.GEAR_HORN.get(), SoundSource.BLOCKS, HORN_VOLUME, 1.0F);
        }
        refused = Math.max(0, refused - LOOK_TICKS);
        flashLit = !flashLit;
        light(level, lamps(legs, horn || refused > 0));
    }

    private static void follow(ServerLevel level, List<GearBayBlockEntity> legs, boolean down) {
        for (GearBayBlockEntity bay : legs) {
            if (down) {
                bay.lower(level);
            } else {
                bay.raise(level);
            }
        }
    }

    private boolean horn(ServerLevel level, List<GearBayBlockEntity> legs) {
        if (legs.stream().allMatch(bay -> bay.motion() == RetractableLegBlockEntity.Motion.DOWN)) {
            return false;
        }
        SableFlight.State state = SableFlight.read(this, nose());
        if (state == null || state.velocity().y > -HORN_SINK) {
            return false;
        }
        return legs.stream().anyMatch(bay -> bay.aboveGround(level) < HORN_HEIGHT);
    }

    private GearLeverBlock.Lamps lamps(List<GearBayBlockEntity> legs, boolean flashing) {
        if (flashing) {
            return flashLit ? GearLeverBlock.Lamps.RED : GearLeverBlock.Lamps.OFF;
        }
        if (legs.stream().allMatch(bay -> bay.motion() == RetractableLegBlockEntity.Motion.DOWN)) {
            return GearLeverBlock.Lamps.GREEN;
        }
        boolean up = legs.stream().allMatch(bay -> bay.motion() == RetractableLegBlockEntity.Motion.UP);
        return up ? GearLeverBlock.Lamps.OFF : GearLeverBlock.Lamps.RED;
    }

    private void light(ServerLevel level, GearLeverBlock.Lamps lamps) {
        BlockState state = getBlockState();
        if (state.getValue(GearLeverBlock.LAMPS) != lamps) {
            level.setBlock(worldPosition, state.setValue(GearLeverBlock.LAMPS, lamps), Block.UPDATE_CLIENTS);
        }
    }

    private List<GearBayBlockEntity> legs(Level level) {
        List<GearBayBlockEntity> legs = new ArrayList<>();
        for (BlockPos offset : bays) {
            if (level.getBlockEntity(worldPosition.offset(offset)) instanceof GearBayBlockEntity bay) {
                legs.add(bay);
            }
        }
        return legs;
    }

    private Direction nose() {
        return getBlockState().getValue(GearLeverBlock.FACING).getOpposite();
    }

    private void mendLinks(ServerLevel level) {
        if (!linksChecked) {
            linksChecked = true;
            Turning.mend(level, worldPosition, bays, state -> state.getBlock() instanceof GearBayBlock, this::turnLinks);
        }
    }

    private void turnLinks(Rotation turn) {
        bays = Turning.turn(bays, turn);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Bays", Relays.write(bays));
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        bays = Turning.turn(Relays.read(tag.getList("Bays", Tag.TAG_INT_ARRAY)), Turning.since(tag, getBlockState()));
    }
}
