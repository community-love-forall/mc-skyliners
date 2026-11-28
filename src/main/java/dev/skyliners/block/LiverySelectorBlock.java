package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.airframe.Livery;
import dev.skyliners.autopilot.AutopilotBlockEntity;
import dev.skyliners.autopilot.Craft;
import dev.skyliners.compat.SableFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class LiverySelectorBlock extends WideScreenBlock implements TouchPanelBlock {
    private static final MapCodec<LiverySelectorBlock> CODEC = simpleCodec(LiverySelectorBlock::new);
    public static final int SELECTOR_COLUMNS = 4;
    private static final double MARGIN = 0.06;
    private static final double GAP = 0.06;

    public LiverySelectorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected int columnsOf(BlockState state) {
        return SELECTOR_COLUMNS;
    }

    @Override
    protected BlockEntity newScreen(BlockPos pos, BlockState state) {
        return new LiverySelectorBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!onFace(state, hit.getDirection())) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            int picture = tileAt(level, state, pos, hit, SableFlight.turnToPlot(level, pos, player.getLookAngle()));
            AutopilotBlockEntity painted = LiveryBoardBlock.painted(server, pos);
            LiveryBoardBlock.repaint(server, pos, player, Livery.swatch(painted == null ? Craft.ZEPPELIN : painted.craft(), picture));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockPos panelOrigin(BlockState state, BlockPos pos) {
        return origin(state, pos);
    }

    @Override
    public int tileAt(BlockGetter level, BlockState state, BlockPos pos, BlockHitResult hit, Vec3 look) {
        return pictures(rowHeight(state)).at(touched(state, pos, hit, look));
    }

    public static TouchPanel.Layout pictures(double height) {
        TouchPanel.Tile area = new TouchPanel.Tile(MARGIN - GAP / 2, MARGIN - GAP / 2, SELECTOR_COLUMNS - MARGIN + GAP / 2,
            height - MARGIN + GAP / 2);
        TouchPanel.Layout cells = TouchPanel.Layout.grid(Livery.SWATCH_ROWS * Livery.SWATCH_COLUMNS, Livery.SWATCH_COLUMNS, area, true);
        return new TouchPanel.Layout(cells.tiles().stream().map(cell -> cell.inset(GAP / 2)).toList());
    }
}
