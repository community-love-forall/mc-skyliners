package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class GirderDecorBlock extends Block {
    private static final MapCodec<GirderDecorBlock> CODEC = simpleCodec(GirderDecorBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final EnumProperty<Mount> MOUNT = Mount.property(Mount.CEILING, Mount.WALL, Mount.FLOOR);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final int FAIRY_GLOW = 7;
    private static final int SPOTLIGHT_GLOW = 10;
    private static final VoxelShape ALONG_X = Block.box(0, 2, 3, 16, 16, 13);
    private static final VoxelShape ALONG_Z = Block.box(3, 2, 0, 13, 16, 16);
    private static final Map<Kind, Map<Direction, VoxelShape>> ON_WALL = byFacing(GirderDecorBlock::onWall);
    private static final Map<Kind, Map<Direction, VoxelShape>> ON_FLOOR = byFacing(GirderDecorBlock::onFloor);

    public enum Kind implements StringRepresentable {
        MISSION_PATCHES(true, SoundType.WOOL),
        CHAIN_HOIST(false, SoundType.CHAIN),
        POT_RACK(true, SoundType.COPPER),
        FAIRY_LIGHTS(true, SoundType.GLASS),
        HANGING_BASKET(false, SoundType.AZALEA),
        BUNTING(true, SoundType.WOOL),
        SPOTLIGHT(true, SoundType.METAL),
        CABLE_TRAY(false, SoundType.METAL);

        private final boolean twoLooks;
        private final SoundType sound;

        Kind(boolean twoLooks, SoundType sound) {
            this.twoLooks = twoLooks;
            this.sound = sound;
        }

        public boolean twoLooks() {
            return twoLooks;
        }

        public boolean twoBlocksLong() {
            return this == POT_RACK || this == FAIRY_LIGHTS || this == BUNTING;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Part implements StringRepresentable {
        FIRST,
        SECOND;

        public Part other() {
            return this == FIRST ? SECOND : FIRST;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public GirderDecorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(KIND, Kind.CHAIN_HOIST).setValue(PART, Part.FIRST)
            .setValue(MOUNT, Mount.CEILING).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, KIND, PART, MOUNT, FACING);
    }

    public BlockState hung(Kind kind, Direction.Axis axis, Part part) {
        return defaultBlockState().setValue(KIND, kind).setValue(AXIS, axis).setValue(PART, part);
    }

    public static int light(BlockState state) {
        return switch (state.getValue(KIND)) {
            case FAIRY_LIGHTS -> FAIRY_GLOW;
            case SPOTLIGHT -> SPOTLIGHT_GLOW;
            default -> 0;
        };
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return state.getValue(KIND).sound;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction toward = Mounting.support(context, MOUNT.getPossibleValues());
        if (toward == null) {
            return null;
        }
        return switch (Mount.against(toward)) {
            case CEILING -> defaultBlockState().setValue(AXIS, hangingAlong(context));
            case WALL -> facingToward(defaultBlockState().setValue(MOUNT, Mount.WALL), toward.getOpposite());
            case FLOOR -> facingToward(defaultBlockState().setValue(MOUNT, Mount.FLOOR), context.getHorizontalDirection().getOpposite());
        };
    }

    private static Direction.Axis hangingAlong(BlockPlaceContext context) {
        BlockState above = context.getLevel().getBlockState(context.getClickedPos().above());
        boolean underGirder = above.getBlock() instanceof SteelGirderBlock && above.getValue(RotatedPillarBlock.AXIS).isHorizontal();
        return underGirder ? above.getValue(RotatedPillarBlock.AXIS) : context.getHorizontalDirection().getAxis();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(MOUNT)) {
            case CEILING -> state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
            case WALL -> ON_WALL.get(state.getValue(KIND)).get(state.getValue(FACING));
            case FLOOR -> ON_FLOOR.get(state.getValue(KIND)).get(state.getValue(FACING));
        };
    }

    private static Map<Kind, Map<Direction, VoxelShape>> byFacing(Function<Kind, VoxelShape> facingNorth) {
        Map<Kind, Map<Direction, VoxelShape>> shapes = new EnumMap<>(Kind.class);
        for (Kind kind : Kind.values()) {
            shapes.put(kind, TurnedShapes.of(facingNorth.apply(kind)));
        }
        return shapes;
    }

    private static VoxelShape onWall(Kind kind) {
        return switch (kind) {
            case MISSION_PATCHES -> Block.box(1, 1, 13.75, 15, 16, 16);
            case CHAIN_HOIST -> Block.box(4, 0, 1.5, 12, 16, 16);
            case POT_RACK -> Block.box(0, 0, 9.5, 16, 13, 16);
            case FAIRY_LIGHTS -> Block.box(0, 8.5, 13.5, 16, 16, 16);
            case HANGING_BASKET -> Block.box(3.5, 0, 3, 12.5, 16, 16);
            case BUNTING -> Block.box(0, 5, 13.5, 16, 16, 16);
            case SPOTLIGHT -> Block.box(4.5, 3, 3, 11.5, 16, 16);
            case CABLE_TRAY -> Block.box(0, 2.5, 6.5, 16, 12, 16);
        };
    }

    private static VoxelShape onFloor(Kind kind) {
        return switch (kind) {
            case MISSION_PATCHES -> Block.box(1, 0, 6.25, 15, 16, 12.25);
            case CHAIN_HOIST -> Block.box(0.75, 0, 0.5, 15.25, 16, 15.5);
            case POT_RACK -> Block.box(0, 0, 3, 16, 16, 13);
            case FAIRY_LIGHTS -> Block.box(4.5, 0, 4.5, 11.5, 12.25, 11.5);
            case HANGING_BASKET -> Block.box(4, 0, 4, 12, 16, 12);
            case BUNTING -> Block.box(0, 0, 6, 16, 16, 10);
            case SPOTLIGHT -> Block.box(2.75, 0, 4.5, 13.25, 16, 13.25);
            case CABLE_TRAY -> Block.box(0, 0, 1, 16, 2.5, 15);
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        if (state.getValue(MOUNT) == Mount.CEILING) {
            return runningToward(state, rotation.rotate(eastOrSouth(state)));
        }
        return facingToward(state, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (state.getValue(MOUNT) == Mount.CEILING) {
            return runningToward(state, mirror.mirror(eastOrSouth(state)));
        }
        BlockState mirrored = facingToward(state, mirror.mirror(state.getValue(FACING)));
        boolean swapped = mirror != Mirror.NONE && state.getValue(KIND).twoBlocksLong();
        return swapped ? mirrored.setValue(PART, state.getValue(PART).other()) : mirrored;
    }

    private static Direction eastOrSouth(BlockState state) {
        return Direction.fromAxisAndDirection(state.getValue(AXIS), Direction.AxisDirection.POSITIVE);
    }

    private static BlockState runningToward(BlockState state, Direction toward) {
        BlockState turned = state.setValue(AXIS, toward.getAxis());
        boolean reversed = toward.getAxisDirection() == Direction.AxisDirection.NEGATIVE && state.getValue(KIND).twoLooks();
        return reversed ? turned.setValue(PART, state.getValue(PART).other()) : turned;
    }

    private static BlockState facingToward(BlockState state, Direction facing) {
        return state.setValue(FACING, facing).setValue(AXIS, facing.getClockWise().getAxis());
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = new ItemStack(this);
        if (state.getValue(KIND) != Kind.CHAIN_HOIST || state.getValue(PART) != Part.FIRST) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(KIND, state.getValue(KIND)).with(PART, state.getValue(PART)));
        }
        return stack;
    }
}
