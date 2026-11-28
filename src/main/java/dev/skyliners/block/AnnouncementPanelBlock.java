package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class AnnouncementPanelBlock extends TiledPanelBlock implements TouchPanelBlock {
    private static final MapCodec<AnnouncementPanelBlock> CODEC = simpleCodec(AnnouncementPanelBlock::new);
    public static final BooleanProperty REVERSED = BooleanProperty.create("reversed");

    public AnnouncementPanelBlock(Properties properties) {
        super(properties, true);
        registerDefaultState(defaultBlockState().setValue(REVERSED, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(REVERSED);
    }

    public static Announcement announcement(BlockState state) {
        int part = state.getValue(PART);
        return Announcement.values()[state.getValue(REVERSED) ? flipped(part) : part];
    }

    public static int part(Announcement announcement, BlockState state) {
        return state.getValue(REVERSED) ? flipped(announcement.ordinal()) : announcement.ordinal();
    }

    private static int flipped(int part) {
        return (ROWS - 1 - part / COLUMNS) * COLUMNS + part % COLUMNS;
    }

    @Override
    public int tileAt(BlockGetter level, BlockState state, BlockPos pos, BlockHitResult hit, Vec3 look) {
        return hit.getDirection() == face(state) ? announcement(state).ordinal() : -1;
    }

    @Override
    public BlockPos panelOrigin(BlockState state, BlockPos pos) {
        return origin(state, pos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int tile = tileAt(level, state, pos, hit, player.getLookAngle());
        if (tile < 0) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(panelOrigin(state, pos)) instanceof AnnouncementPanelBlockEntity panel) {
            panel.press(Announcement.values()[tile], serverPlayer);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new AnnouncementPanelBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof AnnouncementPanelBlockEntity panel) {
                panel.tick();
            }
        };
    }
}
