package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.compat.SableFlight;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class LiftBoardBlock extends WideScreenBlock implements TouchPanelBlock {
    private static final MapCodec<LiftBoardBlock> CODEC = simpleCodec(LiftBoardBlock::new);
    public static final int BOARD_COLUMNS = 1;
    public static final int BOARD_ROWS = 2;
    public static final double MARGIN = 0.07;
    public static final int ROW_BUTTONS = 2;
    public static final double FACE_WIDTH = (double) BOARD_COLUMNS / BOARD_ROWS;
    public static final double FACE_HEIGHT = UPRIGHT_HEIGHT;
    private static final float TOUCHED_PITCH = 1.6F;
    private static final float BUSY_PITCH = 0.6F;

    public LiftBoardBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected int columnsOf(BlockState state) {
        return BOARD_COLUMNS;
    }

    @Override
    protected int rowsOf(BlockState state) {
        return BOARD_ROWS;
    }

    @Override
    protected BlockEntity newScreen(BlockPos pos, BlockState state) {
        return new LiftBoardBlockEntity(pos, state);
    }

    public static TouchPanel.Layout buttons(int floors, double width, double height) {
        return TouchPanel.Layout.grid(floors, ROW_BUTTONS, new TouchPanel.Tile(MARGIN, MARGIN, width - MARGIN, height - MARGIN), false);
    }

    @Override
    public BlockPos panelOrigin(BlockState state, BlockPos pos) {
        return origin(state, pos);
    }

    @Override
    public int tileAt(BlockGetter level, BlockState state, BlockPos pos, BlockHitResult hit, Vec3 look) {
        BlockPos origin = origin(state, pos);
        Touch touch = touched(state, pos, hit, look);
        if (touch == null || !(level.getBlockEntity(origin) instanceof LiftBoardBlockEntity board) || board.lift() == null) {
            return -1;
        }
        LiftMachineBlockEntity lift = board.lift();
        if (!lift.inside(origin, board.landing())) {
            return board.landing();
        }
        return buttons(lift.landings().size(), FACE_WIDTH, FACE_HEIGHT).at(touch.across() / BOARD_ROWS, touch.up() / BOARD_ROWS);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!onFace(state, hit.getDirection())) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            int floor = tileAt(level, state, pos, hit, SableFlight.turnToPlot(level, pos, player.getLookAngle()));
            BlockPos origin = origin(state, pos);
            if (floor >= 0 && server.getBlockEntity(origin) instanceof LiftBoardBlockEntity board) {
                ask(server, origin, board, floor);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void ask(ServerLevel level, BlockPos origin, LiftBoardBlockEntity board, int floor) {
        LiftMachineBlockEntity lift = board.lift();
        if (lift == null) {
            return;
        }
        boolean inside = lift.inside(origin, board.landing());
        boolean taken = inside ? lift.ask(level, board.landing(), floor) : lift.call(level, board.landing());
        level.playSound(null, origin, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.5F, taken ? TOUCHED_PITCH : BUSY_PITCH);
    }
}
