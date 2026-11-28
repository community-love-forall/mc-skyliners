package dev.skyliners.item;

import dev.skyliners.airframe.AirframeBuild;
import dev.skyliners.airframe.Layout;
import dev.skyliners.block.LaunchPadBlockEntity;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class AirframeBlueprintItem extends Item {
    private static final int AHEAD = 2;

    protected record Spot(BlockPos nose, Direction along) {
    }

    private final Supplier<Layout> layout;
    private final Supplier<BlockState> model;
    private final float modelMiddle;
    private final String tooltip;

    public AirframeBlueprintItem(Supplier<Layout> layout, Supplier<BlockState> model, float modelMiddle, String tooltip, Properties properties) {
        super(properties);
        this.layout = layout;
        this.model = model;
        this.modelMiddle = modelMiddle;
        this.tooltip = tooltip;
    }

    public BlockState model() {
        return model.get();
    }

    public float modelMiddle() {
        return modelMiddle;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.PASS;
        }
        Spot spot = spot(level, context.getClickedPos(), player.getDirection());
        return build(level, player, layout, spot.nose(), spot.along());
    }

    protected Spot spot(Level level, BlockPos clicked, Direction looking) {
        return new Spot(clicked.above().relative(looking, AHEAD), looking);
    }

    @Nullable
    public LaunchPadBlockEntity padUnder(Level level, BlockPos aimed) {
        return null;
    }

    static InteractionResult build(ServerLevel level, ServerPlayer player, Supplier<? extends Layout> layout, BlockPos nose, Direction along) {
        if (AirframeBuild.isRunning(level)) {
            player.displayClientMessage(Component.translatable("message.skyliners.busy"), true);
            return InteractionResult.FAIL;
        }
        Layout laid = layout.get();
        AirframeBuild.Placement placement = AirframeBuild.Placement.of(level, laid, nose, along);
        if (placement.top() >= level.getMaxBuildHeight()) {
            player.displayClientMessage(Component.translatable(laid.message("too_high")), false);
            return InteractionResult.FAIL;
        }
        if (placement.blocked() > 0 && !player.isShiftKeyDown()) {
            BlockPos at = placement.firstBlocked();
            player.displayClientMessage(Component.translatable(
                "message.skyliners.blocked", placement.blocked(), at.getX(), at.getY(), at.getZ()
            ).withStyle(ChatFormatting.RED), false);
            return InteractionResult.FAIL;
        }
        AirframeBuild.start(level, placement, player);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(this.tooltip).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.skyliners.airliner_blueprint.usage").withStyle(ChatFormatting.DARK_GRAY));
    }
}
