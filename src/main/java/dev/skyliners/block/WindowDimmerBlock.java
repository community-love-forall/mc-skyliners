package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.compat.SableFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class WindowDimmerBlock extends WideScreenBlock implements TouchPanelBlock {
    private static final MapCodec<WindowDimmerBlock> CODEC = simpleCodec(WindowDimmerBlock::new);
    private static final TouchPanel.Tile BUTTONS = new TouchPanel.Tile(0.07, 0.06, 0.93, 0.93);
    private static final int BUTTON_COLUMNS = 2;
    public static final TouchPanel.Layout TILES = TouchPanel.Layout.grid(OvalWindowPieceBlock.DARKEST + 1, BUTTON_COLUMNS,
        BUTTONS.inset(-LedControls.INSET), true);

    public WindowDimmerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected int columnsOf(BlockState state) {
        return 1;
    }

    @Override
    protected BlockEntity newScreen(BlockPos pos, BlockState state) {
        return new WindowDimmerBlockEntity(pos, state);
    }

    @Override
    public BlockPos panelOrigin(BlockState state, BlockPos pos) {
        return origin(state, pos);
    }

    @Override
    public int tileAt(BlockGetter level, BlockState state, BlockPos pos, BlockHitResult hit, Vec3 look) {
        return TILES.at(touched(state, pos, hit, look));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!onFace(state, hit.getDirection())) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof WindowDimmerBlockEntity dimmer) {
            int dim = tileAt(level, state, pos, hit, SableFlight.turnToPlot(level, pos, player.getLookAngle()));
            if (dim >= 0) {
                dimmer.dim(dim);
                OvalWindowPieceBlock.chime(level, pos, dim);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
