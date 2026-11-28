package dev.skyliners.airframe;

import dev.skyliners.SkylinersConfig;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.block.CrewLockerBlock;
import dev.skyliners.block.CrewLockerBlockEntity;
import dev.skyliners.block.JumpSwitchBlock;
import dev.skyliners.block.LinkedControlBlockEntity;
import dev.skyliners.block.PaperPlaneBoxBlock;
import dev.skyliners.block.ParachuteRackBlock;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

final class ZeppelinSkyDeckLaunch implements ZeppelinPiece {
    private static final int OUT = 2;
    private static final int RACK_AFT = 2;
    private static final int SWITCH_AFT = 1;
    private static final int LIGHT_AFT = 0;
    private static final int BOX_AFT = 2;
    private static final int LOCKER_AFT = -2;
    private static final int FLARES = 4;

    private final ZeppelinLayout layout;

    ZeppelinSkyDeckLaunch(ZeppelinLayout layout) {
        this.layout = layout;
    }

    @Override
    public boolean wanted(ZeppelinOptions options) {
        return SkylinersConfig.SKY_DECK_LAUNCH.get();
    }

    @Override
    public boolean fits(ZeppelinSize size) {
        return true;
    }

    @Override
    public void build() {
        int z = ZeppelinSkyDeck.station(layout);
        int deck = ZeppelinSkyDeck.floor(layout);
        if (!layout.stateAt(0, deck, z).is(SkylinersRegistry.ZEPPELIN_CATWALK.get())) {
            return;
        }
        int y = deck + 1;
        place(-OUT, y, z + RACK_AFT, SkylinersRegistry.PARACHUTE_RACK.get().defaultBlockState().setValue(ParachuteRackBlock.FACING, Direction.EAST));
        jumpLight(y, z);
        place(OUT, y, z + BOX_AFT, SkylinersRegistry.PAPER_PLANE_BOX.get().defaultBlockState().setValue(PaperPlaneBoxBlock.FACING, Direction.WEST));
        locker(y, z + LOCKER_AFT);
    }

    private void jumpLight(int y, int z) {
        BlockPos light = new BlockPos(-OUT, y, z + LIGHT_AFT);
        BlockPos at = new BlockPos(-OUT, y, z + SWITCH_AFT);
        if (!place(light.getX(), light.getY(), light.getZ(), SkylinersRegistry.JUMP_LIGHT.get().defaultBlockState())) {
            return;
        }
        BlockPos relay = light.below();
        layout.set(relay.getX(), relay.getY(), relay.getZ(), SkylinersRegistry.HULL_RELAY.get().defaultBlockState());
        if (layout.stateAt(light.getX() - 1, y, light.getZ()).is(SkylinersRegistry.CABIN_RAIL.get())) {
            layout.clear(light.getX() - 1, y, light.getZ());
        }
        if (!place(at.getX(), at.getY(), at.getZ(), SkylinersRegistry.JUMP_SWITCH.get().defaultBlockState().setValue(JumpSwitchBlock.FACING, Direction.EAST))) {
            return;
        }
        layout.fit(at, (blockEntity, rotation) -> {
            if (blockEntity instanceof LinkedControlBlockEntity control) {
                control.configure(Map.of(JumpSwitchBlock.LIGHTS, List.of(relay.subtract(at).rotate(rotation))));
            }
        });
    }

    private void locker(int y, int z) {
        BlockState locker = SkylinersRegistry.CREW_LOCKER.get().defaultBlockState().setValue(CrewLockerBlock.FACING, Direction.WEST);
        if (!place(OUT, y, z, locker)) {
            return;
        }
        layout.fit(new BlockPos(OUT, y, z), (blockEntity, rotation) -> {
            if (blockEntity instanceof CrewLockerBlockEntity stock) {
                stock.setItem(0, new ItemStack(SkylinersRegistry.LANDING_TARGET_ITEM.get()));
                stock.setItem(1, new ItemStack(SkylinersRegistry.SIGNAL_FLARE_ITEM.get(), FLARES));
            }
        });
    }

    private boolean place(int x, int y, int z, BlockState state) {
        if (!layout.isOpen(x, y, z) || !layout.stateAt(x, y - 1, z).is(SkylinersRegistry.ZEPPELIN_CATWALK.get())) {
            return false;
        }
        layout.set(x, y, z, state);
        return true;
    }
}
