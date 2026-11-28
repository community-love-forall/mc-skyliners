package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.compat.SableFlight;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CockpitDisplayBlock extends HorizontalDirectionalBlock implements EntityBlock {
    private static final MapCodec<CockpitDisplayBlock> CODEC = simpleCodec(CockpitDisplayBlock::new);
    public static final BooleanProperty HOLDER = BooleanProperty.create("holder");
    public static final EnumProperty<Shows> SHOWS = EnumProperty.create("shows", Shows.class);
    public static final BooleanProperty SOLID = BooleanProperty.create("solid");
    static final int HOLDER_REACH = 4;
    static final int ROWS = 2;
    public static final float DEPTH = 0.1F;
    private static final double LOOK_BACK = 1.5;

    public enum Shows implements StringRepresentable {
        FLIGHT, MAP, CAMERA, SYSTEMS;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public CockpitDisplayBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(HOLDER, false).setValue(SHOWS, Shows.FLIGHT)
            .setValue(SOLID, true));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HOLDER, SHOWS, SOLID);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SOLID) ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel server) {
            Vec3 look = SableFlight.turnToPlot(server, pos, player.getLookAngle());
            Vec3 eye = hit.getLocation().subtract(look.scale(LOOK_BACK));
            CockpitDisplayBlockEntity panel = CockpitDisplayBlockEntity.touched(server, pos, eye, hit.getLocation());
            if (panel != null && panel.touch(server, eye, hit.getLocation(), serverPlayer)) {
                level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.4F, 1.6F);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide) {
            CockpitDisplayBlockEntity panel = CockpitDisplayBlockEntity.holding(level, pos);
            if (panel != null) {
                panel.dismantle(pos);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    public static boolean crossesSquare(double x0, double z0, double x1, double z1, int squareX, int squareZ) {
        double from = 0;
        double to = 1;
        double[] p = {-(x1 - x0), x1 - x0, -(z1 - z0), z1 - z0};
        double[] q = {x0 - squareX, squareX + 1 - x0, z0 - squareZ, squareZ + 1 - z0};
        for (int side = 0; side < 4; side++) {
            if (p[side] == 0 && q[side] < 0) {
                return false;
            }
            if (p[side] == 0) {
                continue;
            }
            double t = q[side] / p[side];
            if (p[side] < 0) {
                from = Math.max(from, t);
            } else {
                to = Math.min(to, t);
            }
        }
        return from < to;
    }

    public static boolean crossesBand(double x0, double z0, double x1, double z1, double outX, double outZ, int squareX, int squareZ) {
        return crossesSquare(x0, z0, x1, z1, squareX, squareZ) || crossesSquare(x0 + outX, z0 + outZ, x1 + outX, z1 + outZ, squareX, squareZ)
            || crossesSquare(x0, z0, x0 + outX, z0 + outZ, squareX, squareZ) || crossesSquare(x1, z1, x1 + outX, z1 + outZ, squareX, squareZ);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HOLDER) ? new CockpitDisplayBlockEntity(pos, state) : null;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(switch (state.getValue(SHOWS)) {
            case FLIGHT, SYSTEMS -> SkylinersRegistry.FLIGHT_DISPLAY_ITEM.get();
            case MAP -> SkylinersRegistry.FLIGHT_MAP_ITEM.get();
            case CAMERA -> SkylinersRegistry.TAIL_CAMERA_DISPLAY_ITEM.get();
        });
    }
}
