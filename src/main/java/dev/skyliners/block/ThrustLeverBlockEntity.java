package dev.skyliners.block;

import dev.skyliners.SkylinersRegistry;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ThrustLeverBlockEntity extends BlockEntity implements Control {
    private List<BlockPos> relays = List.of();
    private boolean linksChecked;

    public ThrustLeverBlockEntity(BlockPos pos, BlockState state) {
        super(SkylinersRegistry.THRUST_LEVER_ENTITY.get(), pos, state);
    }

    public void configure(List<BlockPos> relays) {
        this.relays = List.copyOf(relays);
        linksChecked = true;
        setChanged();
    }

    @Override
    public void resync() {
        drive(ThrustLeverBlock.power(getBlockState()));
    }

    void drive(int power) {
        if (level != null && !AutopilotBlockEntity.spools(level, worldPosition)) {
            mendLinks();
            Relays.drive(level, worldPosition, relays, power);
        }
    }

    private void mendLinks() {
        if (!linksChecked && level != null) {
            linksChecked = true;
            Turning.mend(level, worldPosition, relays, Relays::isRelay, this::turnLinks);
        }
    }

    private void turnLinks(Rotation turn) {
        relays = Turning.turn(relays, turn);
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Relays", Relays.write(relays));
        Turning.save(tag, getBlockState());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        relays = Turning.turn(Relays.read(tag.getList("Relays", Tag.TAG_INT_ARRAY)), Turning.since(tag, getBlockState()));
    }
}
