package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class OverheadWcSignBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<OverheadWcSignBlock> CODEC = simpleCodec(OverheadWcSignBlock::new);
    public static final BooleanProperty HANGING = BooleanProperty.create("hanging");
    public static final BooleanProperty STANDING = BooleanProperty.create("standing");
    public static final EnumProperty<Arrow> ARROW = EnumProperty.create("arrow", Arrow.class);
    public static final BooleanProperty OCCUPIED = WcSignBlock.OCCUPIED;
    private static final Arrow DEFAULT = Arrow.AHEAD;
    private static final float CHANGE_PITCH = 1.3F;
    private static final Map<Direction, VoxelShape> ON_WALL = TurnedShapes.of(Block.box(0, 2, 13, 16, 14, 16));
    private static final Map<Direction, VoxelShape> HUNG = TurnedShapes.of(Block.box(0, 2, 6.5, 16, 16, 9.5));
    private static final Map<Direction, VoxelShape> ON_FLOOR = TurnedShapes.of(Shapes.or(
        Block.box(0, 4, 6.5, 16, 16, 9.5),
        Block.box(2.25, 1, 7.25, 3.75, 4, 8.75), Block.box(12.25, 1, 7.25, 13.75, 4, 8.75),
        Block.box(1, 0, 5.5, 5, 1, 10.5), Block.box(11, 0, 5.5, 15, 1, 10.5), Block.box(5, 0, 7.5, 11, 0.5, 8.5)
    ));

    public enum Arrow implements StringRepresentable {
        AHEAD, LEFT, RIGHT, DOWN, NONE;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        Arrow step(int steps) {
            Arrow[] all = values();
            return all[Math.floorMod(ordinal() + steps, all.length)];
        }

        Arrow mirrored() {
            return this == LEFT ? RIGHT : this == RIGHT ? LEFT : this;
        }
    }

    public OverheadWcSignBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HANGING, false)
            .setValue(STANDING, false).setValue(ARROW, DEFAULT).setValue(OCCUPIED, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HANGING, STANDING, ARROW, OCCUPIED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction toward = Mounting.support(context, EnumSet.allOf(Mount.class));
        if (toward == null) {
            return null;
        }
        Mount mount = Mount.against(toward);
        Direction facing = mount == Mount.WALL ? toward.getOpposite() : context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing)
            .setValue(HANGING, mount == Mount.CEILING).setValue(STANDING, mount == Mount.FLOOR);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof OverheadWcSignBlockEntity sign) {
            sign.link();
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Map<Direction, VoxelShape> shapes = state.getValue(HANGING) ? HUNG : state.getValue(STANDING) ? ON_FLOOR : ON_WALL;
        return shapes.get(state.getValue(FACING));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            Arrow arrow = state.getValue(ARROW).step(player.isSecondaryUseActive() ? -1 : 1);
            level.setBlock(pos, state.setValue(ARROW, arrow), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ROTATE_ITEM, SoundSource.BLOCKS, 1.0F, CHANGE_PITCH);
            if (level.getBlockEntity(pos) instanceof OverheadWcSignBlockEntity sign && !sign.linked()) {
                sign.link();
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return super.mirror(state, mirror).setValue(ARROW, mirror == Mirror.NONE ? state.getValue(ARROW) : state.getValue(ARROW).mirrored());
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = new ItemStack(this);
        if (state.getValue(ARROW) != DEFAULT) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(ARROW, state.getValue(ARROW)));
        }
        return stack;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new OverheadWcSignBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof OverheadWcSignBlockEntity sign) {
                sign.tick();
            }
        };
    }
}
