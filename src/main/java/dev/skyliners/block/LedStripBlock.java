package dev.skyliners.block;

import com.google.common.collect.ImmutableMap;
import dev.skyliners.SkylinersRegistry;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LedStripBlock extends Block {
    public static final int BRIGHTEST = 3;
    public static final IntegerProperty BRIGHTNESS = IntegerProperty.create("brightness", 0, BRIGHTEST);
    public static final BooleanProperty CEILING = BooleanProperty.create("ceiling");
    public static final Map<Direction, BooleanProperty> WALLS = Map.of(
        Direction.NORTH, BlockStateProperties.NORTH,
        Direction.EAST, BlockStateProperties.EAST,
        Direction.SOUTH, BlockStateProperties.SOUTH,
        Direction.WEST, BlockStateProperties.WEST);
    public static final int BAR = 2;
    private static final int[] LIGHT = {0, 5, 9, 12};
    private static final double HIGH_ON_THE_SIDE = 0.5;

    private final ImmutableMap<BlockState, VoxelShape> shapes;

    public LedStripBlock(Properties properties) {
        super(properties);
        BlockState plain = stateDefinition.any().setValue(CEILING, false).setValue(BRIGHTNESS, BRIGHTEST);
        for (BooleanProperty wall : WALLS.values()) {
            plain = plain.setValue(wall, false);
        }
        registerDefaultState(plain);
        shapes = getShapeForEachState(LedStripBlock::bars);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.NORTH, BlockStateProperties.EAST, BlockStateProperties.SOUTH, BlockStateProperties.WEST, CEILING, BRIGHTNESS);
    }

    public static int light(BlockState state) {
        return LIGHT[state.getValue(BRIGHTNESS)];
    }

    public static boolean runsAlong(BlockState state, Direction side) {
        BooleanProperty wall = WALLS.get(side);
        return wall != null && state.getValue(wall);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        boolean high = context.getClickLocation().y - context.getClickedPos().getY() > HIGH_ON_THE_SIDE;
        boolean ceiling = clicked == Direction.DOWN || clicked != Direction.UP && high;
        BlockState strip = defaultBlockState().setValue(CEILING, ceiling);
        boolean any = false;
        for (Map.Entry<Direction, BooleanProperty> wall : WALLS.entrySet()) {
            boolean solid = solidBeside(context, wall.getKey());
            strip = strip.setValue(wall.getValue(), solid);
            any |= solid;
        }
        if (!any) {
            strip = strip.setValue(WALLS.get(clicked.getAxis().isHorizontal() ? clicked.getOpposite() : context.getHorizontalDirection()), true);
        }
        return strip.setValue(BRIGHTNESS, brightnessBeside(context, ceiling));
    }

    private boolean solidBeside(BlockPlaceContext context, Direction side) {
        BlockPos at = context.getClickedPos().relative(side);
        BlockState beside = context.getLevel().getBlockState(at);
        return !beside.is(this) && !beside.getCollisionShape(context.getLevel(), at).isEmpty();
    }

    private int brightnessBeside(BlockPlaceContext context, boolean ceiling) {
        for (Direction side : WALLS.keySet()) {
            BlockState beside = context.getLevel().getBlockState(context.getClickedPos().relative(side));
            if (beside.is(this) && beside.getValue(CEILING) == ceiling) {
                return beside.getValue(BRIGHTNESS);
            }
        }
        return BRIGHTEST;
    }

    private static VoxelShape bars(BlockState state) {
        double y0 = state.getValue(CEILING) ? 16 - BAR : 0;
        VoxelShape shape = Shapes.empty();
        for (Direction side : WALLS.keySet()) {
            if (runsAlong(state, side)) {
                shape = Shapes.or(shape, bar(side, y0));
            }
        }
        return shape;
    }

    private static VoxelShape bar(Direction side, double y0) {
        return switch (side) {
            case NORTH -> Block.box(0, y0, 0, 16, y0 + BAR, BAR);
            case SOUTH -> Block.box(0, y0, 16 - BAR, 16, y0 + BAR, 16);
            case WEST -> Block.box(0, y0, 0, BAR, y0 + BAR, 16);
            default -> Block.box(16 - BAR, y0, 0, 16, y0 + BAR, 16);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes.get(state);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        return new ItemStack(SkylinersRegistry.LED_STRIP_ITEM.get());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState turned = state;
        for (Map.Entry<Direction, BooleanProperty> wall : WALLS.entrySet()) {
            turned = turned.setValue(WALLS.get(rotation.rotate(wall.getKey())), state.getValue(wall.getValue()));
        }
        return turned;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = state;
        for (Map.Entry<Direction, BooleanProperty> wall : WALLS.entrySet()) {
            mirrored = mirrored.setValue(WALLS.get(mirror.mirror(wall.getKey())), state.getValue(wall.getValue()));
        }
        return mirrored;
    }
}
