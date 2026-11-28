package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class ShaftDecorBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<ShaftDecorBlock> CODEC = simpleCodec(ShaftDecorBlock::new);
    public static final EnumProperty<Kind> KIND = EnumProperty.create("kind", Kind.class);
    public static final EnumProperty<Along> ALONG = EnumProperty.create("along", Along.class);
    public static final EnumProperty<Row> ROW = EnumProperty.create("row", Row.class);
    public static final EnumProperty<Mount> MOUNT = Mount.property(Mount.CEILING, Mount.WALL, Mount.FLOOR);
    private static final double DEPTH = 5;
    private static final Map<Direction, VoxelShape> SHAPES = TurnedShapes.of(Block.box(0, 0, 16 - DEPTH, 16, 16, 16));
    private static final Map<Kind, Map<Direction, VoxelShape>> STANDING = Map.of(
        Kind.ENTRY, TurnedShapes.of(Shapes.or(
            Block.box(4, 0, 5, 12, 1.5, 11), Block.box(7, 1.5, 7, 9, 6, 9), Block.box(1, 6, 6.25, 15, 16, 9))),
        Kind.MESS, TurnedShapes.of(Shapes.or(Block.box(2, 0, 0.5, 14, 5, 15.5), Block.box(2, 5, 2.5, 14, 10, 13.5),
            Block.box(2, 10, 4.5, 14, 15.5, 11.5))),
        Kind.GREENHOUSE, TurnedShapes.of(Block.box(3.5, 0, 3.5, 12.5, 13, 12.5)),
        Kind.POOL, TurnedShapes.of(Shapes.or(Block.box(5, 0, 8, 11, 1, 14), Block.box(6.75, 1, 9.75, 9.25, 16, 12.25),
            Block.box(2.75, 3.75, 7.75, 13.25, 14.25, 10))),
        Kind.CLUB, TurnedShapes.of(Shapes.or(
            Block.box(2.5, 0, 3.5, 7.5, 15.5, 8.5), Block.box(8.5, 0, 8, 13.5, 12, 13))),
        Kind.LAB, TurnedShapes.of(Shapes.or(
            Block.box(0.25, 0, 3, 15.75, 1.75, 13), Block.box(0.25, 1.75, 5.75, 15.75, 15, 9))));
    private static final Map<Kind, Map<Direction, VoxelShape>> HUNG = Map.of(
        Kind.ENTRY, TurnedShapes.of(Shapes.or(
            Block.box(1, 3, 6.25, 15, 13, 9.75), Block.box(3, 13, 7, 5, 16, 9), Block.box(11, 13, 7, 13, 16, 9))),
        Kind.MESS, TurnedShapes.of(Shapes.or(
            Block.box(1, 2, 7, 15, 13, 9), Block.box(3, 13, 7, 5, 16, 9), Block.box(11, 13, 7, 13, 16, 9))),
        Kind.BUNKS, TurnedShapes.of(Block.box(1, 0.5, 4.5, 15, 16, 11.5)),
        Kind.GREENHOUSE, TurnedShapes.of(Block.box(1, 3, 1, 15, 16, 15)),
        Kind.CLUB, TurnedShapes.of(Shapes.or(
            Block.box(1, 7.75, 3.75, 15, 16, 6.25), Block.box(1, 3.75, 9.75, 15, 16, 12.25))));

    public enum Kind implements StringRepresentable {
        ENTRY(3, SoundType.METAL),
        CARGO(0, SoundType.WOOL),
        MESS(0, SoundType.WOOD),
        BUNKS(6, SoundType.GLASS),
        GREENHOUSE(0, SoundType.VINE),
        POOL(0, SoundType.WOOL),
        CLUB(8, SoundType.GLASS),
        LAB(0, SoundType.METAL),
        OBSERVATION(0, SoundType.WOOL);

        private final int glow;
        private final SoundType sound;

        Kind(int glow, SoundType sound) {
            this.glow = glow;
            this.sound = sound;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Along implements StringRepresentable {
        OUTER_LEFT,
        LEFT,
        MIDDLE,
        RIGHT,
        OUTER_RIGHT;

        public static Along of(int right) {
            return values()[MIDDLE.ordinal() + right];
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Row implements StringRepresentable {
        BOTTOM,
        LOWER,
        MIDDLE,
        UPPER,
        TOP;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public ShaftDecorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(KIND, Kind.OBSERVATION)
            .setValue(ALONG, Along.OUTER_LEFT).setValue(ROW, Row.MIDDLE).setValue(MOUNT, Mount.WALL));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, KIND, ALONG, ROW, MOUNT);
    }

    public BlockState piece(Kind kind, Direction facing, Along along, Row row) {
        return defaultBlockState().setValue(KIND, kind).setValue(FACING, facing).setValue(ALONG, along).setValue(ROW, row);
    }

    public static Direction right(Direction facing) {
        return facing.getCounterClockWise();
    }

    public static int glow(BlockState state) {
        return state.getValue(KIND).glow;
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return state.getValue(KIND).sound;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction toward = Mounting.support(context, mounts(kindOf(context.getItemInHand())));
        if (toward == null) {
            return null;
        }
        Mount mount = Mount.against(toward);
        Direction facing = mount == Mount.WALL ? toward.getOpposite() : context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(MOUNT, mount).setValue(FACING, facing);
    }

    private Kind kindOf(ItemStack stack) {
        Kind kind = stack.getOrDefault(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY).get(KIND);
        return kind == null ? defaultBlockState().getValue(KIND) : kind;
    }

    private static Set<Mount> mounts(Kind kind) {
        Set<Mount> mounts = EnumSet.of(Mount.WALL);
        if (STANDING.containsKey(kind)) {
            mounts.add(Mount.FLOOR);
        }
        if (HUNG.containsKey(kind)) {
            mounts.add(Mount.CEILING);
        }
        return mounts;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Map<Kind, Map<Direction, VoxelShape>> small = switch (state.getValue(MOUNT)) {
            case FLOOR -> STANDING;
            case CEILING -> HUNG;
            case WALL -> Map.of();
        };
        return small.getOrDefault(state.getValue(KIND), SHAPES).get(state.getValue(FACING));
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = new ItemStack(this);
        BlockState plain = defaultBlockState().setValue(FACING, state.getValue(FACING))
            .setValue(MOUNT, state.getValue(MOUNT));
        if (state != plain) {
            BlockItemStateProperties piece = BlockItemStateProperties.EMPTY.with(KIND, state.getValue(KIND))
                .with(ALONG, state.getValue(ALONG)).with(ROW, state.getValue(ROW));
            stack.set(DataComponents.BLOCK_STATE, piece);
        }
        return stack;
    }
}
