package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class NeonSignBlock extends HorizontalDirectionalBlock {
    private static final MapCodec<NeonSignBlock> CODEC = simpleCodec(NeonSignBlock::new);
    public static final EnumProperty<Design> DESIGN = EnumProperty.create("design", Design.class);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final int GLOW = 8;
    private static final float SWITCH_VOLUME = 0.7F;
    private static final float NEXT_PITCH = 1.15F;
    private static final Map<Direction, VoxelShape> SHAPES = TurnedShapes.of(Block.box(0, 0, 13.5, 16, 16, 16));

    public enum Design implements StringRepresentable {
        COCKTAIL,
        NOTE,
        PLANET,
        ROCKET,
        LIPS,
        BOLT;

        public Design next() {
            return values()[(ordinal() + 1) % values().length];
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public NeonSignBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(DESIGN, Design.COCKTAIL).setValue(LIT, true));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, DESIGN, LIT);
    }

    public static int glow(BlockState state) {
        return state.getValue(LIT) ? GLOW : 0;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clicked = context.getClickedFace();
        Direction facing = clicked.getAxis().isHorizontal() ? clicked : context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            switchOver(server, state, pos, player.isSecondaryUseActive());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void switchOver(ServerLevel level, BlockState state, BlockPos pos, boolean nextPicture) {
        if (nextPicture) {
            level.setBlock(pos, state.setValue(DESIGN, state.getValue(DESIGN).next()).setValue(LIT, true), Block.UPDATE_ALL);
            level.playSound(null, pos, SkylinersRegistry.NEON_ON.get(), SoundSource.BLOCKS, SWITCH_VOLUME, NEXT_PITCH);
            return;
        }
        boolean lit = !state.getValue(LIT);
        level.setBlock(pos, state.setValue(LIT, lit), Block.UPDATE_ALL);
        level.playSound(null, pos, (lit ? SkylinersRegistry.NEON_ON : SkylinersRegistry.NEON_OFF).get(), SoundSource.BLOCKS, SWITCH_VOLUME, 1.0F);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        ItemStack stack = new ItemStack(this);
        if (state.getValue(DESIGN) != Design.COCKTAIL) {
            stack.set(DataComponents.BLOCK_STATE, BlockItemStateProperties.EMPTY.with(DESIGN, state.getValue(DESIGN)));
        }
        return stack;
    }
}
