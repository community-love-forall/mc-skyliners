package dev.skyliners.block;

import com.mojang.serialization.MapCodec;
import dev.skyliners.SkylinersRegistry;
import dev.skyliners.FirstFlight;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.network.PacketDistributor;

public class CoffeeMachineBlock extends BaseEntityBlock {
    private static final MapCodec<CoffeeMachineBlock> CODEC = simpleCodec(CoffeeMachineBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Brew> BREW = EnumProperty.create("brew", Brew.class);
    public static final EnumProperty<CoffeeDrink> DRINK = EnumProperty.create("drink", CoffeeDrink.class);

    private static final Map<Direction, VoxelShape> SHAPES = TurnedShapes.of(Shapes.or(
        Block.box(2, 0, 3, 14, 14, 15),
        Block.box(4, 0, 1, 12, 1, 3),
        Block.box(5, 14, 9, 10, 16, 14)
    ));
    private static final float BEEP_VOLUME = 0.5F;
    private static final float BEEP_PITCH = 1.8F;
    private static final float BUSY_PITCH = 0.9F;
    private static final float CUP_VOLUME = 0.6F;
    private static final float CUP_PITCH = 1.6F;

    public enum Brew implements StringRepresentable {
        READY(0),
        GRINDING(30),
        POURING(50),
        STEAMING(50),
        DONE(0);

        private final int ticks;

        Brew(int ticks) {
            this.ticks = ticks;
        }

        int ticks() {
            return ticks;
        }

        public boolean busy() {
            return ticks > 0;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public CoffeeMachineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(BREW, Brew.READY).setValue(DRINK, CoffeeDrink.ESPRESSO));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, BREW, DRINK);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer user)) {
            return InteractionResult.SUCCESS;
        }
        switch (state.getValue(BREW)) {
            case READY -> {
                server.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, BEEP_VOLUME, BEEP_PITCH);
                PacketDistributor.sendToPlayer(user, new OpenCoffeeMachine(pos));
            }
            case DONE -> handOut(server, pos, state, user);
            default -> server.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, BEEP_VOLUME, BUSY_PITCH);
        }
        return InteractionResult.CONSUME;
    }

    static void brew(ServerLevel level, BlockPos pos, BlockState state, CoffeeDrink drink) {
        Brew first = drink.coffee() ? Brew.GRINDING : Brew.STEAMING;
        level.setBlock(pos, state.setValue(BREW, first).setValue(DRINK, drink), Block.UPDATE_ALL);
        SoundEvent sound = drink.coffee() ? SkylinersRegistry.COFFEE_GRIND.get() : SkylinersRegistry.COFFEE_STEAM.get();
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    static void advance(ServerLevel level, BlockPos pos, BlockState state) {
        Brew next = switch (state.getValue(BREW)) {
            case GRINDING -> Brew.POURING;
            case POURING -> state.getValue(DRINK).milk() ? Brew.STEAMING : Brew.DONE;
            case STEAMING -> Brew.DONE;
            case READY, DONE -> null;
        };
        if (next == null) {
            return;
        }
        level.setBlock(pos, state.setValue(BREW, next), Block.UPDATE_ALL);
        SoundEvent sound = switch (next) {
            case POURING -> SkylinersRegistry.COFFEE_POUR.get();
            case STEAMING -> SkylinersRegistry.COFFEE_STEAM.get();
            default -> SkylinersRegistry.COFFEE_READY.get();
        };
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private static void handOut(ServerLevel level, BlockPos pos, BlockState state, ServerPlayer player) {
        CoffeeDrink drink = state.getValue(DRINK);
        level.setBlock(pos, state.setValue(BREW, Brew.READY), Block.UPDATE_ALL);
        ItemStack cup = drink.cup();
        if (!player.addItem(cup)) {
            player.drop(cup, false);
        }
        level.playSound(null, pos, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, CUP_VOLUME, CUP_PITCH);
        if (drink.coffee()) {
            FirstFlight.BARISTA.award(player, drink.getSerializedName());
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!movedByPiston && !newState.is(this) && state.getValue(BREW) == Brew.DONE) {
            popResource(level, pos, state.getValue(DRINK).cup());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    static Vec3 at(BlockPos pos, Direction facing, double x, double y, double z) {
        double u = x / 16 - 0.5;
        double w = z / 16 - 0.5;
        int turns = (facing.get2DDataValue() + 2) % 4;
        for (int k = 0; k < turns; k++) {
            double turned = -w;
            w = u;
            u = turned;
        }
        return new Vec3(pos.getX() + 0.5 + u, pos.getY() + y / 16, pos.getZ() + 0.5 + w);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CoffeeMachineBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, SkylinersRegistry.COFFEE_MACHINE_ENTITY.get(),
            level.isClientSide ? CoffeeMachineBlockEntity::clientTick : CoffeeMachineBlockEntity::serverTick);
    }
}
