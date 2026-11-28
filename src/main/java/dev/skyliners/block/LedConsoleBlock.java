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

public class LedConsoleBlock extends WideScreenBlock implements TouchPanelBlock {
    private static final MapCodec<LedConsoleBlock> CODEC = simpleCodec(LedConsoleBlock::new);
    public static final int CONSOLE_COLUMNS = 4;
    public static final int CONSOLE_ROWS = 2;

    public LedConsoleBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected int columnsOf(BlockState state) {
        return CONSOLE_COLUMNS;
    }

    @Override
    protected int rowsOf(BlockState state) {
        return CONSOLE_ROWS;
    }

    @Override
    protected BlockEntity newScreen(BlockPos pos, BlockState state) {
        return new LedConsoleBlockEntity(pos, state);
    }

    @Override
    public BlockPos panelOrigin(BlockState state, BlockPos pos) {
        return origin(state, pos);
    }

    @Override
    public int tileAt(BlockGetter level, BlockState state, BlockPos pos, BlockHitResult hit, Vec3 look) {
        Touch touch = touched(state, pos, hit, look);
        if (touch == null || !(level.getBlockEntity(origin(state, pos)) instanceof LedConsoleBlockEntity console)) {
            return -1;
        }
        double scale = rows(state);
        return console.layout().at(touch.across() / scale, touch.up() / scale);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!onFace(state, hit.getDirection())) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide && level.getBlockEntity(origin(state, pos)) instanceof LedConsoleBlockEntity console) {
            LedControls.Control control = LedControls.onConsole(tileAt(level, state, pos, hit, SableFlight.turnToPlot(level, pos, player.getLookAngle())));
            if (control != null) {
                console.touch(control);
                LedControls.sound(level, pos, control);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
